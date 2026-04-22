package ru.testcompany.notification;

import java.util.List;

public interface ChannelRateLimiterResolver {
    List<RateLimiter> resolve(Channel channel);
}
