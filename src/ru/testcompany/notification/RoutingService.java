package ru.testcompany.notification;

import java.util.List;
import java.util.Map;

import static ru.testcompany.notification.Channel.*;
import static ru.testcompany.notification.NotificationType.*;

public class RoutingService {
    private static final Map<NotificationType, List<Channel>> ROUTE = Map.of(
            OTP, List.of(SMS, PUSH),
            ORDER_STATUS, List.of(SMS, PUSH),
            PROMO, List.of(EMAIL, PUSH),
            ALERT, List.of(SMS, SMS, EMAIL)
    );

    public List<Channel> getChannels(NotificationType type) {
        return ROUTE.get(type);
    }
}
