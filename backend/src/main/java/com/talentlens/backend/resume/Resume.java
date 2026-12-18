package com.talentlens.backend.resume;

import com.talentlens.backend.job.Job;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "resumes")
public class Resume {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id")
    private Job job;

    @Column(nullable = false, length = 255)
    private String originalFilename;

    @Column(nullable = false, length = 100)
    private String contentType;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String extractedText;

    @Column(nullable = false, updatable = false)
    private Instant uploadedAt;

    public Resume(Job job, String originalFilename, String contentType, String extractedText) {
        this.job = job;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.extractedText = extractedText;
    }

    protected Resume() {
    }

    @PrePersist
    void onCreate() {
        this.uploadedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Job getJob() {
        return job;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getExtractedText() {
        return extractedText;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }

    public String getContentType() {
        return contentType;
    }
}
