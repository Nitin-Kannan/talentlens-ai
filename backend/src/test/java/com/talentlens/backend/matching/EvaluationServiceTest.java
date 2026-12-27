package com.talentlens.backend.matching;

import com.talentlens.backend.job.Job;
import com.talentlens.backend.job.JobNotFoundException;
import com.talentlens.backend.job.JobRepository;
import com.talentlens.backend.resume.Resume;
import com.talentlens.backend.resume.ResumeRepository;
import com.talentlens.backend.user.Role;
import com.talentlens.backend.user.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EvaluationServiceTest {

    private static final Long JOB_ID = 1L;
    private static final Long OWNER_ID = 7L;

    private final User owner = new User("owner@test.com", "hash", "Owner", Role.RECRUITER);
    private final Job job = new Job(owner, "Java Developer", "Spring Boot and PostgreSQL");
    private final JobRequirements requirements = new JobRequirements(List.of("Java"), List.of());

    @Mock
    private JobRepository jobRepository;
    @Mock
    private ResumeRepository resumeRepository;
    @Mock
    private MatchResultRepository matchResultRepository;
    @Mock
    private MatchingService matchingService;
    @Mock
    private LlmEvaluator llmEvaluator;

    @InjectMocks
    private EvaluationService evaluationService;

    @Test
    void finalScoreIsFortyPercentSimilarityAndSixtyPercentLlm() {
        jobExists();
        candidates(candidate(1L, 0.816));
        requirementsAreRead();
        when(llmEvaluator.evaluate(requirements, "text of resume 1")).thenReturn(evaluation(82));

        List<EvaluationResponse> results = evaluationService.evaluateTopMatches(JOB_ID, OWNER_ID, 5);

        assertThat(results).hasSize(1);
        assertThat(results.getFirst().status()).isEqualTo(MatchStatus.DONE);
        assertThat(results.getFirst().finalScore()).isEqualTo(81.8);
    }

    @Test
    void oneFailedResumeDoesNotStopTheOthersAndIsListedLast() {
        jobExists();
        candidates(candidate(1L, 0.9), candidate(2L, 0.6), candidate(3L, 0.7));
        requirementsAreRead();
        when(llmEvaluator.evaluate(requirements, "text of resume 1"))
                .thenThrow(new LlmEvaluationException("model failed"));
        when(llmEvaluator.evaluate(requirements, "text of resume 2")).thenReturn(evaluation(20));
        when(llmEvaluator.evaluate(requirements, "text of resume 3")).thenReturn(evaluation(90));

        List<EvaluationResponse> results = evaluationService.evaluateTopMatches(JOB_ID, OWNER_ID, 5);

        assertThat(results).extracting(EvaluationResponse::resumeId).containsExactly(3L, 2L, 1L);
        assertThat(results.getLast().status()).isEqualTo(MatchStatus.FAILED);
        assertThat(results.getLast().finalScore()).isNull();
        assertThat(results.getLast().reasoning()).isEqualTo("model failed");
    }

    @Test
    void everyResumeFailsWhenTheJobRequirementsCannotBeRead() {
        jobExists();
        candidates(candidate(1L, 0.9), candidate(2L, 0.6));
        when(llmEvaluator.extractRequirements(job.getTitle(), job.getDescription()))
                .thenThrow(new LlmEvaluationException("model is down"));

        List<EvaluationResponse> results = evaluationService.evaluateTopMatches(JOB_ID, OWNER_ID, 5);

        assertThat(results).hasSize(2)
                .allSatisfy(result -> {
                    assertThat(result.status()).isEqualTo(MatchStatus.FAILED);
                    assertThat(result.reasoning()).contains("model is down");
                });
        verify(llmEvaluator, never()).evaluate(any(), any());
    }

    @Test
    void evaluatingAgainUpdatesTheExistingResult() {
        jobExists();
        candidates(candidate(1L, 0.8));
        requirementsAreRead();
        MatchResult existing = new MatchResult(job, resume(1L), 0.1);
        when(matchResultRepository.findByJobIdAndResumeId(JOB_ID, 1L)).thenReturn(Optional.of(existing));
        when(llmEvaluator.evaluate(requirements, "text of resume 1")).thenReturn(evaluation(50));

        evaluationService.evaluateTopMatches(JOB_ID, OWNER_ID, 5);

        verify(matchResultRepository).save(existing);
        assertThat(existing.getStatus()).isEqualTo(MatchStatus.DONE);
        assertThat(existing.getFinalScore()).isEqualTo(62.0);
    }

    @Test
    void jobOfAnotherUserIsNotFoundAndNeverReachesTheModel() {
        when(jobRepository.findByIdAndOwnerId(JOB_ID, OWNER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> evaluationService.evaluateTopMatches(JOB_ID, OWNER_ID, 5))
                .isInstanceOf(JobNotFoundException.class);
        verifyNoInteractions(matchingService, llmEvaluator);
    }

    private void jobExists() {
        when(jobRepository.findByIdAndOwnerId(JOB_ID, OWNER_ID)).thenReturn(Optional.of(job));
    }

    private RankedResume candidate(Long resumeId, double similarity) {
        return new RankedResume(resumeId, "resume-" + resumeId + ".pdf", similarity, "preview");
    }

    private void candidates(RankedResume... ranked) {
        when(matchingService.rankResumes(JOB_ID, OWNER_ID, 5)).thenReturn(List.of(ranked));
        for (RankedResume candidate : ranked) {
            when(resumeRepository.findById(candidate.resumeId()))
                    .thenReturn(Optional.of(resume(candidate.resumeId())));
        }
        when(matchResultRepository.save(any(MatchResult.class))).then(returnsFirstArg());
    }

    private Resume resume(Long id) {
        Resume resume = new Resume(job, "resume-" + id + ".pdf", "application/pdf", "text of resume " + id);
        ReflectionTestUtils.setField(resume, "id", id);
        return resume;
    }

    private void requirementsAreRead() {
        when(llmEvaluator.extractRequirements(job.getTitle(), job.getDescription())).thenReturn(requirements);
    }

    private LlmEvaluation evaluation(int score) {
        return new LlmEvaluation(score, List.of("Java: evidence"), List.of(), "Summary");
    }
}
