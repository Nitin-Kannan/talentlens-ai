package com.talentlens.backend.job;

public class JobNotFoundException extends RuntimeException {

    public JobNotFoundException(Long id) {
        super("Job " + id + " not found");
    }
}
