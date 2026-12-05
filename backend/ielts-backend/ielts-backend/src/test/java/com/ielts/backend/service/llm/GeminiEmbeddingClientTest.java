package com.ielts.backend.service.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.config.LlmConfig;
import com.ielts.backend.exception.customException.LlmUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

class GeminiEmbeddingClientTest {

    private static final String URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-embedding-001:batchEmbedContents";

    private LlmConfig config;
    private RestClient.Builder restClientBuilder;
    private MockRestServiceServer server;
    private GeminiEmbeddingClient client;
    private final List<Long> waits = new java.util.ArrayList<>();

    @BeforeEach
    void setUp() {
        config = new LlmConfig();
        config.setApiKey("test-key");
        config.setEmbeddingModel("gemini-embedding-001");
        config.setEmbeddingDimensions(3);
        restClientBuilder = RestClient.builder();
        server = MockRestServiceServer.bindTo(restClientBuilder).build();
        client = new GeminiEmbeddingClient(config, new ObjectMapper(), restClientBuilder.build(), waits::add);
    }

    @Test
    void embedsDocuments_withTheirTitle_andScalesTheVectorsToUnitLength() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-key"))
                .andExpect(jsonPath("$.requests[0].model").value("models/gemini-embedding-001"))
                .andExpect(jsonPath("$.requests[0].taskType").value("RETRIEVAL_DOCUMENT"))
                .andExpect(jsonPath("$.requests[0].outputDimensionality").value(3))
                .andExpect(jsonPath("$.requests[0].title").value("Mạo từ"))
                .andExpect(jsonPath("$.requests[0].content.parts[0].text").value("a / an / the"))
                .andExpect(jsonPath("$.requests[1].title").doesNotExist())
                .andRespond(withSuccess("{\"embeddings\":[{\"values\":[3,4,0]},{\"values\":[0,0,2]}]}",
                        MediaType.APPLICATION_JSON));

        List<float[]> vectors = client.embedDocuments(List.of(
                new EmbeddingClient.Document("Mạo từ", "a / an / the"),
                new EmbeddingClient.Document(null, "band 6")));

        assertThat(vectors.get(0)).containsExactly(0.6f, 0.8f, 0f);
        assertThat(vectors.get(1)).containsExactly(0f, 0f, 1f);
        server.verify();
    }

    @Test
    void embedsAQuestion_asARetrievalQuery() {
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.requests[0].taskType").value("RETRIEVAL_QUERY"))
                .andRespond(withSuccess("{\"embeddings\":[{\"values\":[0,2,0]}]}", MediaType.APPLICATION_JSON));

        assertThat(client.embedQuery("Khi nào dùng the?")).containsExactly(0f, 1f, 0f);
    }

    @Test
    void withoutAKey_failsWithoutCallingGemini() {
        config.setApiKey(" ");

        assertThatThrownBy(() -> client.embedQuery("x")).isInstanceOf(LlmUnavailableException.class);
        server.verify();
    }

    @Test
    void aRateLimit_isRetriedAfterTheDelayGeminiAsksFor() {
        String rateLimited = "{\"error\":{\"code\":429,\"status\":\"RESOURCE_EXHAUSTED\",\"details\":["
                + "{\"@type\":\"type.googleapis.com/google.rpc.RetryInfo\",\"retryDelay\":\"37s\"}]}}";
        server.expect(requestTo(URL)).andRespond(withTooManyRequests().body(rateLimited)
                .contentType(MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL))
                .andRespond(withSuccess("{\"embeddings\":[{\"values\":[0,0,5]}]}", MediaType.APPLICATION_JSON));

        assertThat(client.embedDocuments(List.of(new EmbeddingClient.Document(null, "x"))).get(0))
                .containsExactly(0f, 0f, 1f);
        assertThat(waits).containsExactly(38_000L);
        server.verify();
    }

    @Test
    void knowledgeBatches_waitWhenTheNextOneWouldGoOverTheTextsPerMinute() {
        long[] now = {0};
        client = new GeminiEmbeddingClient(config, new ObjectMapper(), restClientBuilder.build(),
                ms -> { waits.add(ms); now[0] += ms; }, () -> now[0]);
        int batch = 20;  // KnowledgeIngestor.EMBED_BATCH
        String response = "{\"embeddings\":[" + "{\"values\":[1,0,0]},".repeat(batch - 1) + "{\"values\":[1,0,0]}]}";
        List<EmbeddingClient.Document> docs = new java.util.ArrayList<>();
        for (int i = 0; i < batch; i++) {
            docs.add(new EmbeddingClient.Document(null, "text " + i));
        }
        int fit = GeminiEmbeddingClient.TEXTS_PER_MINUTE / batch;
        for (int i = 0; i <= fit; i++) {
            server.expect(requestTo(URL)).andRespond(withSuccess(response, MediaType.APPLICATION_JSON));
        }

        for (int i = 0; i < fit; i++) {
            client.embedDocuments(docs);
            now[0] += 1_000;
        }
        // The first batches fit in the minute and go at once; the next waits until the first leaves the window
        assertThat(waits).isEmpty();
        client.embedDocuments(docs);
        assertThat(waits).containsExactly(GeminiEmbeddingClient.WINDOW_MS - fit * 1_000L);
        server.verify();
    }

    @Test
    void retryDelay_fromTheHeader_elseGrowing_andCapped() {
        assertThat(GeminiEmbeddingClient.retryDelayMs("12", null, 1)).isEqualTo(12_000);
        assertThat(GeminiEmbeddingClient.retryDelayMs(null, "{}", 1)).isEqualTo(10_000);
        assertThat(GeminiEmbeddingClient.retryDelayMs(null, "{}", 3)).isEqualTo(40_000);
        assertThat(GeminiEmbeddingClient.retryDelayMs(null, "\"retryDelay\": \"300s\"", 1)).isEqualTo(65_000);
    }

    @Test
    void aRateLimitThatLasts_isUnavailable() {
        for (int i = 0; i < GeminiEmbeddingClient.MAX_ATTEMPTS; i++) {
            server.expect(requestTo(URL)).andRespond(withTooManyRequests());
        }

        assertThatThrownBy(() -> client.embedDocuments(List.of(new EmbeddingClient.Document(null, "x"))))
                .isInstanceOf(LlmUnavailableException.class);
        assertThat(waits).hasSize(GeminiEmbeddingClient.MAX_ATTEMPTS - 1);
    }

    @Test
    void aChatQuestionThatIsRateLimited_failsAtOnce_withoutWaiting() {
        server.expect(requestTo(URL)).andRespond(withTooManyRequests()
                .body("{\"error\":{\"details\":[{\"retryDelay\":\"37s\"}]}}"));

        assertThatThrownBy(() -> client.embedQuery("x")).isInstanceOf(LlmUnavailableException.class);
        assertThat(waits).isEmpty();
        server.verify();
    }

    @Test
    void aWrongVectorSize_orAServerError_isUnavailable() {
        server.expect(requestTo(URL))
                .andRespond(withSuccess("{\"embeddings\":[{\"values\":[1,0]}]}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.embedQuery("x")).isInstanceOf(LlmUnavailableException.class);

        server.reset();
        server.expect(requestTo(URL)).andRespond(withServerError());
        assertThatThrownBy(() -> client.embedQuery("x")).isInstanceOf(LlmUnavailableException.class);
    }
}
