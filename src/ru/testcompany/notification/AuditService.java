package ru.testcompany.notification;

public interface AuditService {
    NotificationLog createLog(NotificationRequest request);
    NotificationLog saveSuccessResult(String notificationId, Channel channel);
    NotificationLog saveFailedResult(String notificationId, SendStatus status);
}
