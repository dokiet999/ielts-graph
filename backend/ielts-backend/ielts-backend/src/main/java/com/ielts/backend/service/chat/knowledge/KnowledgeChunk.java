package com.ielts.backend.service.chat.knowledge;

import java.util.List;

/**
 * One piece of the chatbot knowledge base, before it is embedded.
 *
 * @param id         stable id, e.g. {@code lesson:RES_LESSON_ARTICLE_01#1}, {@code band:BD_W_GRA_6},
 *                   {@code rubric:CRIT_W_GRA:6}
 * @param sourceType LESSON, TOPIC_LESSON, MODEL_ANSWER, BAND_DESCRIPTOR or RUBRIC
 * @param sourceId   the KG Resource, BandDescriptor or Criterion it comes from
 * @param title      heading kept with the text (it helps the embedding and the answer)
 * @param links      KG node ids the chunk describes ({@code [:DESCRIBES]}), used to expand a search on the graph
 */
public record KnowledgeChunk(String id, String sourceType, String sourceId, String title, String text,
                             List<String> links) {

    public static final String LESSON = "LESSON";
    public static final String TOPIC_LESSON = "TOPIC_LESSON";
    public static final String MODEL_ANSWER = "MODEL_ANSWER";
    public static final String BAND_DESCRIPTOR = "BAND_DESCRIPTOR";
    public static final String RUBRIC = "RUBRIC";
}
