package com.joutio.screen.view;

import com.joutio.topic.valueobject.TopicAction;
import java.util.List;
import java.util.Set;

/** L'équipe d'un sujet. */
public record TeamScreen(Set<TopicAction> actions, List<TeamMemberItem> members) {}
