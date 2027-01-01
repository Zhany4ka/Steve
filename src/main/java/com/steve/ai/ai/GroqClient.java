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
 * Client for Groq's OpenAI-compatible chat completions API.
 *
 * <p>Groq used to hard-code its model, temperature and token limit and had no
 * retry path. It now shares request/response/retry helpers with the other
 * providers and honours the configured generation settings.</p>
 */
public class GroqClient {
    private static final String GROQ_API_URL = "https://api.groq.com/openai/v1/chat/completions";
    private static final String DEFAULT_MODEL = "llama-3.1-8b-instant";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

    private final HttpClient client;
    private final String apiKey;
    private final RetryPolicy retryPolicy;

    public GroqClient() {
        this.apiKey = ApiKeyRules.normalize(SteveConfig.OPENAI_API_KEY.get());
        this.retryPolicy = RetryPolicy.defaults();
        this.client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_2)
            .connectTimeout(CONNECT_TIMEOUT)
            .build();
    }

    public String sendRequest(String systemPrompt, String userPrompt) {
        Optional<String> keyProblem = ApiKeyRules.problem(apiKey);
        if (keyProblem.isPresent()) {
            SteveMod.LOGGER.error("Groq: {}", keyProblem.get());
            return null;
        }

        JsonObject requestBody;
        try {
            requestBody = ChatRequestFactory.openAiCompatible(
                ModelRules.orDefault(SteveConfig.GROQ_MODEL.get(), DEFAULT_MODEL),
                SteveConfig.TEMPERATURE.get(),
                SteveConfig.MAX_TOKENS.get(),
                systemPrompt,
                userPrompt);
        } catch (IllegalArgumentException e) {
            SteveMod.LOGGER.error("Groq request settings are invalid: {}", e.getMessage());
            return null;
        }

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(GROQ_API_URL))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + apiKey)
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
                    SteveMod.LOGGER.warn("Groq API request failed with status {}, retrying in {}ms (attempt {}/{})",
                        status, delayMs, attempt + 1, retryPolicy.maxAttempts());
                    if (sleep(delayMs)) {
                        return null;
                    }
                    continue;
                }

                SteveMod.LOGGER.error("Groq API request failed: {} ({})",
                    status, ApiErrorInfo.summarize(response.body(), apiKey));
                return null;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                SteveMod.LOGGER.error("Groq request interrupted");
                return null;
            } catch (Exception e) {
                if (retryPolicy.hasAttemptsLeft(attempt + 1)) {
                    long delayMs = retryPolicy.delayMillis(attempt);
                    SteveMod.LOGGER.warn("Error communicating with Groq API ({}), retrying in {}ms (attempt {}/{})",
                        e.getClass().getSimpleName(), delayMs, attempt + 1, retryPolicy.maxAttempts());
                    if (sleep(delayMs)) {
                        return null;
                    }
                } else {
                    SteveMod.LOGGER.error("Error communicating with Groq API after {} attempts ({})",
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
        ChatResponseParser.Result result = ChatResponseParser.parse(responseBody);
        if (!result.isSuccess()) {
            SteveMod.LOGGER.error("Groq returned an unusable response: {}", result.error());
            return null;
        }
        if (result.truncated()) {
            SteveMod.LOGGER.warn("Groq response was cut off by the token limit (finish_reason={})",
                result.finishReason());
        }
        return result.content();
    }
}
