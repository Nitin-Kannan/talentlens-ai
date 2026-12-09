package com.talentlens.backend.resume;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/resumes")
public class ResumeController {

    private final ResumeService resumeService;

    public ResumeController(ResumeService resumeService) {
        this.resumeService = resumeService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResumeResponse upload(@RequestParam("file") MultipartFile file) {
        return resumeService.upload(file);
    }

    @GetMapping
    public List<ResumeResponse> findAll() {
        return resumeService.findAll();
    }

    @GetMapping("/{id}")
    public ResumeResponse findById(@PathVariable Long id) {
        return resumeService.findById(id);
    }
}
