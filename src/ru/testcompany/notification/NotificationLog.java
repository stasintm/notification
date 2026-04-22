package ru.testcompany.notification;

import java.time.Instant;

public record NotificationLog(
        String notificationId,
        String userId,
        NotificationType type,
        Channel channel,
        SendStatus status,
        Instant sentAt,
        Instant deliveredAt   // null если ещё не доставлено
) {
}
