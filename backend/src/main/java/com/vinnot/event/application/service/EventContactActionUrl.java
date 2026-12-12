package com.vinnot.event.application.service;

import com.vinnot.event.domain.model.Event;
import com.vinnot.event.domain.model.EventRegistration;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * The "contact the organizer" link of a registration: WhatsApp when the event has a phone, otherwise
 * email, written in the registrant's notice language. Both the registration and its later reads use it.
 */
public final class EventContactActionUrl {

    private EventContactActionUrl() {
    }

    public static String of(Event event, EventRegistration registration) {
        boolean english = "en".equals(registration.getNotificationLanguage());
        if (Objects.nonNull(event.getContactPhone()) && !event.getContactPhone().isBlank()) {
            String digits = event.getContactPhone().replaceAll("[^0-9]", "");
            String message = (english ? "I registered for \"" : "Me inscribí a \"") + event.getTitle()
                    + (english ? "\". My reference is " : "\". Mi referencia es ") + registration.getId() + ".";
            return "https://wa.me/" + digits + "?text="
                    + URLEncoder.encode(message, StandardCharsets.UTF_8);
        }
        if (Objects.nonNull(event.getContactEmail()) && !event.getContactEmail().isBlank()) {
            String subject = URLEncoder.encode(
                    (english ? "Registration for " : "Inscripción a ") + event.getTitle(),
                    StandardCharsets.UTF_8);
            return "mailto:" + event.getContactEmail() + "?subject=" + subject;
        }
        return null;
    }
}
