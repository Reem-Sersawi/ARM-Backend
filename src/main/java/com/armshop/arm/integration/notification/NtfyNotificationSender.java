package com.armshop.arm.integration.notification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Component
public class NtfyNotificationSender implements NotificationSender {

    private final RestClient restClient;
    private final String topic;

    public NtfyNotificationSender(
            @Value("${app.notifications.ntfy.base-url:https://ntfy.sh}") String baseUrl,
            @Value("${app.notifications.ntfy.topic:}") String topic) {

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
        this.topic = topic == null ? "" : topic.trim();
    }

    @Override
    public String channelName() {
        return "ntfy";
    }

    @Override
    public boolean isEnabled() {
        return !topic.isEmpty();
    }

    @Override
    public boolean supports(NotificationAudience audience) {
        return audience == NotificationAudience.STAFF;
    }

    @Override
    public void send(NotificationMessage message) {
        restClient.post()
                .uri("/{topic}", topic)
                .header("Title", toAscii(message.subject()))
                .header("Tags", "watch")
                .contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
                .body(message.body())
                .retrieve()
                .toBodilessEntity();
    }

    private static String toAscii(String value) {
        if (value == null) {
            return "ARM Watches";
        }
        String ascii = value.replaceAll("[^\\x20-\\x7E]", "").trim();
        return ascii.isEmpty() ? "ARM Watches" : ascii;
    }
}
