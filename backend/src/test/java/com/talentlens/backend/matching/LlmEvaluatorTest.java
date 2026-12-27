package com.talentlens.backend.matching;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LlmEvaluatorTest {

    @Mock
    private ChatModel chatModel;

    @Test
    void mustHavesCountForEightyPercentAndNiceToHavesForTwenty() {
        JobRequirements requirements = new JobRequirements(
                List.of("Java", "PostgreSQL", "Kafka", "Docker"),
                List.of("Redis", "React"));
        modelReplies(assessment(
                met("Java", "Built Java services"),
                met("PostgreSQL", "Tuned PostgreSQL queries"),
                met("Kafka", "Published Kafka events"),
                notMet("Docker"),
                met("Redis", "Added Redis caching"),
                notMet("React")));

        LlmEvaluation result = evaluator().evaluate(requirements, "resume text");

        assertThat(result.score()).isEqualTo(70);
        assertThat(result.strengths()).hasSize(4).contains("Java: Built Java services");
        assertThat(result.gaps()).containsExactly("Docker", "React (nice to have)");
    }

    @Test
    void onlyMustHavesCountWhenTheJobHasNoNiceToHaves() {
        JobRequirements requirements = new JobRequirements(List.of("Java", "Kafka"), List.of());
        modelReplies(assessment(met("Java", "Built Java services"), notMet("Kafka")));

        LlmEvaluation result = evaluator().evaluate(requirements, "resume text");

        assertThat(result.score()).isEqualTo(50);
    }

    @Test
    void requirementMarkedMetWithoutEvidenceBecomesAGap() {
        JobRequirements requirements = new JobRequirements(List.of("Java"), List.of());
        modelReplies(assessment(met("Java", "  ")));

        LlmEvaluation result = evaluator().evaluate(requirements, "resume text");

        assertThat(result.score()).isZero();
        assertThat(result.strengths()).isEmpty();
        assertThat(result.gaps()).containsExactly("Java");
    }

    @Test
    void evidenceCopiedOverSeveralLinesStaysOneStrength() {
        JobRequirements requirements = new JobRequirements(List.of("Docker"), List.of());
        modelReplies(assessment(met("Docker", "Site Reliability Engineer\\nRun 14 production clusters")));

        LlmEvaluation result = evaluator().evaluate(requirements, "resume text");

        assertThat(result.strengths())
                .containsExactly("Docker: Site Reliability Engineer Run 14 production clusters");
    }

    @Test
    void invalidReplyIsRetriedOnce() {
        JobRequirements requirements = new JobRequirements(List.of("Java"), List.of());
        modelReplies("this is not json", assessment(met("Java", "Built Java services")));

        LlmEvaluation result = evaluator().evaluate(requirements, "resume text");

        assertThat(result.score()).isEqualTo(100);
        verify(chatModel, times(2)).call(any(Prompt.class));
    }

    @Test
    void replyWithMissingChecksIsRejectedAfterTwoAttempts() {
        JobRequirements requirements = new JobRequirements(List.of("Java", "Kafka"), List.of());
        String incomplete = assessment(met("Java", "Built Java services"));
        modelReplies(incomplete, incomplete);

        assertThatThrownBy(() -> evaluator().evaluate(requirements, "resume text"))
                .isInstanceOf(LlmEvaluationException.class)
                .hasMessageContaining("Expected 2 checks");
        verify(chatModel, times(2)).call(any(Prompt.class));
    }

    @Test
    void extractedRequirementsAreTrimmedDeduplicatedAndLimitedToEight() {
        modelReplies("""
                {
                  "mustHaves": [" Java ", "Java", "", "2", "3", "4", "5", "6", "7", "8", "9"],
                  "niceToHaves": ["Redis"]
                }
                """);

        JobRequirements result = evaluator().extractRequirements("Java Developer", "description");

        assertThat(result.mustHaves()).containsExactly("Java", "2", "3", "4", "5", "6", "7", "8");
        assertThat(result.niceToHaves()).containsExactly("Redis");
    }

    private LlmEvaluator evaluator() {
        return new LlmEvaluator(chatModel, "test-model");
    }

    private void modelReplies(String first, String... others) {
        ChatResponse[] next = new ChatResponse[others.length];
        for (int i = 0; i < others.length; i++) {
            next[i] = reply(others[i]);
        }
        when(chatModel.call(any(Prompt.class))).thenReturn(reply(first), next);
    }

    private ChatResponse reply(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }

    private String assessment(String... checks) {
        return "{\"checks\": [" + String.join(",", checks) + "], \"reasoning\": \"Summary of the fit.\"}";
    }

    private String met(String requirement, String evidence) {
        return check(requirement, evidence, true);
    }

    private String notMet(String requirement) {
        return check(requirement, "", false);
    }

    private String check(String requirement, String evidence, boolean met) {
        return "{\"requirement\": \"%s\", \"evidence\": \"%s\", \"met\": %s}".formatted(requirement, evidence, met);
    }
}
