# Задача 10: Система уведомлений с приоритетами и дедупликацией

## Контекст

Вы разрабатываете централизованный сервис уведомлений для e-commerce платформы. Разные микросервисы отправляют уведомления пользователям через разные каналы (email, push, SMS). Нужно обеспечить приоритизацию, дедупликацию и соблюдение лимитов.

## Бизнес-требования

Реализовать сервис уведомлений, который:

1. Принимает запросы на отправку уведомлений
2. Маршрутизирует по каналам на основе предпочтений пользователя и типа уведомления
3. Дедуплицирует одинаковые уведомления (одно и то же событие не отправляется дважды)
4. Приоритизирует (OTP-код важнее промо-рассылки)
5. Соблюдает rate limits per-user per-channel

## Определения

### Уведомление

| Поле           | Описание                                         |
| -------------- | ------------------------------------------------ |
| `userId`       | Кому отправить                                   |
| `type`         | Тип: OTP, ORDER_STATUS, PROMO, ALERT             |
| `channel`      | Канал: EMAIL, PUSH, SMS (или AUTO — выбор системой) |
| `templateId`   | Шаблон сообщения                                 |
| `params`       | Параметры для подстановки в шаблон               |
| `deduplicationKey` | Ключ для дедупликации (опционально)          |
| `priority`     | CRITICAL, HIGH, NORMAL, LOW                      |

### Правила маршрутизации (channel = AUTO)

| Тип уведомления | Каналы (в порядке приоритета)    |
| --------------- | -------------------------------- |
| OTP             | SMS → PUSH                       |
| ORDER_STATUS    | PUSH → EMAIL                     |
| PROMO           | EMAIL → PUSH                     |
| ALERT           | SMS → PUSH → EMAIL               |

### Rate Limits

| Канал | Лимит per user                          |
| ----- | --------------------------------------- |
| SMS   | 5 сообщений в час, 20 в день            |
| PUSH  | 20 в час, без дневного лимита           |
| EMAIL | 10 в час, 50 в день                     |

## Задача

```java
interface NotificationService {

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

class NotificationServiceImpl implements NotificationService {

    private final Map<Channel, ChannelSender> senders;
    private final UserPreferenceStore preferenceStore;
    private final RateLimiter rateLimiter;
    private final DeduplicationStore deduplicationStore;

    @Override
    public SendResult send(NotificationRequest request) {
        // место для кода
    }
}
```

## Ограничения

- Дедупликация: если `deduplicationKey` совпадает с ранее отправленным за последние 24 часа — не отправлять
- При превышении rate limit: CRITICAL/HIGH — отправить через следующий канал (fallback), NORMAL/LOW — отложить
- Пользователь может отключить канал (opted out) — всегда проверять
- Отправка — асинхронная (через очередь), но `send()` возвращает `ACCEPTED` или `REJECTED` синхронно
- Шаблонизация: подставить params в templateId перед отправкой

## Примеры

### Пример 1: Отправка OTP

```java
notificationService.send(NotificationRequest.builder()
    .userId("user-1")
    .type(OTP)
    .channel(AUTO)
    .templateId("otp-code")
    .params(Map.of("code", "123456"))
    .priority(CRITICAL)
    .deduplicationKey("otp:user-1:123456")
    .build());

// Маршрутизация: OTP → SMS (первый приоритет)
// → SendResult{id="n-1", status=ACCEPTED, channel=SMS}
```

### Пример 2: Rate limit с fallback

```java
// Пользователь уже получил 5 SMS за час
notificationService.send(NotificationRequest.builder()
    .userId("user-1")
    .type(ALERT)
    .channel(AUTO)
    .priority(HIGH)
    .build());

// SMS лимит исчерпан → fallback на PUSH
// → SendResult{id="n-2", status=ACCEPTED, channel=PUSH}
```

### Пример 3: Дедупликация

```java
// Первый раз:
notificationService.send(request.withDeduplicationKey("order:123:shipped"));
// → ACCEPTED

// Повторный вызов (например, retry от другого сервиса):
notificationService.send(request.withDeduplicationKey("order:123:shipped"));
// → DEDUPLICATED (не отправляется повторно)
```

### Пример 4: Пользователь отключил канал

```java
// user-1 opted out of EMAIL
notificationService.send(NotificationRequest.builder()
    .userId("user-1")
    .type(PROMO)
    .channel(AUTO)   // PROMO → EMAIL → PUSH
    .priority(LOW)
    .build());

// EMAIL отключен → fallback на PUSH
// → SendResult{channel=PUSH, ...}
```

## Болванки

```java
record NotificationRequest(
    String userId,
    NotificationType type,
    Channel channel,
    String templateId,
    Map<String, String> params,
    String deduplicationKey,
    Priority priority
) {}

enum NotificationType { OTP, ORDER_STATUS, PROMO, ALERT }
enum Channel { EMAIL, PUSH, SMS, AUTO }
enum Priority { CRITICAL, HIGH, NORMAL, LOW }

record SendResult(
    String notificationId,
    SendStatus status,
    Channel actualChannel,   // через какой канал реально отправлено
    String reason             // причина, если REJECTED
) {}

enum SendStatus { ACCEPTED, REJECTED, DEDUPLICATED, RATE_LIMITED }

record BatchResult(
    int total,
    int accepted,
    int rejected,
    int deduplicated,
    int rateLimited
) {}

interface ChannelSender {
    /** Асинхронная отправка. Может упасть — будет retry. */
    CompletableFuture<DeliveryResult> send(String userId, String renderedMessage);
}

record NotificationLog(
    String notificationId,
    String userId,
    NotificationType type,
    Channel channel,
    SendStatus status,
    Instant sentAt,
    Instant deliveredAt   // null если ещё не доставлено
) {}
```

---

## Фоллоуапы

### Фоллоуап 1: Шаблонизатор
Шаблоны хранятся в БД, поддерживают локализацию (ru, en). Как кэшировать? Как версионировать? A/B тестирование шаблонов?

### Фоллоуап 2: Отложенная доставка
"Не беспокоить с 23:00 до 8:00" (часовой пояс пользователя). Как учесть? Где хранить очередь отложенных?

### Фоллоуап 3: Delivery tracking
Отслеживание: отправлено → доставлено → прочитано. Webhook от провайдеров (SendGrid, Firebase). Как агрегировать?

### Фоллоуап 4: Масштабирование
1M пользователей, промо-рассылка всем. Как не положить SMS-провайдер? Throttling? Sharding очереди?

---

## Критерии оценки

| Критерий                | Что смотрим                                                  |
| ----------------------- | ------------------------------------------------------------ |
| Архитектура             | Разделение ответственности, Strategy для каналов             |
| Маршрутизация           | Правильный fallback, учёт opt-out и rate limits              |
| Дедупликация            | Эффективное хранение ключей, TTL, O(1) проверка             |
| Приоритизация           | PriorityQueue, CRITICAL не ждёт в очереди за PROMO          |
| Расширяемость           | Легко добавить новый канал (Telegram, WhatsApp)              |
