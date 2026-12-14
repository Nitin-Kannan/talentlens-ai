package com.talentlens.backend.matching;

import com.talentlens.backend.job.Job;
import com.talentlens.backend.resume.Resume;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "match_results",
        uniqueConstraints = @UniqueConstraint(columnNames = {"job_id", "resume_id"})
)
public class MatchResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id")
    private Job job;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resume_id")
    private Resume resume;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MatchStatus status;

    @Column(nullable = false)
    private Double similarityScore;

    private Integer llmScore;

    private Double finalScore;

    @Column(columnDefinition = "TEXT")
    private String strengths;

    @Column(columnDefinition = "TEXT")
    private String gaps;

    @Column(columnDefinition = "TEXT")
    private String reasoning;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected MatchResult() {
    }

    public MatchResult(Job job, Resume resume, double similarityScore) {
        this.job = job;
        this.resume = resume;
        this.similarityScore = similarityScore;
        this.status = MatchStatus.FAILED;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public void markDone(double similarityScore, int llmScore, double finalScore,
                         String strengths, String gaps, String reasoning) {
        this.similarityScore = similarityScore;
        this.llmScore = llmScore;
        this.finalScore = finalScore;
        this.strengths = strengths;
        this.gaps = gaps;
        this.reasoning = reasoning;
        this.status = MatchStatus.DONE;
    }

    public void markFailed(double similarityScore, String reason) {
        this.similarityScore = similarityScore;
        this.llmScore = null;
        this.finalScore = null;
        this.strengths = null;
        this.gaps = null;
        this.reasoning = reason;
        this.status = MatchStatus.FAILED;
    }

    public Long getId() {
        return id;
    }

    public Job getJob() {
        return job;
    }

    public Resume getResume() {
        return resume;
    }

    public MatchStatus getStatus() {
        return status;
    }

    public Double getSimilarityScore() {
        return similarityScore;
    }

    public Integer getLlmScore() {
        return llmScore;
    }

    public Double getFinalScore() {
        return finalScore;
    }

    public String getStrengths() {
        return strengths;
    }

    public String getGaps() {
        return gaps;
    }

    public String getReasoning() {
        return reasoning;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
