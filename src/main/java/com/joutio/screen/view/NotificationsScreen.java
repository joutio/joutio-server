package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;

/** La boîte : le nombre de non-lues, et la page demandée, la plus récente d'abord. */
public record NotificationsScreen(int unread, SearchResponse<NotificationItem> notifications) {}
