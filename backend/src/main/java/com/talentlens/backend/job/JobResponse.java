package com.talentlens.backend.job;

import java.time.Instant;

public record JobResponse(Long id, String title, String description, Instant createdAt) {
    public static JobResponse from(Job job){
        return new JobResponse(job.getId(), job.getTitle(), job.getDescription(), job.getCreatedAt());
    }
}
