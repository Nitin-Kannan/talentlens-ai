package com.talentlens.backend.resume;

import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;

@Component
public class TextExtractor {

    private final Tika tika = new Tika();

    public String extract(MultipartFile file) {
        try (InputStream input = file.getInputStream()) {
            return tika.parseToString(input);
        } catch (IOException | TikaException e) {
            throw new InvalidResumeException("Could not read the file: " + e.getMessage());
        }
    }
}
