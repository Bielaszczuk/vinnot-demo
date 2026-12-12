package com.vinnot.wine.infrastructure.visual;

import com.vinnot.shared.application.port.FileStoragePort;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CatalogImageSourceAdapterTest {

    private static final byte[] WEBP = {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P', 1};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};

    private static final String CATALOG_KEY = "wines/ar/0b7cdc39-1a2b-4c3d-8e9f-0123456789ab/"
            + "a".repeat(64) + ".webp";

    private final FileStoragePort storage = mock(FileStoragePort.class);
    private final R2CatalogLabelStore catalogStore = mock(R2CatalogLabelStore.class);
    private final HttpClient http = mock(HttpClient.class);
    private final CatalogImageSourceAdapter adapter =
            new CatalogImageSourceAdapter(storage, catalogStore, Duration.ofSeconds(1), http);

    @Test
    void readsMembersUploadedLabelsFromStorageAndDetectsTheTypeFromTheBytes() {
        when(storage.loadWineLabel("wine_label_1.jpg"))
                .thenReturn(new FileStoragePort.StoredFile(new ByteArrayInputStream(JPEG), "text/plain", JPEG.length));
        assertThat(adapter.load("/api/uploads/wine-labels/wine_label_1.jpg"))
                .hasValueSatisfying(image -> assertThat(image.contentType()).isEqualTo("image/jpeg"));
        when(storage.loadWineLabel("broken.jpg")).thenThrow(new IllegalStateException("missing"));
        assertThat(adapter.load("/api/uploads/wine-labels/broken.jpg")).isEmpty();
    }

    @Test
    void neverFetchesAddressesVinnotDoesNotHost() {
        for (String url : new String[] {null, "https://images.vivino.com/x.webp", "http://images.vinnot.com/x.webp",
                "https://images.vinnot.com/../x", "https://images.vinnot.com@evil.example/x",
                "https://images.vinnot.com.evil.example/x", "/api/uploads/avatars/a.jpg"}) {
            assertThat(adapter.load(url)).as(String.valueOf(url)).isEmpty();
        }
        verify(storage, never()).loadWineLabel(anyString());
    }

    @Test
    void acceptsOnlyBoundedImagesOfKnownTypes() {
        assertThat(CatalogImageSourceAdapter.image(WEBP)).hasValueSatisfying(i -> assertThat(i.contentType()).isEqualTo("image/webp"));
        assertThat(CatalogImageSourceAdapter.image(PNG)).hasValueSatisfying(i -> assertThat(i.contentType()).isEqualTo("image/png"));
        assertThat(CatalogImageSourceAdapter.image(new byte[0])).isEmpty();
        assertThat(CatalogImageSourceAdapter.image("GIF89a".getBytes())).isEmpty();
        assertThat(CatalogImageSourceAdapter.image(new byte[4 * 1024 * 1024 + 1])).isEmpty();
    }

    @Test
    void readsEveryCatalogCountryFromTheCatalogStore() throws Exception {
        when(catalogStore.enabled()).thenReturn(true);
        for (String country : new String[] {"ar", "cl", "us"}) {
            String key = CATALOG_KEY.replace("wines/ar/", "wines/" + country + "/");
            when(catalogStore.read(key, 4 * 1024 * 1024)).thenReturn(Optional.of(WEBP));
            assertThat(adapter.load("https://images.vinnot.com/" + key)).as(country).isPresent();
        }
        verify(http, never()).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        for (String country : new String[] {"AR", "usa", "u"}) {
            adapter.load("https://images.vinnot.com/" + CATALOG_KEY.replace("wines/ar/", "wines/" + country + "/"));
        }
        verify(catalogStore, never()).read(argThat(key -> !key.matches("wines/(ar|cl|us)/.*")), anyInt());
    }

    @Test
    void readsCanonicalCatalogImagesFromTheCatalogStoreInsteadOfTheCdn() throws Exception {
        when(catalogStore.enabled()).thenReturn(true);
        when(catalogStore.read(CATALOG_KEY, 4 * 1024 * 1024)).thenReturn(Optional.of(WEBP));
        assertThat(adapter.load("https://images.vinnot.com/" + CATALOG_KEY))
                .hasValueSatisfying(image -> assertThat(image.contentType()).isEqualTo("image/webp"));
        when(catalogStore.read(CATALOG_KEY, 4 * 1024 * 1024)).thenReturn(Optional.of("GIF89a".getBytes()));
        assertThat(adapter.load("https://images.vinnot.com/" + CATALOG_KEY)).isEmpty();
        when(catalogStore.read(CATALOG_KEY, 4 * 1024 * 1024)).thenReturn(Optional.empty());
        assertThat(adapter.load("https://images.vinnot.com/" + CATALOG_KEY)).isEmpty();
    }

    @Test
    void neverAsksTheCatalogStoreForKeysOutsideTheCatalogOrWhileItIsNotConfigured() throws Exception {
        when(catalogStore.enabled()).thenReturn(true);
        for (String url : new String[] {"https://images.vinnot.com/wines/ar/label.webp",
                "https://images.vinnot.com/" + CATALOG_KEY + "?v=1", "https://images.vinnot.com/docs/diagrams/v1/es/a.svg",
                "https://images.vinnot.com/uploads/production/wine-labels/wine_label_1.r2.webp",
                "https://images.vinnot.com/../" + CATALOG_KEY}) {
            adapter.load(url);
        }
        when(catalogStore.enabled()).thenReturn(false);
        adapter.load("https://images.vinnot.com/" + CATALOG_KEY);
        verify(catalogStore, never()).read(anyString(), anyInt());
    }

    @Test
    @SuppressWarnings("unchecked")
    void keepsFetchingCatalogImagesFromTheCdnWhileTheCatalogStoreIsNotConfigured() throws Exception {
        HttpResponse<byte[]> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn(JPEG);
        when(http.send(argThat(request -> request.uri().equals(URI.create("https://images.vinnot.com/" + CATALOG_KEY))),
                any(HttpResponse.BodyHandler.class))).thenReturn(response);
        assertThat(adapter.load("https://images.vinnot.com/" + CATALOG_KEY))
                .hasValueSatisfying(image -> assertThat(image.contentType()).isEqualTo("image/jpeg"));
        when(response.statusCode()).thenReturn(429);
        assertThat(adapter.load("https://images.vinnot.com/" + CATALOG_KEY)).isEmpty();
        doThrow(new IOException("down")).when(http).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        assertThat(adapter.load("https://images.vinnot.com/" + CATALOG_KEY)).isEmpty();
    }
}
