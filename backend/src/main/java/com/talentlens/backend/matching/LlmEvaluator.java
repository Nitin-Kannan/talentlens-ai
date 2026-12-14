package com.talentlens.backend.matching;

import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class LlmEvaluator {

    private static final int MAX_RESUME_CHARS = 8000;
    private static final int MAX_ATTEMPTS = 2;

    private static final String SYSTEM_PROMPT = """
            You are an experienced technical recruiter.
            You compare one resume against one job description and judge how well the candidate fits.
            Base every statement only on what the resume actually says. Do not invent experience.
            Be specific: name technologies, roles and years where the resume mentions them.
            Respond only with JSON that matches the requested schema.
            """;

    private final ChatModel chatModel;
    private final String modelName;
    private final BeanOutputConverter<LlmEvaluation> converter = new BeanOutputConverter<>(LlmEvaluation.class);

    public LlmEvaluator(ChatModel chatModel,
                        @Value("${spring.ai.ollama.chat.options.model:qwen2.5:3b}") String modelName) {
        this.chatModel = chatModel;
        this.modelName = modelName;
    }

    public LlmEvaluation evaluate(String jobTitle, String jobDescription, String resumeText) {
        String userPrompt = """
                JOB TITLE:
                %s

                JOB DESCRIPTION:
                %s

                RESUME:
                %s

                Score the fit from 0 to 100, list 2 to 5 strengths and 2 to 5 gaps, and explain the score in 2 or 3 sentences.
                """.formatted(jobTitle, jobDescription, truncate(resumeText));

        OllamaChatOptions options = OllamaChatOptions.builder()
                .model(modelName)
                .temperature(0.2)
                .outputSchema(converter.getJsonSchema())
                .build();

        Prompt prompt = new Prompt(List.of(new SystemMessage(SYSTEM_PROMPT), new UserMessage(userPrompt)), options);

        RuntimeException lastError = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                ChatResponse response = chatModel.call(prompt);
                LlmEvaluation evaluation = converter.convert(response.getResult().getOutput().getText());
                validate(evaluation);
                return evaluation;
            } catch (RuntimeException e) {
                lastError = e;
            }
        }
        throw new LlmEvaluationException("LLM evaluation failed after " + MAX_ATTEMPTS + " attempts: " + lastError.getMessage());
    }

    private void validate(LlmEvaluation evaluation) {
        if (evaluation == null) {
            throw new IllegalStateException("Empty response");
        }
        if (evaluation.score() < 0 || evaluation.score() > 100) {
            throw new IllegalStateException("Score out of range: " + evaluation.score());
        }
        if (evaluation.reasoning() == null || evaluation.reasoning().isBlank()) {
            throw new IllegalStateException("Missing reasoning");
        }
    }

    private String truncate(String text) {
        return text.length() > MAX_RESUME_CHARS ? text.substring(0, MAX_RESUME_CHARS) : text;
    }
}
