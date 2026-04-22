package ru.testcompany.notification;

import java.nio.channels.Channel;
import java.util.Map;

public record NotificationRequest(
        String userId,
        NotificationType type,
        Channel channel,
        String templateId,
        Map<String, String> params,
        String deduplicationKey,
        Priority priority
) {}
