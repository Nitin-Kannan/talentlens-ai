package com.talentlens.backend.resume;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "resumes")
public class Resume {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String originalFilename;

    @Column(nullable = false, length = 100)
    private String contentType;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String extractedText;

    @Column(nullable = false, updatable = false)
    private Instant uploadedAt;

    public Resume(String originalFilename, String contentType, String extractedText) {
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.extractedText = extractedText;
    }

    protected Resume(){
    }

    @PrePersist
    void onCreate() {this.uploadedAt = Instant.now();}

    public Long getId() {
        return id;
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
