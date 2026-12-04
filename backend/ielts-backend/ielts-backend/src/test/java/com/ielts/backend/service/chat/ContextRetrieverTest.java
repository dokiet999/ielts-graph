package com.ielts.backend.service.chat;

import com.ielts.backend.config.ChatConfig;
import com.ielts.backend.dto.response.DiagnosisResponse;
import com.ielts.backend.dto.response.KgRecommendationResponse;
import com.ielts.backend.dto.response.PersonalizationResponse.NodeRef;
import com.ielts.backend.entity.ChatConversation;
import com.ielts.backend.exception.customException.KgUnavailableException;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.service.KgRecommendationService;
import com.ielts.backend.service.PersonalizationService;
import com.ielts.backend.service.chat.ContextRetriever.ChatContext;
import com.ielts.backend.service.chat.ContextRetriever.ContextChunk;
import com.ielts.backend.service.kg.KgGraphClient;
import com.ielts.backend.service.kg.KgGraphClient.ResourceRow;
import com.ielts.backend.service.kg.KgVectorClient;
import com.ielts.backend.service.kg.KgVectorClient.ChunkHit;
import com.ielts.backend.service.llm.EmbeddingClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ContextRetrieverTest {

    private static final UUID ATTEMPT = UUID.randomUUID();
    private static final float[] QUESTION = {1, 0, 0};

    private EmbeddingClient embeddings;
    private KgVectorClient vectors;
    private KgGraphClient kg;
    private PersonalizationService personalization;
    private KgRecommendationService recommendations;
    private ContextRetriever retriever;

    private static ChunkHit hit(String id, String type, String source, double score) {
        return new ChunkHit(id, id + " title", id + " text", type, source, score, List.of());
    }

    private static NodeRef node(String id, String vi) {
        return NodeRef.builder().id(id).nameVi(vi).nameEn(id).build();
    }

    @BeforeEach
    void setUp() {
        embeddings = mock(EmbeddingClient.class);
        vectors = mock(KgVectorClient.class);
        kg = mock(KgGraphClient.class);
        personalization = mock(PersonalizationService.class);
        recommendations = mock(KgRecommendationService.class);
        ChatConfig config = new ChatConfig();
        config.setContextChunks(3);
        retriever = new ContextRetriever(config, embeddings, vectors, kg, personalization, recommendations,
                mock(UserSubmissionRepository.class));
        when(embeddings.embedQuery(anyString())).thenReturn(QUESTION);
    }

    @Test
    void knowledgeQuestion_keepsTheVectorHitsAboveTheThreshold_andOffersTheLessonsFound() {
        when(vectors.search(QUESTION, 8)).thenReturn(List.of(
                hit("lesson:RES_LESSON_ARTICLE_01#1", "LESSON", "RES_LESSON_ARTICLE_01", 0.86),
                hit("rubric:CRIT_W_GRA:6", "RUBRIC", "CRIT_W_GRA", 0.74),
                hit("band:BD_S_P_5", "BAND_DESCRIPTOR", "BD_S_P_5", 0.62)));
        when(kg.findResource("RES_LESSON_ARTICLE_01")).thenReturn(new ResourceRow("RES_LESSON_ARTICLE_01",
                "Bài giải thích: Mạo từ", null, "lesson", "exercises:" + UUID.randomUUID(), null,
                List.of("ERR_ARTICLE")));

        ChatContext ctx = retriever.retrieve("student_profile", ChatConversation.builder()
                .contextType(ChatConversation.GENERAL).build(), IntentRouter.KNOWLEDGE, "Khi nào dùng the?");

        assertThat(ctx.chunks()).extracting(ContextChunk::id)
                .containsExactly("lesson:RES_LESSON_ARTICLE_01#1", "rubric:CRIT_W_GRA:6");
        assertThat(ctx.learnerData()).isEmpty();
        assertThat(ctx.resources()).containsOnlyKeys("RES_LESSON_ARTICLE_01");
        verify(vectors, never()).searchLinked(any(), any(), any(), anyInt());
    }

    @Test
    @SuppressWarnings("unchecked")
    void submissionQuestion_expandsFromTheLearnersErrorsAndTheBandAimedAt() {
        DiagnosisResponse.Bottleneck gra = DiagnosisResponse.Bottleneck.builder()
                .criterion(node("CRIT_W_GRA", "Ngữ pháp")).band(5).nextBand(6).descriptorId("BD_W_GRA_6")
                .descriptorVi("Kết hợp câu đơn và câu phức.").causeVi("Nhiều lỗi ngữ pháp")
                .errors(List.of(DiagnosisResponse.ErrorEvidence.builder().errorType(node("ERR_ARTICLE", "Lỗi mạo từ"))
                        .count(2).quote("the technology is").suggestion("bỏ the").build()))
                .build();
        when(personalization.getDiagnosis("student_profile", ATTEMPT)).thenReturn(DiagnosisResponse.builder()
                .skill("WRITING").kgSkill("SKILL_W").overallBand(5.5).aimBand(6.0).bottlenecks(List.of(gra))
                .actions(List.of()).plan(List.of()).build());
        when(recommendations.getRecommendations(eq("SKILL_W"), eq("ERR_ARTICLE"), eq("5"), any(), eq("student_profile")))
                .thenReturn(KgRecommendationResponse.builder().recommendations(List.of(
                        KgRecommendationResponse.RecommendationItem.builder().resourceId("RES_B4_NOUNS_01")
                                .nameVi("Nền tảng: danh từ số nhiều và a/an").kind("drill")
                                .sqlRef("exercises:" + UUID.randomUUID())
                                .path(KgRecommendationResponse.RecommendationPath.builder()
                                        .errorType(KgRecommendationResponse.NodeRef.builder().id("ERR_ARTICLE")
                                                .nameVi("Lỗi mạo từ").build()).build())
                                .build())).build());
        when(kg.findAffectedSubSkills("SKILL_W", List.of("ERR_ARTICLE"))).thenReturn(List.of("SUB_ARTICLE"));
        when(vectors.search(QUESTION, 8)).thenReturn(List.of(hit("rubric:CRIT_W_CC:6", "RUBRIC", "CRIT_W_CC", 0.80)));
        when(vectors.searchLinked(eq(QUESTION), any(), any(), eq(8))).thenReturn(List.of(
                hit("lesson:RES_LESSON_ARTICLE_01#1", "LESSON", "RES_LESSON_ARTICLE_01", 0.78),
                hit("band:BD_W_GRA_6", "BAND_DESCRIPTOR", "BD_W_GRA_6", 0.70)));

        ChatContext ctx = retriever.retrieve("student_profile", ChatConversation.builder()
                .contextType(ChatConversation.SUBMISSION).contextId(ATTEMPT).build(), IntentRouter.MY_SUBMISSION,
                "Sao Grammar mình chỉ 5?");

        ArgumentCaptor<Collection<String>> nodes = ArgumentCaptor.forClass(Collection.class);
        ArgumentCaptor<Collection<String>> chunkIds = ArgumentCaptor.forClass(Collection.class);
        verify(vectors).searchLinked(eq(QUESTION), nodes.capture(), chunkIds.capture(), eq(8));
        assertThat(nodes.getValue()).containsExactly("ERR_ARTICLE", "SUB_ARTICLE");
        assertThat(chunkIds.getValue()).containsExactly("band:BD_W_GRA_6", "rubric:CRIT_W_GRA:6");
        // Graph chunks get the bonus: 0.78 + 0.05 ranks above the vector hit at 0.80
        assertThat(ctx.chunks()).extracting(ContextChunk::id)
                .containsExactly("lesson:RES_LESSON_ARTICLE_01#1", "rubric:CRIT_W_CC:6", "band:BD_W_GRA_6");
        assertThat(ctx.chunks().get(0).fromGraph()).isTrue();
        assertThat(ctx.skill()).isEqualTo("SKILL_W");
        assertThat(ctx.learnerData()).containsEntry("aimBand", 6.0).containsKey("bottlenecks");
        assertThat(ctx.resources().get("RES_B4_NOUNS_01").errorType()).isEqualTo("ERR_ARTICLE");
    }

    @Test
    void aGraphThatIsDown_leavesNoChunks_andNoEmbeddingCall() {
        when(personalization.getDiagnosis(anyString(), any())).thenThrow(new KgUnavailableException("down"));
        UserSubmissionRepository submissions = mock(UserSubmissionRepository.class);
        when(submissions.findByIdWithExerciseAndUser(ATTEMPT)).thenReturn(Optional.empty());
        retriever = new ContextRetriever(new ChatConfig(), embeddings, vectors, kg, personalization, recommendations,
                submissions);

        ChatContext ctx = retriever.retrieve("student_profile", ChatConversation.builder()
                .contextType(ChatConversation.SUBMISSION).contextId(ATTEMPT).build(), IntentRouter.MY_SUBMISSION, "?");

        assertThat(ctx.kgAvailable()).isFalse();
        assertThat(ctx.chunks()).isEmpty();
        verify(embeddings, never()).embedQuery(anyString());
    }
}
