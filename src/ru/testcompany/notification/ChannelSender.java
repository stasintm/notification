package ru.testcompany.notification;

import java.util.concurrent.CompletableFuture;

public interface ChannelSender {
    /** Асинхронная отправка. Может упасть — будет retry. */
    CompletableFuture<DeliveryResult> send(String userId, String renderedMessage);
}
