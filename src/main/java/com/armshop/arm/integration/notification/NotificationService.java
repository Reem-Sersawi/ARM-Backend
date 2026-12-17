package com.armshop.arm.integration.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final List<NotificationSender> senders;

    public NotificationService(List<NotificationSender> senders) {
        this.senders = senders;
    }

    public int dispatch(NotificationMessage message) {
        int delivered = 0;

        for (NotificationSender sender : senders) {
            if (!sender.isEnabled() || !sender.supports(message.audience())) {
                continue;
            }
            try {
                sender.send(message);
                delivered++;
                log.info("Notification '{}' sent via {}", message.subject(), sender.channelName());
            } catch (RuntimeException ex) {
                log.warn("Notification via {} failed: {}", sender.channelName(), ex.getMessage());
            }
        }

        return delivered;
    }
}
