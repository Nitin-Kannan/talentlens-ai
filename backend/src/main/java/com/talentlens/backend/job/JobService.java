package com.talentlens.backend.job;

import com.talentlens.backend.user.User;
import com.talentlens.backend.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// Business logic for jobs. The controller calls this; this calls the repository.
@Service
public class JobService {

    private final JobRepository jobRepository;
    private final UserRepository userRepository;

    public JobService(JobRepository jobRepository, UserRepository userRepository) {
        this.jobRepository = jobRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public JobResponse create(CreateJobRequest request, Long ownerId){
        User owner = userRepository.getReferenceById(ownerId);
        Job job = new Job(owner, request.title(), request.description());
        Job saved = jobRepository.save(job);

        return JobResponse.from(saved);
    }

    //converting all jobs into JobResponses and saving into a list
    @Transactional(readOnly = true)
    public List<JobResponse> findAll(Long ownerId){
        return jobRepository.findByOwnerIdOrderByCreatedAtDesc(ownerId).stream()
                .map(JobResponse :: from)
                .toList();
    }

    @Transactional(readOnly = true)
    public JobResponse findById(Long id, Long ownerId){
        Job job = jobRepository.findByIdAndOwnerId(id, ownerId).orElseThrow(()-> new JobNotFoundException(id));
        return JobResponse.from(job);
    }
}
