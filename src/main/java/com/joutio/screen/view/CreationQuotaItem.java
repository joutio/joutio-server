package com.joutio.screen.view;

/** Les plafonds de création du joueur et où il en est. */
public record CreationQuotaItem(boolean premium, long publishedTopics, int maxPublishedTopics, int premiumMaxPublishedTopics,
                                int maxDraftTopics, int premiumMaxDraftTopics, boolean canDraft,
                                int maxQuestionsPerTopic, int minimumPlayableQuestions, boolean frozen) {}
