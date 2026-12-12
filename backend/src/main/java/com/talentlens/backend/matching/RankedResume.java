package com.talentlens.backend.matching;

public record RankedResume(
        Long resumeId,
        String originalFilename,
        double similarity,
        String textPreview
) {
}
