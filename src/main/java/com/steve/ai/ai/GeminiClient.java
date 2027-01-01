package com.steve.ai.ai;

import com.google.gson.JsonObject;
import com.steve.ai.SteveMod;
import com.steve.ai.config.SteveConfig;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

/**
 * Client for Google's Gemini generateContent API.
 *
 * <p>The API key is sent in the {@code x-goog-api-key} header rather than a
 * URL query parameter, so it cannot leak through exception messages or request
 * URLs written to logs. The model comes from configuration, with a validated
 * bundled default.</p>
 */
public class GeminiClient {
    private static final String GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta/models/";
    private static final String DEFAULT_MODEL = "gemini-2.5-flash";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(60);

    private final HttpClient client;
    private final String apiKey;
    private final RetryPolicy retryPolicy;

    public GeminiClient() {
        this.apiKey = ApiKeyRules.normalize(SteveConfig.OPENAI_API_KEY.get());
        this.retryPolicy = RetryPolicy.defaults();
        this.client = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .build();
    }

    public String sendRequest(String systemPrompt, String userPrompt) {
        Optional<String> keyProblem = ApiKeyRules.problem(apiKey);
        if (keyProblem.isPresent()) {
            SteveMod.LOGGER.error("Gemini: {}", keyProblem.get());
            return null;
        }

        String model = ModelRules.orDefault(SteveConfig.GEMINI_MODEL.get(), DEFAULT_MODEL);
        JsonObject requestBody;
        try {
            requestBody = ChatRequestFactory.gemini(
                SteveConfig.TEMPERATURE.get(),
                SteveConfig.MAX_TOKENS.get(),
                systemPrompt,
                userPrompt);
        } catch (IllegalArgumentException e) {
            SteveMod.LOGGER.error("Gemini request settings are invalid: {}", e.getMessage());
            return null;
        }

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(GEMINI_API_BASE + model + ":generateContent"))
            .header("Content-Type", "application/json")
            .header("x-goog-api-key", apiKey)
            .timeout(REQUEST_TIMEOUT)
            .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
            .build();

        for (int attempt = 0; attempt < retryPolicy.maxAttempts(); attempt++) {
            try {
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                int status = response.statusCode();

                if (status == 200) {
                    return parseResponseBody(response.body());
                }

                if (retryPolicy.isRetryableStatus(status) && retryPolicy.hasAttemptsLeft(attempt + 1)) {
                    long delayMs = retryPolicy.delayMillis(attempt,
                        response.headers().firstValue("Retry-After").orElse(null));
                    SteveMod.LOGGER.warn("Gemini API request failed with status {}, retrying in {}ms (attempt {}/{})",
                        status, delayMs, attempt + 1, retryPolicy.maxAttempts());
                    if (sleep(delayMs)) {
                        return null;
                    }
                    continue;
                }

                SteveMod.LOGGER.error("Gemini API request failed: {} ({})",
                    status, ApiErrorInfo.summarize(response.body(), apiKey));
                return null;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                SteveMod.LOGGER.error("Gemini request interrupted");
                return null;
            } catch (Exception e) {
                if (retryPolicy.hasAttemptsLeft(attempt + 1)) {
                    long delayMs = retryPolicy.delayMillis(attempt);
                    SteveMod.LOGGER.warn("Error communicating with Gemini API ({}), retrying in {}ms (attempt {}/{})",
                        e.getClass().getSimpleName(), delayMs, attempt + 1, retryPolicy.maxAttempts());
                    if (sleep(delayMs)) {
                        return null;
                    }
                } else {
                    SteveMod.LOGGER.error("Error communicating with Gemini API after {} attempts ({})",
                        retryPolicy.maxAttempts(), e.getClass().getSimpleName());
                    return null;
                }
            }
        }
        return null;
    }

    /**
     * @return true when interrupted (the interrupt flag is restored)
     */
    private boolean sleep(long delayMs) {
        if (delayMs <= 0) {
            return false;
        }
        try {
            Thread.sleep(delayMs);
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return true;
        }
    }

    private String parseResponseBody(String responseBody) {
        GeminiResponseParser.Result result = GeminiResponseParser.parse(responseBody);
        if (!result.isSuccess()) {
            SteveMod.LOGGER.error("Gemini returned an unusable response: {}", result.error());
            return null;
        }
        if (result.truncated()) {
            SteveMod.LOGGER.warn("Gemini response was cut off by the token limit (finishReason={})",
                result.finishReason());
        }
        return result.content();
    }
}
