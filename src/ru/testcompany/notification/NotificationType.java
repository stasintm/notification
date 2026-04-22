package ru.testcompany.notification;

public enum NotificationType {
    OTP(Priority.HIGH), ORDER_STATUS(Priority.NORMAL), PROMO(Priority.LOW), ALERT(Priority.HIGH);

    NotificationType(Priority priority) {
        this.priority = priority;
    }

    private final Priority priority;
}
