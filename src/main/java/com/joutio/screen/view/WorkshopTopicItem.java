package com.joutio.screen.view;

import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TopicStatus;
import org.jspecify.annotations.Nullable;

/** Un sujet de l'atelier dans une liste : ses questions comptées au plafond, ce qui attend le joueur, et qui l'a créé. */
public record WorkshopTopicItem(TopicItem topic, TopicStatus status, @Nullable TeamRole role, long questions, int todo,
                                @Nullable String creatorPseudonym) {}
