package com.ielts.backend.service.chat.knowledge;

import com.ielts.backend.dto.response.KnowledgeIngestResponse;
import com.ielts.backend.dto.response.KnowledgeSearchHitResponse;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.service.kg.KgVectorClient;
import com.ielts.backend.service.kg.KgVectorClient.ChunkHit;
import com.ielts.backend.service.kg.KgVectorClient.ChunkLinks;
import com.ielts.backend.service.kg.KgVectorClient.ChunkWrite;
import com.ielts.backend.service.llm.EmbeddingClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeIngestorTest {

    private static final KnowledgeChunk SAME = new KnowledgeChunk("band:BD_W_GRA_6", KnowledgeChunk.BAND_DESCRIPTOR,
            "BD_W_GRA_6", "GRA 6", "mix", List.of("BD_W_GRA_6", "CRIT_W_GRA"));
    private static final KnowledgeChunk CHANGED = new KnowledgeChunk("lesson:RES_LESSON_ARTICLE_01#1",
            KnowledgeChunk.LESSON, "RES_LESSON_ARTICLE_01", "Mạo từ", "a / an / the", List.of("SUB_ARTICLE"));

    private KnowledgeSourceReader reader;
    private EmbeddingClient embeddings;
    private KgVectorClient vectors;
    private KnowledgeIngestor ingestor;

    @BeforeEach
    void setUp() {
        reader = mock(KnowledgeSourceReader.class);
        embeddings = mock(EmbeddingClient.class);
        vectors = mock(KgVectorClient.class);
        ingestor = new KnowledgeIngestor(reader, embeddings, vectors);
        when(embeddings.getModelName()).thenReturn("gemini-embedding-001");
        when(embeddings.dimensions()).thenReturn(3);
        when(reader.readAll()).thenReturn(List.of(SAME, CHANGED));
    }

    @Test
    @SuppressWarnings("unchecked")
    void embedsOnlyTheNewOrChangedChunks_relinksEveryChunk_andDeletesTheStaleOnes() {
        String sameHash = KnowledgeChunker.hash("gemini-embedding-001", 3, SAME.title(), SAME.text());
        when(vectors.ensureSchema(3)).thenReturn(false);
        when(vectors.chunkHashes()).thenReturn(Map.of(SAME.id(), sameHash, CHANGED.id(), "old", "rubric:gone", "x"));
        when(embeddings.embedDocuments(anyList())).thenReturn(List.of(new float[] {1, 0, 0}));
        when(vectors.deleteChunksExcept(anyList())).thenReturn(1);

        KnowledgeIngestResponse report = ingestor.reindex();

        ArgumentCaptor<List<EmbeddingClient.Document>> docs = ArgumentCaptor.forClass(List.class);
        verify(embeddings).embedDocuments(docs.capture());
        assertThat(docs.getValue()).containsExactly(new EmbeddingClient.Document("Mạo từ", "a / an / the"));
        ArgumentCaptor<List<ChunkWrite>> writes = ArgumentCaptor.forClass(List.class);
        verify(vectors).upsertChunks(writes.capture());
        assertThat(writes.getValue()).extracting(ChunkWrite::id).containsExactly(CHANGED.id());
        assertThat(writes.getValue().get(0).hash())
                .isEqualTo(KnowledgeChunker.hash("gemini-embedding-001", 3, "Mạo từ", "a / an / the"));
        ArgumentCaptor<List<ChunkLinks>> links = ArgumentCaptor.forClass(List.class);
        verify(vectors).relink(links.capture());
        assertThat(links.getValue()).extracting(ChunkLinks::id).containsExactly(SAME.id(), CHANGED.id());
        verify(vectors).deleteChunksExcept(List.of(SAME.id(), CHANGED.id()));

        assertThat(report.getTotal()).isEqualTo(2);
        assertThat(report.getEmbedded()).isEqualTo(1);
        assertThat(report.getUnchanged()).isEqualTo(1);
        assertThat(report.getDeleted()).isEqualTo(1);
        assertThat(report.getBySource()).containsEntry("LESSON", 1).containsEntry("BAND_DESCRIPTOR", 1);
    }

    @Test
    void nothingChanged_noEmbeddingCall() {
        when(vectors.chunkHashes()).thenReturn(Map.of(
                SAME.id(), KnowledgeChunker.hash("gemini-embedding-001", 3, SAME.title(), SAME.text()),
                CHANGED.id(), KnowledgeChunker.hash("gemini-embedding-001", 3, CHANGED.title(), CHANGED.text())));

        KnowledgeIngestResponse report = ingestor.reindex();

        verify(embeddings, never()).embedDocuments(anyList());
        verify(vectors, never()).upsertChunks(anyList());
        assertThat(report.getEmbedded()).isZero();
    }

    @Test
    void search_embedsTheQuestion_andReturnsTheHits() {
        float[] query = {0, 1, 0};
        when(embeddings.embedQuery("khi nào dùng the")).thenReturn(query);
        when(vectors.search(query, 5)).thenReturn(List.of(new ChunkHit(CHANGED.id(), "Mạo từ", "a / an / the",
                "LESSON", "RES_LESSON_ARTICLE_01", 0.91, List.of("SUB_ARTICLE"))));

        List<KnowledgeSearchHitResponse> hits = ingestor.search("  khi nào dùng the ", null);

        assertThat(hits).hasSize(1);
        assertThat(hits.get(0).getScore()).isEqualTo(0.91);
        assertThat(hits.get(0).getLinks()).containsExactly("SUB_ARTICLE");
        assertThatThrownBy(() -> ingestor.search(" ", 5)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ingestor.search("x", 21)).isInstanceOf(BadRequestException.class);
    }
}
