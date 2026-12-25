package com.talentlens.backend.matching;

import com.talentlens.backend.job.Job;
import com.talentlens.backend.job.JobNotFoundException;
import com.talentlens.backend.job.JobRepository;
import com.talentlens.backend.resume.Resume;
import com.talentlens.backend.resume.ResumeRepository;
import com.talentlens.backend.resume.ResumeResponse;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MatchingService {

    private static final int MAX_LIMIT = 50;
    private static final String SEARCH_QUERY_PREFIX = "search_query: ";

    private final JobRepository jobRepository;
    private final ResumeRepository resumeRepository;
    private final VectorStore vectorStore;

    public MatchingService(JobRepository jobRepository,
                           ResumeRepository resumeRepository,
                           VectorStore vectorStore) {
        this.jobRepository = jobRepository;
        this.resumeRepository = resumeRepository;
        this.vectorStore = vectorStore;
    }

    @Transactional(readOnly = true)
    public List<RankedResume> rankResumes(Long jobId, Long ownerId, int limit) {
        Job job = jobRepository.findByIdAndOwnerId(jobId, ownerId)
                .orElseThrow(() -> new JobNotFoundException(jobId));

        int topK = Math.max(1, Math.min(limit, MAX_LIMIT));

        List<Document> matches = vectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(SEARCH_QUERY_PREFIX + job.getDescription())
                        .topK(topK)
                        .filterExpression("jobId == " + jobId)
                        .build());

        List<Long> resumeIds = matches.stream()
                .map(doc -> ((Number) doc.getMetadata().get("resumeId")).longValue())
                .toList();

        Map<Long, Resume> resumesById = resumeRepository.findAllById(resumeIds)
                .stream()
                .collect(Collectors.toMap(Resume::getId, Function.identity()));

        List<RankedResume> ranked = new ArrayList<>();
        for (Document doc : matches) {
            Long resumeId = ((Number) doc.getMetadata().get("resumeId")).longValue();
            Resume resume = resumesById.get(resumeId);
            if (resume == null) {
                continue;
            }
            ranked.add(new RankedResume(
                    resume.getId(),
                    resume.getOriginalFilename(),
                    Math.round(doc.getScore() * 1000) / 1000.0,
                    ResumeResponse.from(resume).textPreview()
            ));
        }
        return ranked;
    }
}
