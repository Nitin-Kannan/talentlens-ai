package com.talentlens.backend.matching;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.util.List;

public record ResumeAssessment(

        @JsonProperty(required = true)
        @JsonPropertyDescription("One check for every requirement, in the same order as the list")
        List<RequirementCheck> checks,

        @JsonProperty(required = true)
        @JsonPropertyDescription("2 or 3 sentences summarising the fit, consistent with the checks")
        String reasoning
) {
}
