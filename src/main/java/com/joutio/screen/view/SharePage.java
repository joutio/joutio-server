package com.joutio.screen.view;

/** L’aperçu d’un lien de partage ; {@code appPath} est le chemin de l’écran dans l’app, sans origine. */
public record SharePage(String title, String description, String image, String appPath) {}
