package com.talentlens.backend.resume;

import java.time.Instant;

public record ResumeResponse(
        Long id,
        Long jobId,
        String originalFilename,
        String contentType,
        String textPreview,
        Instant uploadedAt
) {

    private static final int PREVIEW_LENGTH = 300;

    public static ResumeResponse from(Resume resume) {
        String text = resume.getExtractedText();
        String preview = text.length() > PREVIEW_LENGTH
                ? text.substring(0, PREVIEW_LENGTH) + "..."
                : text;

        return new ResumeResponse(
                resume.getId(),
                resume.getJob().getId(),
                resume.getOriginalFilename(),
                resume.getContentType(),
                preview,
                resume.getUploadedAt()
        );
    }
}
