package com.talentlens.backend.matching;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.util.List;

public record LlmEvaluation(

        @JsonProperty(required = true)
        @JsonPropertyDescription("How well the candidate fits the job, from 0 (no fit) to 100 (perfect fit)")
        int score,

        @JsonProperty(required = true)
        @JsonPropertyDescription("2 to 5 specific strengths of the candidate for this job, taken from the resume")
        List<String> strengths,

        @JsonProperty(required = true)
        @JsonPropertyDescription("2 to 5 specific gaps: job requirements the resume does not show")
        List<String> gaps,

        @JsonProperty(required = true)
        @JsonPropertyDescription("2 or 3 sentences explaining the score")
        String reasoning
) {
}
