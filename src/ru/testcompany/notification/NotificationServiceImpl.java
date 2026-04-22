package ru.testcompany.notification;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicReference;

public class NotificationServiceImpl implements NotificationService {

    private final RoutingService routingService;
    private final DeduplicationService deduplicationService;
    private final TemplatePlaceholderEvaluator templatePlaceholderEvaluator;
    private final ChannelRateLimiterResolver channelRateLimiterResolver;
    private final ChannelSenderResolver channelSenderResolver;
    private final AuditService auditService;
    private final UserPreferenceStore preferenceStore;

    @Override
    public SendResult send(NotificationRequest request) {
        var userId = request.userId();
        var notificationLog = auditService.createLog(request);
        var msg = templatePlaceholderEvaluator.evaluateMsg(request.templateId(), request.params());
        if (msg == null) {
            auditService.saveFailedResult(notificationLog.notificationId(), SendStatus.REJECTED);
            return new SendResult(
                    notificationLog.notificationId(),
                    notificationLog.status(),
                    notificationLog.channel(),
                    "Couldn't parse message");
        }

        if (deduplicationService.isDuplicate(request.userId(), request.type(), msg)) {
            auditService.saveFailedResult(notificationLog.notificationId(), SendStatus.DEDUPLICATED);
            return new SendResult(null, SendStatus.DEDUPLICATED, null, null);
        }

        var channels = routingService.getChannels(request.type()).stream()
                .filter(ch -> preferenceStore.isEnabled(userId, ch))
                .toList();

        if (channels.isEmpty()) {
            auditService.saveFailedResult(notificationLog.notificationId(), SendStatus.REJECTED);
            return new SendResult(
                    notificationLog.notificationId(),
                    notificationLog.status(),
                    notificationLog.channel(),
                    String.format("User blocked all channels for notification type %s", request.type().name()));
        }

        DeliveryResult result;
        try {
            result = getFutureChain(channels, userId, msg, notificationLog).get();
        } catch (InterruptedException | ExecutionException ex) {
            auditService.saveFailedResult(notificationLog.notificationId(), SendStatus.REJECTED);
            result = new DeliveryResult(
                    false,
                    ex.getMessage()
            );
        }
        return new SendResult(
                notificationLog.notificationId(),
                notificationLog.status(),
                notificationLog.channel(),
                result.error());

    }

    private CompletableFuture<DeliveryResult> getFutureChain(
            List<Channel> channels,
            String userId,
            String msg,
            NotificationLog notificationLog) {
        AtomicReference<Channel> actualChannel = new AtomicReference<>(channels.getFirst());
        CompletableFuture<DeliveryResult> future = processChannel(channels.getFirst(), actualChannel, userId, msg);
        for (int idx = 1; idx < channels.size(); idx++) {
            var channel = channels.get(idx);
            future = future.exceptionallyCompose(ex -> processChannel(channel, actualChannel, userId, msg, ex));
        }

        future = future.thenApply(res -> {
            auditService.saveSuccessResult(notificationLog.notificationId(), actualChannel.get());
            return res;
        }).exceptionally(ex -> {
            log.error(ex);
            auditService.saveFailedResult(notificationLog.notificationId(),
                    ex instanceof RateLimiterException ? SendStatus.RATE_LIMITED : SendStatus.REJECTED);
            return new DeliveryResult(false, ex.getMessage());
        });

        return future;
    }

    private CompletableFuture<DeliveryResult> processChannel(
            Channel channel,
            AtomicReference<Channel> actualChannel,
            String userId,
            String msg) {
        actualChannel.set(channel);
        if (!channelRateLimiterResolver.resolve(channel).stream()
                .map(rateLimiter -> rateLimiter.tryAcquire(userId))
                .allMatch(RateLimitResult::allowed)) {
            return CompletableFuture.failedFuture(new RateLimiterException());
        } else {
            return channelSenderResolver.resolve(channel).send(userId, msg);
        }
    }

    private CompletableFuture<DeliveryResult> processChannel(
            Channel channel,
            AtomicReference<Channel> actualChannel,
            String userId,
            String msg,
            Throwable ex) {
        log.error(ex);
        return processChannel(channel, actualChannel, userId, msg);
    }


}
