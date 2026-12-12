package com.vinnot.event.application.service;

import com.vinnot.shared.domain.exception.DomainException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventLinkPolicyTest {

    @Test
    void imageHostsAreTheStorageHostPlusTheConfiguredListIgnoringCaseAndBlanks() {
        var policy = new EventLinkPolicy("https://Images.Example.com/base", " cdn.example.com , ,OTHER.example ");

        assertThat(policy.requireAllowedImage("https://images.example.com/a.webp", null))
                .isEqualTo("https://images.example.com/a.webp");
        assertThat(policy.requireAllowedImage("https://cdn.example.com/b.jpg", null))
                .isEqualTo("https://cdn.example.com/b.jpg");
        assertThat(policy.requireAllowedImage("https://other.example/c.png", null))
                .isEqualTo("https://other.example/c.png");
        assertThatThrownBy(() -> policy.requireAllowedImage("https://evil.example/d.png", null))
                .isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo(EventLinkPolicy.IMAGE_HOST_NOT_ALLOWED);
    }

    @Test
    void withoutStorageHostOrListOnlyManagedCoversAreAllowedImages() {
        var policy = new EventLinkPolicy("", null);

        assertThat(policy.requireAllowedImage("/api/uploads/covers/x.webp", null))
                .isEqualTo("/api/uploads/covers/x.webp");
        assertThatThrownBy(() -> policy.requireAllowedImage("https://images.vinnot.com/a.webp", null))
                .isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo(EventLinkPolicy.IMAGE_HOST_NOT_ALLOWED);
    }

    @Test
    void blankUnchangedAndHttpsLinksPassWhileOthersFail() {
        var policy = new EventLinkPolicy("not a url", "");

        assertThat(policy.requireHttps("websiteUrl", null, null)).isNull();
        assertThat(policy.requireHttps("websiteUrl", " ", null)).isEqualTo(" ");
        assertThat(policy.requireHttps("websiteUrl", "http://old.example", "http://old.example"))
                .isEqualTo("http://old.example");
        assertThat(policy.requireHttps("websiteUrl", "https://winery.example/x", null))
                .isEqualTo("https://winery.example/x");
        for (String url : new String[] {"http://winery.example", "https://", "https://bad host", "ftp://x.example"}) {
            assertThatThrownBy(() -> policy.requireHttps("websiteUrl", url, null))
                    .isInstanceOf(DomainException.class)
                    .extracting("code").isEqualTo(EventLinkPolicy.URL_NOT_HTTPS);
        }
    }
}
