package com.talentlens.backend.job;

import com.talentlens.backend.security.CurrentUserId;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private final JobService jobService;

    public JobController(JobService jobService) {
        this.jobService = jobService;
    }

    // POST /api/jobs  -> 201 Created
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JobResponse create(@Valid @RequestBody CreateJobRequest request, @CurrentUserId Long userId) {
        return jobService.create(request, userId);
    }

    // GET /api/jobs  -> 200 OK
    @GetMapping
    public List<JobResponse> findAll(@CurrentUserId Long userId) {
        return jobService.findAll(userId);
    }

    // GET /api/jobs/{id}  -> 200 OK (or an error if not found)
    @GetMapping("/{id}")
    public JobResponse findById(@PathVariable Long id, @CurrentUserId Long userId) {
        return jobService.findById(id, userId);
    }
}
