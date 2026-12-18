package com.talentlens.backend.matching;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({"requirement", "evidence", "met"})
public record RequirementCheck(

        @JsonProperty(required = true)
        @JsonPropertyDescription("The requirement being checked, copied exactly from the list")
        String requirement,

        @JsonProperty(required = true)
        @JsonPropertyDescription("Words copied from the resume that show this exact requirement. Empty if the resume does not show it")
        String evidence,

        @JsonProperty(required = true)
        @JsonPropertyDescription("True only if the evidence above proves this exact requirement")
        boolean met
) {
}
