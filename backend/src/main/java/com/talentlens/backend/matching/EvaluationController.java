package com.talentlens.backend.matching;

import com.talentlens.backend.security.CurrentUserId;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/jobs/{jobId}/evaluations")
public class EvaluationController {

    private final EvaluationService evaluationService;

    public EvaluationController(EvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    @PostMapping
    public List<EvaluationResponse> evaluate(@PathVariable Long jobId,
                                             @RequestParam(defaultValue = "5") int top,
                                             @CurrentUserId Long userId) {
        return evaluationService.evaluateTopMatches(jobId, userId, top);
    }

    @GetMapping
    public List<EvaluationResponse> findAll(@PathVariable Long jobId, @CurrentUserId Long userId) {
        return evaluationService.findEvaluations(jobId, userId);
    }
}
