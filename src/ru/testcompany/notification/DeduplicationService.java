package ru.testcompany.notification;

public class DeduplicationService {
    private static final int TTL_MS = 24 * 60 * 60 * 1000;
    private final DeduplicationStore deduplicationStore;

    public boolean isDuplicate(String userId, NotificationType type, String msg) {
        var hash = calcHash(userId + "|" + type.name() + "|" + msg);
        if (deduplicationStore.contains(hash)) {
            return true;
        } else {
            deduplicationStore.put(hash, TTL_MS);
        }
    }

    public String calcHash(String str) {
        return hashSha256(str);
    }
}
