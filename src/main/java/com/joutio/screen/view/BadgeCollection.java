package com.joutio.screen.view;

import java.util.List;

/** La collection de badges d'un joueur : tout le catalogue, famille par famille ; les comptes sont ceux des paliers et exploits. */
public record BadgeCollection(int earnedCount, int totalCount, List<BadgeCollectionItem> badges) {}
