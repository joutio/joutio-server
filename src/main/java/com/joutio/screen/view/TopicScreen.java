package com.joutio.screen.view;

import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TopicAction;
import com.joutio.topic.valueobject.TopicCategory;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** La fiche d'un sujet publié, vue par le joueur, et ce qu'il peut faire du sujet dans l'atelier. */
public record TopicScreen(TopicIdentifier topicId, String name, @Nullable String description, TopicCategory category, @Nullable String bannerUrl,
                          @Nullable String pictogramUrl, boolean official, boolean closed, int followers, int questions, boolean following,
                          @Nullable TeamRole role, Set<TopicAction> actions, MasteryItem mastery, int playedQuestions,
                          List<LeaderboardRowItem> leaderboard, @Nullable LeaderboardRowItem me, List<MatchItem> recentGames, List<TopicTitleItem> titles) {}
