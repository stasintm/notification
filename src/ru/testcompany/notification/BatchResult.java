package ru.testcompany.notification;

public record BatchResult(
        int total,
        int accepted,
        int rejected,
        int deduplicated,
        int rateLimited
) {
}
