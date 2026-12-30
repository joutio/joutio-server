package com.joutio.screen.view;

import com.joutio.identity.valueobject.SocialProvider;
import com.joutio.notification.valueobject.NotificationCategory;
import com.joutio.shared.valueobject.Language;
import java.time.LocalDate;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** Les Réglages du joueur connecté. Les catégories de notification absentes de la liste sont actives. */
public record SettingsScreen(String email, Set<SocialProvider> linkedSocialAccounts, @Nullable LocalDate birthDate,
                             @Nullable PremiumItem premium, Language language, boolean autoTrainOnTimeout,
                             Set<NotificationCategory> disabledNotificationCategories, String serverVersion) {}
