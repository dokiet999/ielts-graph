package com.ielts.backend.controller;

import com.ielts.backend.common.BaseResponse;
import com.ielts.backend.dto.response.KnowledgeIngestResponse;
import com.ielts.backend.dto.response.KnowledgeSearchHitResponse;
import com.ielts.backend.service.chat.knowledge.KnowledgeIngestor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Chatbot knowledge base (RAG): build the index and check it. ADMIN only (SecurityConfig: /api/admin/**). */
@RestController
@RequestMapping("/api/admin/chat")
@RequiredArgsConstructor
@Tag(name = "Admin chatbot", description = "Knowledge base of the chatbot: chunks and vector index in Neo4j")
public class AdminChatController {

    private final KnowledgeIngestor knowledgeIngestor;

    @PostMapping("/reindex")
    @Operation(summary = "Read the knowledge sources, embed the new or changed chunks and link them to the KG")
    public BaseResponse<KnowledgeIngestResponse> reindex() {
        return BaseResponse.ofSuccess(knowledgeIngestor.reindex());
    }

    @GetMapping("/search")
    @Operation(summary = "Vector search of the knowledge base, to check the index")
    public BaseResponse<List<KnowledgeSearchHitResponse>> search(
            @RequestParam("q") String q,
            @RequestParam(value = "k", required = false) Integer k) {
        return BaseResponse.ofSuccess(knowledgeIngestor.search(q, k));
    }
}
