package com.talentlens.backend.matching;

import com.talentlens.backend.job.Job;
import com.talentlens.backend.job.JobNotFoundException;
import com.talentlens.backend.job.JobRepository;
import com.talentlens.backend.resume.Resume;
import com.talentlens.backend.resume.ResumeNotFoundException;
import com.talentlens.backend.resume.ResumeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class EvaluationService {

    private static final double SIMILARITY_WEIGHT = 0.4;
    private static final double LLM_WEIGHT = 0.6;
    private static final int MAX_TOP = 10;

    private final JobRepository jobRepository;
    private final ResumeRepository resumeRepository;
    private final MatchResultRepository matchResultRepository;
    private final MatchingService matchingService;
    private final LlmEvaluator llmEvaluator;

    public EvaluationService(JobRepository jobRepository,
                             ResumeRepository resumeRepository,
                             MatchResultRepository matchResultRepository,
                             MatchingService matchingService,
                             LlmEvaluator llmEvaluator) {
        this.jobRepository = jobRepository;
        this.resumeRepository = resumeRepository;
        this.matchResultRepository = matchResultRepository;
        this.matchingService = matchingService;
        this.llmEvaluator = llmEvaluator;
    }

    public List<EvaluationResponse> evaluateTopMatches(Long jobId, Long ownerId, int top) {
        Job job = jobRepository.findByIdAndOwnerId(jobId, ownerId)
                .orElseThrow(() -> new JobNotFoundException(jobId));

        int limit = Math.max(1, Math.min(top, MAX_TOP));
        List<RankedResume> ranked = matchingService.rankResumes(jobId, ownerId, limit);

        JobRequirements requirements = null;
        String requirementsError = null;
        try {
            requirements = llmEvaluator.extractRequirements(job.getTitle(), job.getDescription());
        } catch (LlmEvaluationException e) {
            requirementsError = "Could not read the job requirements: " + e.getMessage();
        }

        List<EvaluationResponse> responses = new ArrayList<>();
        for (RankedResume candidate : ranked) {
            Resume resume = resumeRepository.findById(candidate.resumeId())
                    .orElseThrow(() -> new ResumeNotFoundException(candidate.resumeId()));

            MatchResult result = matchResultRepository
                    .findByJobIdAndResumeId(jobId, resume.getId())
                    .orElseGet(() -> new MatchResult(job, resume, candidate.similarity()));

            if (requirements == null) {
                result.markFailed(candidate.similarity(), requirementsError);
                MatchResult saved = matchResultRepository.save(result);
                responses.add(EvaluationResponse.from(saved, resume));
                continue;
            }

            try {
                LlmEvaluation evaluation = llmEvaluator.evaluate(requirements, resume.getExtractedText());
                result.markDone(
                        candidate.similarity(),
                        evaluation.score(),
                        finalScore(candidate.similarity(), evaluation.score()),
                        String.join("\n", evaluation.strengths()),
                        String.join("\n", evaluation.gaps()),
                        evaluation.reasoning());
            } catch (LlmEvaluationException e) {
                result.markFailed(candidate.similarity(), e.getMessage());
            }

            MatchResult saved = matchResultRepository.save(result);
            responses.add(EvaluationResponse.from(saved, resume));
        }

        responses.sort(bestFirst());
        return responses;
    }

    @Transactional(readOnly = true)
    public List<EvaluationResponse> findEvaluations(Long jobId, Long ownerId) {
        if (!jobRepository.existsByIdAndOwnerId(jobId, ownerId)) {
            throw new JobNotFoundException(jobId);
        }
        return matchResultRepository.findByJobId(jobId)
                .stream()
                .map(result -> EvaluationResponse.from(result, result.getResume()))
                .sorted(bestFirst())
                .toList();
    }

    private double finalScore(double similarity, int llmScore) {
        double score = SIMILARITY_WEIGHT * similarity * 100 + LLM_WEIGHT * llmScore;
        return Math.round(score * 10) / 10.0;
    }

    private Comparator<EvaluationResponse> bestFirst() {
        return Comparator.comparing(EvaluationResponse::finalScore,
                Comparator.nullsLast(Comparator.reverseOrder()));
    }
}
