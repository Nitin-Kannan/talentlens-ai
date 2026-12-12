package com.talentlens.backend.matching;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class MatchingController {

    private final MatchingService matchingService;

    public MatchingController(MatchingService matchingService) {
        this.matchingService = matchingService;
    }

    @GetMapping("/api/jobs/{jobId}/matches")
    public List<RankedResume> rankResumes(@PathVariable Long jobId,
                                          @RequestParam(defaultValue = "10") int limit) {
        return matchingService.rankResumes(jobId, limit);
    }
}
