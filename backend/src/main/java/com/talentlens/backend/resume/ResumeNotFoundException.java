package com.talentlens.backend.resume;

public class ResumeNotFoundException extends RuntimeException {

    public ResumeNotFoundException(Long id) {
        super("Resume " + id + " not found");
    }
}
