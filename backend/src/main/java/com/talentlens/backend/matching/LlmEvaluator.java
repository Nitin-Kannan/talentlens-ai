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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@Component
public class LlmEvaluator {

    private static final int MAX_RESUME_CHARS = 8000;
    private static final int MAX_ATTEMPTS = 2;
    private static final int MAX_MUST_HAVES = 8;
    private static final int MAX_NICE_TO_HAVES = 6;
    private static final double MUST_HAVE_WEIGHT = 80;
    private static final double NICE_TO_HAVE_WEIGHT = 20;

    private static final String REQUIREMENTS_PROMPT = """
            You are an experienced technical recruiter.
            Read the job description and list its requirements.
            Must-haves are the skills and experience the job says are required.
            Nice-to-haves are the skills the job calls optional, preferred or a bonus.
            Keep each requirement short and specific, for example "Java and Spring Boot" or "Kafka or RabbitMQ".
            List at most 8 must-haves and at most 6 nice-to-haves. Do not invent requirements.
            Respond only with JSON that matches the requested schema.
            """;

    private static final String ASSESSMENT_PROMPT = """
            You are an experienced technical recruiter.
            You check one resume against a fixed list of job requirements.
            Return exactly one check for every requirement, in the same order as the list.
            For each requirement, first copy the words from the resume that show that exact requirement into evidence, then decide if it is met.
            The evidence must be about the same requirement, not about the one before or after it.
            Mark a requirement as met only if the evidence proves it.
            If the requirement allows alternatives, such as "Kafka or RabbitMQ", any one of them counts as met.
            If the resume does not show it, mark it as not met and leave the evidence empty.
            Never invent experience that the resume does not mention.
            Keep the reasoning consistent with the checks.
            Respond only with JSON that matches the requested schema.
            """;

    private final ChatModel chatModel;
    private final String modelName;
    private final BeanOutputConverter<JobRequirements> requirementsConverter =
            new BeanOutputConverter<>(JobRequirements.class);
    private final BeanOutputConverter<ResumeAssessment> assessmentConverter =
            new BeanOutputConverter<>(ResumeAssessment.class);

    public LlmEvaluator(ChatModel chatModel,
                        @Value("${spring.ai.ollama.chat.options.model:qwen2.5:3b}") String modelName) {
        this.chatModel = chatModel;
        this.modelName = modelName;
    }

    public JobRequirements extractRequirements(String jobTitle, String jobDescription) {
        String userPrompt = """
                JOB TITLE:
                %s

                JOB DESCRIPTION:
                %s
                """.formatted(jobTitle, jobDescription);

        JobRequirements requirements = call(REQUIREMENTS_PROMPT, userPrompt, requirementsConverter, result -> {
            if (result.mustHaves() == null || result.mustHaves().isEmpty()) {
                throw new IllegalStateException("No must-have requirements found");
            }
        });

        return new JobRequirements(
                clean(requirements.mustHaves(), MAX_MUST_HAVES),
                clean(requirements.niceToHaves(), MAX_NICE_TO_HAVES));
    }

    public LlmEvaluation evaluate(JobRequirements requirements, String resumeText) {
        List<String> all = new ArrayList<>(requirements.mustHaves());
        all.addAll(requirements.niceToHaves());

        StringBuilder list = new StringBuilder();
        for (int i = 0; i < all.size(); i++) {
            list.append(i + 1).append(". ").append(all.get(i)).append('\n');
        }

        String userPrompt = """
                REQUIREMENTS:
                %s
                RESUME:
                %s
                """.formatted(list, truncate(resumeText));

        ResumeAssessment assessment = call(ASSESSMENT_PROMPT, userPrompt, assessmentConverter, result -> {
            if (result.checks() == null || result.checks().size() != all.size()) {
                throw new IllegalStateException("Expected " + all.size() + " checks");
            }
            if (result.reasoning() == null || result.reasoning().isBlank()) {
                throw new IllegalStateException("Missing reasoning");
            }
        });

        int mustCount = requirements.mustHaves().size();
        int mustMet = 0;
        int niceMet = 0;
        List<String> strengths = new ArrayList<>();
        List<String> gaps = new ArrayList<>();

        for (int i = 0; i < all.size(); i++) {
            RequirementCheck check = assessment.checks().get(i);
            boolean mustHave = i < mustCount;
            String requirement = all.get(i);
            boolean met = check.met() && check.evidence() != null && !check.evidence().isBlank();

            if (met) {
                strengths.add(requirement + ": " + singleLine(check.evidence()));
                if (mustHave) {
                    mustMet++;
                } else {
                    niceMet++;
                }
            } else {
                gaps.add(mustHave ? requirement : requirement + " (nice to have)");
            }
        }

        int score = score(mustMet, mustCount, niceMet, all.size() - mustCount);
        return new LlmEvaluation(score, strengths, gaps, assessment.reasoning().strip());
    }

    private int score(int mustMet, int mustCount, int niceMet, int niceCount) {
        double mustRatio = (double) mustMet / mustCount;
        if (niceCount == 0) {
            return (int) Math.round(mustRatio * 100);
        }
        double niceRatio = (double) niceMet / niceCount;
        return (int) Math.round(mustRatio * MUST_HAVE_WEIGHT + niceRatio * NICE_TO_HAVE_WEIGHT);
    }

    private <T> T call(String systemPrompt, String userPrompt,
                       BeanOutputConverter<T> converter, Consumer<T> validator) {
        OllamaChatOptions options = OllamaChatOptions.builder()
                .model(modelName)
                .temperature(0.0)
                .numCtx(8192)
                .outputSchema(converter.getJsonSchema())
                .build();

        Prompt prompt = new Prompt(List.of(new SystemMessage(systemPrompt), new UserMessage(userPrompt)), options);

        RuntimeException lastError = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                ChatResponse response = chatModel.call(prompt);
                T result = converter.convert(response.getResult().getOutput().getText());
                if (result == null) {
                    throw new IllegalStateException("Empty response");
                }
                validator.accept(result);
                return result;
            } catch (RuntimeException e) {
                lastError = e;
            }
        }
        throw new LlmEvaluationException("LLM call failed after " + MAX_ATTEMPTS + " attempts: " + lastError.getMessage());
    }

    private List<String> clean(List<String> items, int max) {
        if (items == null) {
            return List.of();
        }
        return items.stream()
                .filter(item -> item != null && !item.isBlank())
                .map(String::strip)
                .distinct()
                .limit(max)
                .toList();
    }

    private String singleLine(String text) {
        return text.strip().replaceAll("\\s+", " ");
    }

    private String truncate(String text) {
        return text.length() > MAX_RESUME_CHARS ? text.substring(0, MAX_RESUME_CHARS) : text;
    }
}
