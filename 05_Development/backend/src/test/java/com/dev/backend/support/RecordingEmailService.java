package com.dev.backend.support;

import com.dev.backend.service.EmailService;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** EmailService giả (bean @Primary trong NoDbTestApplication): ghi lại email đã gửi; devMode chỉnh được theo test. */
public class RecordingEmailService implements EmailService {

    public record Mail(String to, String subject, String body) {
    }

    private final List<Mail> sent = new CopyOnWriteArrayList<>();
    private volatile boolean devMode = true;

    @Override
    public void send(String to, String subject, String body) {
        sent.add(new Mail(to, subject, body));
    }

    @Override
    public boolean isDevMode() {
        return devMode;
    }

    public void setDevMode(boolean devMode) {
        this.devMode = devMode;
    }

    public List<Mail> sent() {
        return List.copyOf(sent);
    }

    public List<Mail> sentTo(String email) {
        return sent.stream().filter(m -> m.to() != null && m.to().equalsIgnoreCase(email)).toList();
    }

    public void reset() {
        sent.clear();
        devMode = true;
    }
}
