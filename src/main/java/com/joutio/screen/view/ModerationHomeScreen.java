package com.joutio.screen.view;

/** Ce qui attend le staff : les joueurs qui ont un signalement ouvert, les contenus signalés sans décision, et les bugs à traiter. */
public record ModerationHomeScreen(long players, long notices, long bugs) {}
