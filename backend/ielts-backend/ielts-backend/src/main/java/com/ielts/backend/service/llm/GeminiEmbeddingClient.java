package com.ielts.backend.service.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.config.LlmConfig;
import com.ielts.backend.exception.customException.LlmTimeoutException;
import com.ielts.backend.exception.customException.LlmUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * {@link EmbeddingClient} on the Gemini API ({@code batchEmbedContents}). Vectors shorter than the model's full size
 * are not normalized by Gemini, so they are scaled to unit length here (cosine search in Neo4j).
 *
 * <p>A rate limit (429, common on a free key) or a busy server (503) is retried after the delay Gemini asks for
 * ({@code RetryInfo.retryDelay} or {@code Retry-After}), else after a growing pause, up to {@link #MAX_ATTEMPTS}.
 * Texts of the knowledge base are sent at most {@link #TEXTS_PER_MINUTE} per minute, over all calls (the ingest
 * sends small batches one after another).
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.llm.provider", havingValue = "gemini", matchIfMissing = true)
public class GeminiEmbeddingClient implements EmbeddingClient {

    private static final String BATCH_URL_TEMPLATE =
            "https://generativelanguage.googleapis.com/v1beta/models/%s:batchEmbedContents";
    /** Requests per batchEmbedContents call (the API accepts up to 100). */
    static final int MAX_BATCH = 50;
    /** Attempts of the knowledge base ingest (a batch job: it can wait for the rate limit). */
    static final int MAX_ATTEMPTS = 5;
    /** Attempts of a chatbot question. */
    static final int QUERY_ATTEMPTS = 1;
    static final long MAX_WAIT_MS = 65_000;
    /**
     * Knowledge base texts embedded per minute at most. Each text of a batch counts as one request towards the free
     * tier's limit, so a batch that would go over it waits instead of running into a 429.
     */
    static final int TEXTS_PER_MINUTE = 100;
    static final long WINDOW_MS = 60_000;
    private static final Pattern RETRY_DELAY = Pattern.compile("\"retryDelay\"\\s*:\\s*\"(\\d+)(?:\\.\\d+)?s\"");

    /** Waits between attempts; replaced in tests. */
    interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    private final LlmConfig config;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final Sleeper sleeper;
    private final LongSupplier clock;
    /** Knowledge base batches sent in the last {@link #WINDOW_MS}: {sent at (ms), number of texts}. */
    private final Deque<long[]> sentBatches = new ArrayDeque<>();

    /** With a ready client (tests bind a mock server to it and do not wait). */
    GeminiEmbeddingClient(LlmConfig config, ObjectMapper objectMapper, RestClient restClient, Sleeper sleeper) {
        this(config, objectMapper, restClient, sleeper, System::currentTimeMillis);
    }

    GeminiEmbeddingClient(LlmConfig config, ObjectMapper objectMapper, RestClient restClient, Sleeper sleeper,
                          LongSupplier clock) {
        this.config = config;
        this.objectMapper = objectMapper;
        this.restClient = restClient;
        this.sleeper = sleeper;
        this.clock = clock;
    }

    @Autowired
    public GeminiEmbeddingClient(LlmConfig config, ObjectMapper objectMapper) {
        this(config, objectMapper, RestClient.builder().requestFactory(requestFactory(config)).build(),
                Thread::sleep);
    }

    private static SimpleClientHttpRequestFactory requestFactory(LlmConfig config) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(10));
        int timeoutSec = config.getTimeoutSeconds() != null ? config.getTimeoutSeconds() : 30;
        requestFactory.setReadTimeout(Duration.ofSeconds(timeoutSec));
        return requestFactory;
    }

    @Override
    public List<float[]> embedDocuments(List<Document> documents) {
        List<float[]> vectors = new ArrayList<>(documents.size());
        for (int from = 0; from < documents.size(); from += MAX_BATCH) {
            List<Map<String, Object>> requests = new ArrayList<>();
            for (Document doc : documents.subList(from, Math.min(from + MAX_BATCH, documents.size()))) {
                Map<String, Object> request = request(doc.text(), "RETRIEVAL_DOCUMENT");
                if (doc.title() != null && !doc.title().isBlank()) {
                    request.put("title", doc.title());
                }
                requests.add(request);
            }
            awaitRateBudget(requests.size());
            vectors.addAll(call(requests, MAX_ATTEMPTS));
        }
        return vectors;
    }

    /** Waits until {@code texts} more fit in the last minute's budget, then counts them as sent. */
    private synchronized void awaitRateBudget(int texts) {
        while (true) {
            long now = clock.getAsLong();
            while (!sentBatches.isEmpty() && sentBatches.peekFirst()[0] <= now - WINDOW_MS) {
                sentBatches.pollFirst();
            }
            long used = sentBatches.stream().mapToLong(b -> b[1]).sum();
            if (sentBatches.isEmpty() || used + texts <= TEXTS_PER_MINUTE) {
                sentBatches.addLast(new long[] {now, texts});
                return;
            }
            long waitMs = sentBatches.peekFirst()[0] + WINDOW_MS - now;
            log.info("Gemini embedding: {} texts sent in the last minute, waiting {} s", used, (waitMs + 999) / 1000);
            pause(waitMs);
        }
    }

    /**
     * Asked while a learner waits for the chatbot: one attempt, no waiting on a rate limit (Gemini asks for 30 s
     * or more, which the answer deadline cannot afford).
     */
    @Override
    public float[] embedQuery(String text) {
        return call(List.of(request(text, "RETRIEVAL_QUERY")), QUERY_ATTEMPTS).get(0);
    }

    @Override
    public String getModelName() {
        return config.getEmbeddingModel() != null && !config.getEmbeddingModel().isBlank()
                ? config.getEmbeddingModel()
                : "gemini-embedding-001";
    }

    @Override
    public int dimensions() {
        return config.getEmbeddingDimensions() != null ? config.getEmbeddingDimensions() : 768;
    }

    private Map<String, Object> request(String text, String taskType) {
        Map<String, Object> request = new HashMap<>();
        request.put("model", "models/" + getModelName());
        request.put("content", Map.of("parts", List.of(Map.of("text", text))));
        request.put("taskType", taskType);
        request.put("outputDimensionality", dimensions());
        return request;
    }

    private List<float[]> call(List<Map<String, Object>> requests, int maxAttempts) {
        if (config.getApiKey() == null || config.getApiKey().isBlank()) {
            throw new LlmUnavailableException(
                    "Gemini API key is not configured (check GEMINI_API_KEY environment variable)");
        }
        String body;
        try {
            body = postWithRetry(requests, maxAttempts);
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.Forbidden ex) {
            throw new LlmUnavailableException("Gemini API key is invalid or unauthorized", ex);
        } catch (HttpClientErrorException | HttpServerErrorException ex) {
            log.error("Gemini embedding error ({}): {}", ex.getStatusCode(), ex.getResponseBodyAsString());
            throw new LlmUnavailableException("Gemini embedding error: " + ex.getStatusCode(), ex);
        } catch (ResourceAccessException ex) {
            if (ex.getMessage() != null && ex.getMessage().toLowerCase().contains("timed out")) {
                throw new LlmTimeoutException("Gemini embedding request timed out", ex);
            }
            throw new LlmUnavailableException("Cannot connect to Gemini API", ex);
        }
        return parse(body, requests.size());
    }

    private String postWithRetry(List<Map<String, Object>> requests, int maxAttempts) {
        for (int attempt = 1; ; attempt++) {
            try {
                // The key goes in a header, never in the URL: Spring puts the request URL into I/O error messages
                return restClient.post()
                        .uri(String.format(BATCH_URL_TEMPLATE, getModelName()))
                        .header("x-goog-api-key", config.getApiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("requests", requests))
                        .retrieve()
                        .body(String.class);
            } catch (HttpClientErrorException.TooManyRequests | HttpServerErrorException.ServiceUnavailable ex) {
                if (attempt >= maxAttempts) {
                    throw ex;
                }
                long waitMs = retryDelayMs(ex.getResponseHeaders() != null
                        ? ex.getResponseHeaders().getFirst("Retry-After") : null, ex.getResponseBodyAsString(), attempt);
                log.warn("Gemini embedding {} (attempt {}/{}), retrying in {} s", ex.getStatusCode(), attempt,
                        maxAttempts, waitMs / 1000);
                pause(waitMs);
            }
        }
    }

    private void pause(long millis) {
        try {
            sleeper.sleep(millis);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new LlmUnavailableException("Interrupted while waiting for the Gemini rate limit", ie);
        }
    }

    /** The delay Gemini asks for, else 10 s, 20 s, 40 s...; never more than {@link #MAX_WAIT_MS}. */
    static long retryDelayMs(String retryAfterHeader, String body, int attempt) {
        long seconds = -1;
        if (retryAfterHeader != null && retryAfterHeader.strip().matches("\\d+")) {
            seconds = Long.parseLong(retryAfterHeader.strip());
        } else if (body != null) {
            Matcher m = RETRY_DELAY.matcher(body);
            if (m.find()) {
                seconds = Long.parseLong(m.group(1)) + 1;
            }
        }
        long millis = seconds >= 0 ? seconds * 1000 : 10_000L << Math.min(attempt - 1, 4);
        return Math.min(Math.max(millis, 1000), MAX_WAIT_MS);
    }

    private List<float[]> parse(String body, int expected) {
        JsonNode embeddings;
        try {
            embeddings = objectMapper.readTree(body == null ? "" : body).path("embeddings");
        } catch (Exception e) {
            throw new LlmUnavailableException("Malformed Gemini embedding response", e);
        }
        if (!embeddings.isArray() || embeddings.size() != expected) {
            throw new LlmUnavailableException("Gemini returned " + embeddings.size() + " embeddings for "
                    + expected + " texts");
        }
        List<float[]> vectors = new ArrayList<>(expected);
        for (JsonNode embedding : embeddings) {
            JsonNode values = embedding.path("values");
            if (!values.isArray() || values.size() != dimensions()) {
                throw new LlmUnavailableException("Gemini embedding has " + values.size() + " values, expected "
                        + dimensions());
            }
            float[] vector = new float[values.size()];
            for (int i = 0; i < vector.length; i++) {
                vector[i] = (float) values.get(i).asDouble();
            }
            vectors.add(normalize(vector));
        }
        return vectors;
    }

    static float[] normalize(float[] vector) {
        double norm = 0;
        for (float v : vector) {
            norm += v * v;
        }
        norm = Math.sqrt(norm);
        if (norm == 0) {
            return vector;
        }
        for (int i = 0; i < vector.length; i++) {
            vector[i] = (float) (vector[i] / norm);
        }
        return vector;
    }
}
