package ru.testcompany.notification;

public record SendResult(
        String notificationId,
        SendStatus status,
        Channel actualChannel,   // через какой канал реально отправлено
        String reason             // причина, если REJECTED
) {}
