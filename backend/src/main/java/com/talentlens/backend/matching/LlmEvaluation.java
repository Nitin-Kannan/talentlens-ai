package com.talentlens.backend.matching;

import java.util.List;

public record LlmEvaluation(
        int score,
        List<String> strengths,
        List<String> gaps,
        String reasoning
) {
}
