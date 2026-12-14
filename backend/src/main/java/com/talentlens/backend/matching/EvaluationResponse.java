package com.talentlens.backend.matching;

import com.talentlens.backend.resume.Resume;

import java.util.Arrays;
import java.util.List;

public record EvaluationResponse(
        Long matchResultId,
        Long resumeId,
        String originalFilename,
        MatchStatus status,
        Double similarityScore,
        Integer llmScore,
        Double finalScore,
        List<String> strengths,
        List<String> gaps,
        String reasoning
) {

    public static EvaluationResponse from(MatchResult result, Resume resume) {
        return new EvaluationResponse(
                result.getId(),
                resume.getId(),
                resume.getOriginalFilename(),
                result.getStatus(),
                result.getSimilarityScore(),
                result.getLlmScore(),
                result.getFinalScore(),
                toList(result.getStrengths()),
                toList(result.getGaps()),
                result.getReasoning()
        );
    }

    private static List<String> toList(String joined) {
        if (joined == null || joined.isBlank()) {
            return List.of();
        }
        return Arrays.stream(joined.split("\n"))
                .map(String::strip)
                .filter(line -> !line.isEmpty())
                .toList();
    }
}
