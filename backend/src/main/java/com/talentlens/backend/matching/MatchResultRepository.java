package com.talentlens.backend.matching;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MatchResultRepository extends JpaRepository<MatchResult, Long> {

    Optional<MatchResult> findByJobIdAndResumeId(Long jobId, Long resumeId);

    @EntityGraph(attributePaths = "resume")
    List<MatchResult> findByJobId(Long jobId);
}
