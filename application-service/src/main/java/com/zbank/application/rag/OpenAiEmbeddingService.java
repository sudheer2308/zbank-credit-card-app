package com.zbank.application.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zbank.application.exception.BusinessException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** Embeddings are generated only for files explicitly named in rag.allowed-files. */
@Service
public class OpenAiEmbeddingService {
    private static final Logger log = LoggerFactory.getLogger(OpenAiEmbeddingService.class);
    private final RestClient client;
    private final String apiKey;
    private final String model;
    private final ObjectMapper mapper;

    public OpenAiEmbeddingService(RestClient.Builder builder, ObjectMapper mapper,
            @Value("${openai.api-key:}") String apiKey,
            @Value("${openai.base-url:https://api.openai.com/v1}") String baseUrl,
            @Value("${rag.embeddings-model:text-embedding-3-small}") String model) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(30));
        this.client = builder.requestFactory(factory).baseUrl(baseUrl).build();
        this.mapper = mapper;
        this.apiKey = apiKey;
        this.model = model;
    }

    public List<Double> embed(String text) {
        return embedAll(List.of(text)).get(0);
    }

    public List<List<Double>> embedAll(List<String> texts) {
        if (texts == null || texts.isEmpty()) return List.of();
        if (apiKey.isBlank()) throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE,
                "The AI assistant is not configured yet. Set OPENAI_API_KEY on the application service.");
        try {
            JsonNode response = client.post().uri("/embeddings")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("model", model, "input", texts, "encoding_format", "float"))
                    .retrieve().body(JsonNode.class);
            JsonNode data = response == null ? null : response.path("data");
            if (data == null || !data.isArray() || data.size() != texts.size())
                throw new IllegalStateException("Embedding response had no vector");
            List<List<Double>> result = new ArrayList<>(java.util.Collections.nCopies(texts.size(), null));
            for (JsonNode item : data) {
                int index = item.path("index").asInt(-1);
                JsonNode vector = item.path("embedding");
                if (index < 0 || index >= texts.size() || !vector.isArray() || vector.isEmpty())
                    throw new IllegalStateException("Embedding response had an invalid vector");
                List<Double> values = new ArrayList<>(vector.size());
                vector.forEach(value -> values.add(value.asDouble()));
                result.set(index, values);
            }
            return result;
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            String code = upstreamErrorCode(e);
            log.warn("OpenAI embeddings request failed: status={}, code={}", status, code);
            if (status == 429 && isQuotaError(code)) {
                throw new BusinessException(HttpStatus.BAD_GATEWAY,
                        "OpenAI rejected embeddings for quota/credit reasons (" + safeCode(code)
                                + "). Confirm this API key belongs to the organization and project showing the available balance, then restart application-service.");
            }
            if (status == 429 && isRateLimitError(code)) {
                throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS,
                        "OpenAI temporarily rate-limited embeddings (" + safeCode(code) + "). Wait briefly and retry.");
            }
            throw new BusinessException(HttpStatus.BAD_GATEWAY,
                    status == 429 ? "OpenAI rejected the embeddings request (" + safeCode(code)
                            + "). Check the API project's limits and retry."
                            : "OpenAI embeddings request failed with HTTP " + status + ".");
        } catch (RestClientException e) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "Could not reach the OpenAI embeddings service.");
        }
    }

    private String upstreamErrorCode(RestClientResponseException exception) {
        try {
            JsonNode root = mapper.readTree(exception.getResponseBodyAsString());
            return root.path("error").path("code").asText(
                    root.path("error").path("type").asText("unknown"));
        } catch (Exception ignored) {
            return "unknown";
        }
    }

    private boolean isQuotaError(String code) {
        return code.contains("quota") || code.contains("credit") || code.contains("spend")
                || code.contains("usage_limit");
    }

    private boolean isRateLimitError(String code) {
        return code.contains("rate_limit") || code.contains("requests") || code.contains("tokens");
    }

    private String safeCode(String code) {
        return code.matches("[A-Za-z0-9_-]{1,80}") ? code : "unknown";
    }
}
