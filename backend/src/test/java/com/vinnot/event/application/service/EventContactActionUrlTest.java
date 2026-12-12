package com.vinnot.event.application.service;

import com.vinnot.event.domain.model.Event;
import com.vinnot.event.domain.model.EventRegistration;
import com.vinnot.event.domain.valueobject.EventDateRange;
import com.vinnot.event.domain.valueobject.EventType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class EventContactActionUrlTest {

    @Test
    void phoneWinsOverEmailAndTheMessageUsesTheRegistrantLanguage() {
        Event event = event();
        event.updateContactInfo("events@vinnot.com", "+54 9 261 123-4567", null);
        String english = EventContactActionUrl.of(event, registration(event, "en"));
        String spanish = EventContactActionUrl.of(event, registration(event, "es"));
        assertThat(english).startsWith("https://wa.me/5492611234567?text=I+registered+for+%22Tasting%22");
        assertThat(spanish).startsWith("https://wa.me/5492611234567?text=Me+inscrib%C3%AD+a+%22Tasting%22");
    }

    @Test
    void emailIsTheFallbackAndNoContactMeansNoAction() {
        Event event = event();
        event.updateContactInfo("events@vinnot.com", " ", null);
        assertThat(EventContactActionUrl.of(event, registration(event, "en")))
                .isEqualTo("mailto:events@vinnot.com?subject=Registration+for+Tasting");
        assertThat(EventContactActionUrl.of(event, registration(event, "es")))
                .isEqualTo("mailto:events@vinnot.com?subject=Inscripci%C3%B3n+a+Tasting");
        event.updateContactInfo(null, null, null);
        assertThat(EventContactActionUrl.of(event, registration(event, "es"))).isNull();
    }

    private static Event event() {
        Instant start = Instant.now().plusSeconds(86_400);
        return Event.create("Tasting", EventType.TASTING, EventDateRange.of(start, start.plusSeconds(3_600)), UUID.randomUUID());
    }

    private static EventRegistration registration(Event event, String language) {
        return EventRegistration.request(event.getId(), UUID.randomUUID(), 1, "Guest", "guest@vinnot.com",
                null, null, List.of(), "ARS", BigDecimal.ZERO, language);
    }
}
