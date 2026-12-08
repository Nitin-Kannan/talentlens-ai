package com.talentlens.backend.job;

import jakarta.persistence.*;
import org.hibernate.Length;

import java.math.BigInteger;
import java.time.Instant;
import java.util.Date;
import java.util.Vector;

@Entity
@Table(name = "jobs")
public class Job {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public Job(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public Job() {

    }

    @PrePersist
    void onCreate(){
        this.createdAt= Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

}
