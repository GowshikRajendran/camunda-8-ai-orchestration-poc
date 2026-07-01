package com.poc.camunda.workers;

import io.camunda.zeebe.spring.client.annotation.JobWorker;
import io.camunda.zeebe.spring.client.annotation.VariablesAsType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class KycWorkflowWorkers {

    private static final Logger log = LoggerFactory.getLogger(KycWorkflowWorkers.class);
    private final RestTemplate restTemplate = new RestTemplate();

    private static final String OPENROUTER_URL = "https://openrouter.ai/api/v1/chat/completions";
    private static final String CODE = "";

    @JobWorker(type = "llm-orchestrator")
    public Map<String, Object> orchestrate(@VariablesAsType Map<String, Object> variables) {
        log.info("🧠 [LLM Orchestrator] Building context payload for evaluation...");

        String customerName = (String) variables.get("customerName");
        Boolean customerExists = (Boolean) variables.get("customerExists");
        Boolean isKycCompliant = (Boolean) variables.get("isKycCompliant");

        // 1. Construct the message prompt showing the LLM the current runtime context state
        String userPrompt = String.format(
                "Current Context Status:\n- customerName: \"%s\"\n- customerExists: %s\n- isKycCompliant: %s\n\n" +
                        "Rules:\n1. If customerExists is missing, respond EXACTLY with 'getCustomer'.\n" +
                        "2. If customerExists is true but isKycCompliant is missing, respond EXACTLY with 'validateKyc'.\n" +
                        "3. If both data points are present, respond EXACTLY with 'complete'.",
                customerName, customerExists, isKycCompliant
        );

        String nextAction = "complete"; // safe fallback Default
        try {
            // 2. Setup standard HTTP Post payload headers
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(CODE);
            headers.set("HTTP-Referer", "http://localhost:8090");

/*            Map<String, Object> requestBody = Map.of(
                    "model", "openai/gpt-4o",
                    "messages", List.of(
                            Map.of("role", "system", "content", "You are an orchestration router. You must only reply with one of these three exact words based on rules: 'getCustomer', 'validateKyc', or 'complete'."),
                            Map.of("role", "user", "content", userPrompt)
                    )
            );*/
            // Update this section inside orchestrate()
            Map<String, Object> requestBody = Map.of(
                    "model", "openai/gpt-4o",
                    "max_tokens", 1000,  // <--- ADD THIS LINE to cap the token usage
                    "messages", List.of(
                            Map.of("role", "system", "content", "You are an orchestration router. You must only reply with one of these three exact words based on rules: 'getCustomer', 'validateKyc', or 'complete'."),
                            Map.of("role", "user", "content", userPrompt)
                    )
            );

            // 1. LOG THE REQUEST BEFORE SENDING
            log.info("🚀 [LLM Request] Sending to OpenRouter: {}", requestBody);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);
            ResponseEntity<Map> response = restTemplate.postForEntity(OPENROUTER_URL, entity, Map.class);

            // 2. LOG THE FULL RESPONSE
            log.info("📥 [LLM Response] Received status {}: {}", response.getStatusCode(), response.getBody());

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                List choices = (List) response.getBody().get("choices");
                if (choices != null && !choices.isEmpty()) {
                    Map firstChoice = (Map) choices.get(0);
                    Map message = (Map) firstChoice.get("message");
                    if (message != null) {
                        nextAction = message.get("content").toString().trim().replaceAll("['\"]", "");
                    }
                }
            }
        } catch (Exception e) {
            log.error("❌ Outbound connection to OpenRouter failed. Falling back to local state engine routing logic...", e);
            // Fallback rule validation layer logic if network drops out
            if (customerExists == null) nextAction = "getCustomer";
            else if (Boolean.TRUE.equals(customerExists) && isKycCompliant == null) nextAction = "validateKyc";
        }

        log.info("🧠 [LLM Decision Received] Action determined: '{}'", nextAction);

        Map<String, Object> outputUpdates = new HashMap<>();
        outputUpdates.put("nextAction", nextAction);

        if ("complete".equals(nextAction)) {
            boolean finalResult = Boolean.TRUE.equals(customerExists) && Boolean.TRUE.equals(isKycCompliant);
            outputUpdates.put("isKycValid", finalResult);
        }

        return outputUpdates;
    }

    @JobWorker(type = "get-customer-tool")
    public Map<String, Object> getCustomerDetails(@VariablesAsType Map<String, Object> variables) {
        String customerName = (String) variables.get("customerName");
        log.info("➔ [Tool Execution] Querying profile registry for: {}", customerName);
        return Map.of("customerExists", "Gowshik".equalsIgnoreCase(customerName), "customerTier", "Premium");
    }

    @JobWorker(type = "validate-kyc-tool")
    public Map<String, Object> validateKyc(@VariablesAsType Map<String, Object> variables) {
        log.info("➔ [Tool Execution] Evaluating compliance validation structures...");
        return Map.of("isKycCompliant", true);
    }

    @JobWorker(type = "log-final-status")
    public void logFinalStatus(@VariablesAsType Map<String, Object> variables) {
        String customerName = (String) variables.get("customerName");
        boolean isKycValid = Boolean.TRUE.equals(variables.get("isKycValid"));
        log.info("🏁 [Loop Finalized] Process completed. Summary result for '{}' -> Validated Status: {}", customerName, isKycValid);
    }
}