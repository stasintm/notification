package ru.testcompany.notification;

public interface ChannelSenderResolver {
    ChannelSender resolve(Channel channel);
}
