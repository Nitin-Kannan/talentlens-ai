package com.talentlens.backend.job;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// Business logic for jobs. The controller calls this; this calls the repository.
@Service
public class JobService {

    private final JobRepository jobRepository;

    public JobService(JobRepository jobRepository) {
        this.jobRepository = jobRepository;
    }

    @Transactional
    public JobResponse create(CreateJobRequest request){
        Job job = new Job(request.title(), request.description());
        Job saved = jobRepository.save(job);

        return JobResponse.from(saved);
    }

    //converting all jobs into JobResponses and saving into a list
    @Transactional(readOnly = true)
    public List<JobResponse> findAll(){
        return jobRepository.findAll().stream()
                .map(JobResponse :: from)
                .toList();
    }

    @Transactional(readOnly = true)
    public JobResponse findById(Long id){
        Job job = jobRepository.findById(id).orElseThrow(()-> new JobNotFoundException(id));
        return JobResponse.from(job);
    }
}
