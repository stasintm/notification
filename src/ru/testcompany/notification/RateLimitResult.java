package ru.testcompany.notification;

public record RateLimitResult(
        boolean allowed,
        int remainingRequests,
        long retryAfterMs  // через сколько мс можно повторить, если отклонён
) {}
