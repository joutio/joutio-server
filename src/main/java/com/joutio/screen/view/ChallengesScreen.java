package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;
import java.util.List;

/** Les défis et les salons du joueur. Le décompte des reçus compte aussi ceux qu'une disparition empêche de montrer. */
public record ChallengesScreen(Counts counts, SearchResponse<ChallengeItem> received, List<ChallengeItem> sent,
                               List<AcceptedChallengeItem> accepted, List<RoomItem> challengeRooms, List<RoomItem> sharedRooms) {

    public record Counts(long received, int sent, int rooms) {}
}
