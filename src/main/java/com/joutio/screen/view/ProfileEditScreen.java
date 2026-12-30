package com.joutio.screen.view;

import org.jspecify.annotations.Nullable;

/** Les champs d'où part le formulaire ; l'avatar s'édite sur son écran. */
public record ProfileEditScreen(String pseudonym, @Nullable String bio, @Nullable String country, @Nullable String bannerUrl,
                                @Nullable PlayerAvatar avatar) {}
