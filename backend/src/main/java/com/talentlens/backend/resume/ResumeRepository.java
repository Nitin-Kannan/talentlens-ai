package com.talentlens.backend.resume;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ResumeRepository extends JpaRepository<Resume, Long> {

    List<Resume> findByJobIdOrderByUploadedAtDesc(Long jobId);

    Optional<Resume> findByIdAndJobOwnerId(Long id, Long ownerId);
}
