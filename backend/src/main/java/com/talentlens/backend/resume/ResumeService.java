package com.talentlens.backend.resume;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Set;

@Service
public class ResumeService {

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    );

    private final ResumeRepository resumeRepository;
    private final TextExtractor textExtractor;

    public ResumeService(ResumeRepository resumeRepository, TextExtractor textExtractor) {
        this.resumeRepository = resumeRepository;
        this.textExtractor = textExtractor;
    }

    @Transactional
    public ResumeResponse upload(MultipartFile file) {
        if (file.isEmpty()) {
            throw new InvalidResumeException("File is empty");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new InvalidResumeException("Only PDF and DOCX files are supported");
        }

        String text = textExtractor.extract(file).strip();
        if (text.isBlank()) {
            throw new InvalidResumeException("No readable text found. Scanned resumes are not supported");
        }

        Resume resume = new Resume(file.getOriginalFilename(), contentType, text);
        Resume saved = resumeRepository.save(resume);
        return ResumeResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<ResumeResponse> findAll() {
        return resumeRepository.findAll()
                .stream()
                .map(ResumeResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ResumeResponse findById(Long id) {
        Resume resume = resumeRepository.findById(id)
                .orElseThrow(() -> new ResumeNotFoundException(id));
        return ResumeResponse.from(resume);
    }
}
