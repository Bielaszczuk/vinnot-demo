package com.vinnot.wine.infrastructure.visual;

import com.vinnot.shared.application.exception.ExternalServiceUnavailableException;
import com.vinnot.shared.infrastructure.storage.R2OperationBudget;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.ByteArrayInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class R2CatalogLabelStoreTest {

    private static final String KEY = "wines/ar/0b7cdc39-1a2b-4c3d-8e9f-0123456789ab/" + "a".repeat(64) + ".webp";

    private final R2OperationBudget budget = mock(R2OperationBudget.class);
    private final S3Client client = mock(S3Client.class);
    private final R2CatalogLabelStore store = new R2CatalogLabelStore(budget, "vinnot-catalog-images", client);

    @Test
    void reservesACatalogReadAndThenReadsTheObjectFromTheCatalogBucket() throws Exception {
        when(client.getObject(any(GetObjectRequest.class))).thenReturn(object(new byte[] {1, 2, 3}, 3L));
        assertThat(store.read(KEY, 10)).hasValueSatisfying(bytes -> assertThat(bytes).containsExactly(1, 2, 3));
        var order = inOrder(budget, client);
        order.verify(budget).reserveCatalogRead();
        order.verify(client).getObject(GetObjectRequest.builder().bucket("vinnot-catalog-images").key(KEY).build());
    }

    @Test
    void skipsMissingAndOversizedObjects() throws Exception {
        when(client.getObject(any(GetObjectRequest.class))).thenThrow(NoSuchKeyException.builder().build());
        assertThat(store.read(KEY, 10)).isEmpty();
        when(client.getObject(any(GetObjectRequest.class))).thenReturn(object(new byte[] {1}, 11L));
        assertThat(store.read(KEY, 10)).isEmpty();
    }

    @Test
    void aRejectedKeyReadsNothingInsteadOfFailingTheBackfill() throws Exception {
        when(client.getObject(any(GetObjectRequest.class))).thenThrow(S3Exception.builder().statusCode(403).build());
        assertThat(store.read(KEY, 10)).isEmpty();
        assertThat(store.read(KEY, 10)).isEmpty();
    }

    @Test
    void readsNothingOnceTheMonthlyCatalogAllowanceIsSpent() throws Exception {
        doThrow(new ExternalServiceUnavailableException("IMAGE_STORAGE_LIMIT", "limit", null)).when(budget).reserveCatalogRead();
        assertThat(store.read(KEY, 10)).isEmpty();
        verify(client, never()).getObject(any(GetObjectRequest.class));
    }

    @Test
    void staysDisabledWithoutACompleteReadOnlyKey() throws Exception {
        var unconfigured = new R2CatalogLabelStore(budget, "", "vinnot-catalog-images", "", "");
        var partial = new R2CatalogLabelStore(budget, "a".repeat(32), "vinnot-catalog-images", "key-id", "");
        assertThat(unconfigured.enabled()).isFalse();
        assertThat(partial.enabled()).isFalse();
        assertThat(unconfigured.read(KEY, 10)).isEmpty();
        verifyNoInteractions(budget);
    }

    private static ResponseInputStream<GetObjectResponse> object(byte[] bytes, long length) {
        return new ResponseInputStream<>(GetObjectResponse.builder().contentLength(length).build(),
                AbortableInputStream.create(new ByteArrayInputStream(bytes)));
    }
}
