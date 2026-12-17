package com.armshop.arm.integration.notification;

public interface NotificationSender {

    String channelName();

    boolean isEnabled();

    boolean supports(NotificationAudience audience);

    void send(NotificationMessage message);
}
