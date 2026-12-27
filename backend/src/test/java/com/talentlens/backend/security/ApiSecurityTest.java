package com.talentlens.backend.security;

import com.talentlens.backend.TestcontainersConfiguration;
import com.talentlens.backend.auth.AuthResponse;
import com.talentlens.backend.job.Job;
import com.talentlens.backend.job.JobRepository;
import com.talentlens.backend.job.JobResponse;
import com.talentlens.backend.resume.Resume;
import com.talentlens.backend.resume.ResumeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.Map;
import java.util.UUID;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ApiSecurityTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JobRepository jobRepository;
    @Autowired
    private ResumeRepository resumeRepository;

    private RestTestClient client;
    private String nitin;
    private String priya;

    @BeforeEach
    void setUp() {
        client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
        nitin = registerAndGetToken("nitin");
        priya = registerAndGetToken("priya");
    }

    @Test
    void requestWithoutATokenIsRejected() {
        client.get().uri("/api/jobs")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Authentication required")
                .jsonPath("$.detail").isEqualTo("Please log in to continue");
    }

    @Test
    void tokenWithAChangedUserIdIsRejected() {
        String[] nitinParts = nitin.split("\\.");
        String[] priyaParts = priya.split("\\.");
        String forged = priyaParts[0] + "." + nitinParts[1] + "." + priyaParts[2];

        get("/api/jobs", forged)
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.detail").isEqualTo("Your session has expired or is not valid. Please log in again");
    }

    @Test
    void eachUserSeesOnlyTheirOwnJobs() {
        createJob(nitin);

        get("/api/jobs", nitin)
                .expectStatus().isOk()
                .expectBody().jsonPath("$.length()").isEqualTo(1);
        get("/api/jobs", priya)
                .expectStatus().isOk()
                .expectBody().jsonPath("$.length()").isEqualTo(0);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "/resumes", "/matches", "/evaluations"})
    void jobOfAnotherUserLooksLikeItDoesNotExist(String path) {
        Long jobId = createJob(nitin);

        get("/api/jobs/" + jobId + path, priya)
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.title").isEqualTo("Job not found");
    }

    @Test
    void evaluationCannotBeStartedOnAJobOfAnotherUser() {
        Long jobId = createJob(nitin);

        client.post().uri("/api/jobs/" + jobId + "/evaluations")
                .header("Authorization", "Bearer " + priya)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void resumeIsVisibleOnlyToTheOwnerOfItsJob() {
        Job job = jobRepository.findById(createJob(nitin)).orElseThrow();
        Resume resume = resumeRepository.save(
                new Resume(job, "resume.pdf", "application/pdf", "Java developer"));

        get("/api/resumes/" + resume.getId(), nitin).expectStatus().isOk();
        get("/api/resumes/" + resume.getId(), priya).expectStatus().isNotFound();
    }

    @Test
    void registerReportsTheInvalidField() {
        register("new-" + UUID.randomUUID() + "@test.com", "short")
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors.password").isEqualTo("Password must be between 8 and 72 characters");
    }

    @Test
    void sameEmailInDifferentCaseCannotRegisterTwice() {
        String email = "same-" + UUID.randomUUID() + "@test.com";
        register(email, "password123").expectStatus().isCreated();

        register(email.toUpperCase(), "password123").expectStatus().isEqualTo(409);
    }

    private RestTestClient.ResponseSpec get(String path, String token) {
        return client.get().uri(path)
                .header("Authorization", "Bearer " + token)
                .exchange();
    }

    private RestTestClient.ResponseSpec register(String email, String password) {
        return client.post().uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "password", password, "fullName", "Test User"))
                .exchange();
    }

    private String registerAndGetToken(String name) {
        return register(name + "-" + UUID.randomUUID() + "@test.com", "password123")
                .expectStatus().isCreated()
                .expectBody(AuthResponse.class)
                .returnResult()
                .getResponseBody()
                .token();
    }

    private Long createJob(String token) {
        return client.post().uri("/api/jobs")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", "Java Developer", "description", "Spring Boot and PostgreSQL"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(JobResponse.class)
                .returnResult()
                .getResponseBody()
                .id();
    }
}
