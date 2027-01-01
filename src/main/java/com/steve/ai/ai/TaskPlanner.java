package com.steve.ai.ai;

import com.steve.ai.SteveMod;
import com.steve.ai.action.Task;
import com.steve.ai.config.SteveConfig;
import com.steve.ai.entity.SteveEntity;
import com.steve.ai.memory.WorldKnowledge;

import java.util.List;

public class TaskPlanner {
    private final OpenAIClient openAIClient;
    private final GeminiClient geminiClient;
    private final GroqClient groqClient;

    public TaskPlanner() {
        this.openAIClient = new OpenAIClient();
        this.geminiClient = new GeminiClient();
        this.groqClient = new GroqClient();
    }

    public ResponseParser.ParsedResponse planTasks(SteveEntity steve, String command) {
        try {
            String systemPrompt = PromptBuilder.buildSystemPrompt();
            WorldKnowledge worldKnowledge = new WorldKnowledge(steve);
            String userPrompt = PromptBuilder.buildUserPrompt(steve, command, worldKnowledge);
            
            String configuredProvider = SteveConfig.AI_PROVIDER.get();
            String provider = ProviderRules.normalize(configuredProvider);
            if (!ProviderRules.isKnown(configuredProvider)) {
                SteveMod.LOGGER.warn("Unknown AI provider '{}', using {}", configuredProvider, provider);
            }
            SteveMod.LOGGER.info("Requesting AI plan for Steve '{}' using {}: {}", steve.getSteveName(), provider, command);
            
            String response = getAIResponse(provider, systemPrompt, userPrompt);
            
            if (response == null) {
                SteveMod.LOGGER.error("Failed to get AI response for command: {}", command);
                return null;
            }

            ResponseParser.ParsedResponse parsedResponse = ResponseParser.parseAIResponse(response);

            if (parsedResponse == null) {
                SteveMod.LOGGER.error("Failed to parse AI response");
                return null;
            }

            List<Task> plannedTasks = parsedResponse.getTasks();
            List<Task> validTasks = validateAndFilterTasks(plannedTasks);
            int rejected = plannedTasks.size() - validTasks.size();
            if (rejected > 0) {
                SteveMod.LOGGER.warn("Dropped {} of {} planned tasks that failed schema validation",
                    rejected, plannedTasks.size());
            }
            if (validTasks.isEmpty() && !plannedTasks.isEmpty()) {
                // Never report success for a plan whose every step was rejected.
                SteveMod.LOGGER.error("All {} planned tasks failed validation", plannedTasks.size());
                return null;
            }

            SteveMod.LOGGER.info("Plan: {} ({} tasks)", parsedResponse.getPlan(), validTasks.size());

            return new ResponseParser.ParsedResponse(parsedResponse.getReasoning(), parsedResponse.getPlan(), validTasks);
            
        } catch (Exception e) {
            SteveMod.LOGGER.error("Error planning tasks", e);
            return null;
        }
    }

    private String getAIResponse(String provider, String systemPrompt, String userPrompt) {
        String response = switch (provider) {
            case "groq" -> groqClient.sendRequest(systemPrompt, userPrompt);
            case "gemini" -> geminiClient.sendRequest(systemPrompt, userPrompt);
            case "openai" -> openAIClient.sendRequest(systemPrompt, userPrompt);
            default -> {
                // ProviderRules.normalize guarantees this is the default provider.
                yield groqClient.sendRequest(systemPrompt, userPrompt);
            }
        };
        
        if (response == null && ProviderRules.shouldFallBackToDefault(provider)) {
            SteveMod.LOGGER.warn("{} failed, trying Groq as fallback", provider);
            response = groqClient.sendRequest(systemPrompt, userPrompt);
        }
        
        return response;
    }

    /**
     * Delegates to the Forge-free schema in {@link TaskValidator}.
     */
    public boolean validateTask(Task task) {
        return TaskValidator.isValid(task);
    }

    /**
     * Returns the valid tasks in their original order. Null input yields an empty list.
     */
    public List<Task> validateAndFilterTasks(List<Task> tasks) {
        return TaskValidator.filterValid(tasks);
    }
}
