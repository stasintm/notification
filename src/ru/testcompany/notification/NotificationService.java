package ru.testcompany.notification;

import java.util.List;

public interface NotificationService {
    /**
     * Отправить уведомление.
     *
     * @return результат отправки
     */
    SendResult send(NotificationRequest request);

    /**
     * Отправить batch уведомлений (например, промо-рассылка).
     * Уведомления обрабатываются с учётом приоритетов.
     */
    BatchResult sendBatch(List<NotificationRequest> requests);

    /**
     * Получить статус отправки.
     */
    NotificationStatus getStatus(String notificationId);

    /**
     * Получить историю уведомлений пользователя.
     */
    List<NotificationLog> getHistory(String userId, HistoryFilter filter);
}
