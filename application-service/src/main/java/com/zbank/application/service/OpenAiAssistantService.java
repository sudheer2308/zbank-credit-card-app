package com.zbank.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zbank.application.dto.AssistantChatRequest;
import com.zbank.application.dto.AssistantChatResponse;
import com.zbank.application.exception.BusinessException;
import com.zbank.application.rag.RagKnowledgeService;
import com.zbank.application.rag.RetrievedKnowledge;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

@Service
public class OpenAiAssistantService {
    private static final String INSTRUCTIONS = """
            You are ZBank's friendly credit-card support assistant. Answer questions about the demo bank and guide customers through application, fraud-reporting, and callback-request flows.
            Never claim an application, fraud report, payment, card block, or callback has been submitted. The customer must complete the secure ZBank form and explicitly submit it.
            Do not ask for or repeat passwords, PINs, full card numbers, CVV, full identity document numbers, or authentication tokens. If provided, tell the user not to share them and do not include them in your reply.
            Do not make credit, fraud, or eligibility decisions. Explain that a human team reviews reports and applications. Give concise, practical guidance and ask one question at a time when details are missing.
            Return only the requested JSON. Set action to START_APPLICATION when the user wants to apply; REPORT_FRAUD for suspected unauthorized transactions; REQUEST_CALLBACK when they ask a person to contact them; otherwise NONE.
            """;

    private final RestClient client;
    private final ObjectMapper mapper;
    private final String apiKey;
    private final String model;
    private final ObjectProvider<RagKnowledgeService> knowledgeProvider;

    public OpenAiAssistantService(RestClient.Builder builder, ObjectMapper mapper,
                                  @Value("${openai.api-key:}") String apiKey,
                                  @Value("${openai.model:gpt-4o-mini}") String model,
                                  @Value("${openai.base-url:https://api.openai.com/v1}") String baseUrl,
                                  ObjectProvider<RagKnowledgeService> knowledgeProvider) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(30));
        this.client = builder.requestFactory(requestFactory).baseUrl(baseUrl).build();
        this.mapper = mapper;
        this.apiKey = apiKey;
        this.model = model;
        this.knowledgeProvider = knowledgeProvider;
    }

    public AssistantChatResponse chat(AssistantChatRequest request) {
        if (apiKey.isBlank()) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The AI assistant is not configured yet. Set OPENAI_API_KEY on the application service.");
        }
        List<Map<String, String>> input = new ArrayList<>();
        for (AssistantChatRequest.Turn turn : request.messages()) {
            String role = turn.role().toLowerCase();
            if (!role.equals("user") && !role.equals("assistant")) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "Chat messages may only have user or assistant roles");
            }
            input.add(Map.of("role", role, "content", turn.content().trim()));
        }
        if (!request.messages().get(request.messages().size() - 1).role().equalsIgnoreCase("user")) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "The latest chat message must be from the user");
        }
        RagKnowledgeService knowledge = knowledgeProvider.getIfAvailable();
        String latestQuestion = request.messages().get(request.messages().size() - 1).content().trim();
        List<RetrievedKnowledge> passages = knowledge == null ? List.of() : knowledge.retrieve(latestQuestion);
        Map<String, Object> schema = Map.of(
                "type", "json_schema", "name", "zbank_assistant_reply", "strict", true,
                "schema", Map.of(
                        "type", "object", "additionalProperties", false,
                        "properties", Map.of(
                                "reply", Map.of("type", "string"),
                                "action", Map.of("type", "string", "enum", List.of("NONE", "START_APPLICATION", "REPORT_FRAUD", "REQUEST_CALLBACK"))),
                        "required", List.of("reply", "action")));
        Map<String, Object> payload = Map.of(
                "model", model,
                "instructions", INSTRUCTIONS + "\n\n" + (knowledge == null
                        ? "The approved-document retrieval feature is disabled. Do not invent ZBank product policy; offer support for product-specific questions."
                        : knowledge.context(passages)),
                "input", input,
                "store", false,
                "max_output_tokens", 500,
                "text", Map.of("format", schema));
        try {
            JsonNode response = client.post().uri("/responses")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload).retrieve().body(JsonNode.class);
            String output = extractOutput(response);
            JsonNode result = mapper.readTree(output);
            String reply = result.path("reply").asText("").trim();
            String action = result.path("action").asText("NONE");
            if (reply.isBlank()) throw new IllegalStateException("Empty assistant response");
            if (!List.of("NONE", "START_APPLICATION", "REPORT_FRAUD", "REQUEST_CALLBACK").contains(action)) action = "NONE";
            return new AssistantChatResponse(reply, action, knowledge == null ? List.of() : knowledge.sources(passages));
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            if (status == 401 || status == 403) {
                throw new BusinessException(HttpStatus.BAD_GATEWAY,
                        "OpenAI rejected the API key. Recheck OPENAI_API_KEY in the ApplicationServiceApp run configuration, then restart that service.");
            }
            if (status == 429) {
                throw new BusinessException(HttpStatus.BAD_GATEWAY,
                        "OpenAI rate limit or usage quota reached. Check API project billing and limits, then retry.");
            }
            if (status == 400) {
                throw new BusinessException(HttpStatus.BAD_GATEWAY,
                        "OpenAI rejected the request. Check that OPENAI_MODEL is available to this API project.");
            }
            throw new BusinessException(HttpStatus.BAD_GATEWAY,
                    "OpenAI returned HTTP " + status + ". Check the OpenAI API project status and retry.");
        } catch (ResourceAccessException e) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY,
                    "The application service could not reach OpenAI. Check internet access or proxy settings, then retry.");
        } catch (RestClientException e) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY,
                    "The application service could not complete the OpenAI request. Check its connection and retry.");
        } catch (Exception e) {
            if (e instanceof BusinessException business) throw business;
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "The AI assistant returned an invalid response. Please try again.");
        }
    }

    private String extractOutput(JsonNode response) {
        if (response == null) throw new IllegalStateException("No response body");
        for (JsonNode item : response.path("output")) {
            if (!"message".equals(item.path("type").asText())) continue;
            for (JsonNode content : item.path("content")) {
                if ("output_text".equals(content.path("type").asText())) return content.path("text").asText();
            }
        }
        throw new IllegalStateException("No output text");
    }
}
