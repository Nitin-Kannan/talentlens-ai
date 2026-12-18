package com.talentlens.backend.matching;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.util.List;

public record JobRequirements(

        @JsonProperty(required = true)
        @JsonPropertyDescription("The required skills and experience of the job, each as a short phrase of at most 8 words")
        List<String> mustHaves,

        @JsonProperty(required = true)
        @JsonPropertyDescription("The optional, preferred or bonus skills of the job, each as a short phrase of at most 8 words. Empty if the job lists none")
        List<String> niceToHaves
) {
}
