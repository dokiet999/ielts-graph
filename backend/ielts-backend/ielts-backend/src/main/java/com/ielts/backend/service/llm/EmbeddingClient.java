package com.ielts.backend.service.llm;

import java.util.List;

/**
 * Turns text into vectors for the chatbot knowledge base (RAG). Documents and questions are embedded with different
 * task types, as the retrieval models expect.
 */
public interface EmbeddingClient {

    /** One document to embed: its title helps a retrieval model, the text is what is stored. */
    record Document(String title, String text) {}

    /** One vector per document, in the same order, each of {@link #dimensions()} values (unit length). */
    List<float[]> embedDocuments(List<Document> documents);

    /** The vector of a question, to search the documents with. */
    float[] embedQuery(String text);

    String getModelName();

    int dimensions();
}
