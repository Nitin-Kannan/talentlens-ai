package com.talentlens.backend.resume;

import com.talentlens.backend.job.Job;
import com.talentlens.backend.job.JobNotFoundException;
import com.talentlens.backend.job.JobRepository;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ResumeService {

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    );

    private static final String SEARCH_DOCUMENT_PREFIX = "search_document: ";

    private final ResumeRepository resumeRepository;
    private final JobRepository jobRepository;
    private final TextExtractor textExtractor;
    private final VectorStore vectorStore;

    public ResumeService(ResumeRepository resumeRepository,
                         JobRepository jobRepository,
                         TextExtractor textExtractor,
                         VectorStore vectorStore) {
        this.resumeRepository = resumeRepository;
        this.jobRepository = jobRepository;
        this.textExtractor = textExtractor;
        this.vectorStore = vectorStore;
    }

    @Transactional
    public ResumeResponse upload(Long jobId, Long ownerId, MultipartFile file) {
        Job job = jobRepository.findByIdAndOwnerId(jobId, ownerId)
                .orElseThrow(() -> new JobNotFoundException(jobId));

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

        Resume resume = new Resume(job, file.getOriginalFilename(), contentType, text);
        Resume saved = resumeRepository.save(resume);

        Document document = new Document(SEARCH_DOCUMENT_PREFIX + text, Map.of(
                "resumeId", saved.getId(),
                "jobId", jobId));
        vectorStore.add(List.of(document));

        return ResumeResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<ResumeResponse> findByJob(Long jobId, Long ownerId) {
        if (!jobRepository.existsByIdAndOwnerId(jobId, ownerId)) {
            throw new JobNotFoundException(jobId);
        }
        return resumeRepository.findByJobIdOrderByUploadedAtDesc(jobId)
                .stream()
                .map(ResumeResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ResumeResponse findById(Long id, Long ownerId) {
        Resume resume = resumeRepository.findByIdAndJobOwnerId(id, ownerId)
                .orElseThrow(() -> new ResumeNotFoundException(id));
        return ResumeResponse.from(resume);
    }
}
