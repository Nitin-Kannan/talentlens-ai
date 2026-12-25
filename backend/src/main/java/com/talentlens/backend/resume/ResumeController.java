package com.talentlens.backend.resume;

import com.talentlens.backend.security.CurrentUserId;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
public class ResumeController {

    private final ResumeService resumeService;

    public ResumeController(ResumeService resumeService) {
        this.resumeService = resumeService;
    }

    @PostMapping(value = "/api/jobs/{jobId}/resumes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResumeResponse upload(@PathVariable Long jobId,
                                 @RequestParam("file") MultipartFile file,
                                 @CurrentUserId Long userId) {
        return resumeService.upload(jobId, userId, file);
    }

    @GetMapping("/api/jobs/{jobId}/resumes")
    public List<ResumeResponse> findByJob(@PathVariable Long jobId, @CurrentUserId Long userId) {
        return resumeService.findByJob(jobId, userId);
    }

    @GetMapping("/api/resumes/{id}")
    public ResumeResponse findById(@PathVariable Long id, @CurrentUserId Long userId) {
        return resumeService.findById(id, userId);
    }
}
