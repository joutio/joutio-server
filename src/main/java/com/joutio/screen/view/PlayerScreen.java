package com.joutio.screen.view;

import com.joutio.game.valueobject.HeadToHead;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Un autre joueur vu par le lecteur.
 *
 * @param lastSeenAt absent s'il n'a jamais été vu partir
 * @param blocked    le lecteur l'a bloqué ; être bloqué par lui ne se voit pas
 * @param headToHead le bilan du lecteur contre lui
 */
public record PlayerScreen(PlayerCard player, @Nullable String bannerUrl, @Nullable EquippedTitleItem equippedTitle, @Nullable Integer rating,
                           @Nullable String country, @Nullable String bio, PlayerRowItem.Presence presence, @Nullable Instant lastSeenAt, boolean following,
                           boolean blocked, HeadToHead headToHead, List<MatchItem> recentGames) {}
