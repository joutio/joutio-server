package com.joutio.screen.view;

/** Ce qui attend le staff : les joueurs qui ont un signalement ouvert, et les contenus signalés sans décision. */
public record ModerationHomeScreen(long players, long notices) {}
