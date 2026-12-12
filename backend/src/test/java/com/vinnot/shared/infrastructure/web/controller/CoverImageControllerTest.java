package com.vinnot.shared.infrastructure.web.controller;

import com.vinnot.shared.application.media.CoverImageUseCase;
import com.vinnot.shared.application.port.FileStoragePort;
import com.vinnot.shared.infrastructure.web.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.ByteArrayInputStream;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CoverImageControllerTest {

    private final CoverImageUseCase images = mock(CoverImageUseCase.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new CoverImageController(images))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void aCoverNameThatIsNotAnImageIdAnswersNotFound() throws Exception {
        mvc.perform(get("/uploads/covers/missing.webp"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        verifyNoInteractions(images);
    }

    @Test
    void servesAStoredCoverWithoutCaching() throws Exception {
        UUID id = UUID.randomUUID();
        byte[] bytes = {1, 2, 3};
        when(images.read(eq(id), any())).thenReturn(
                new FileStoragePort.StoredFile(new ByteArrayInputStream(bytes), "image/webp", bytes.length));

        mvc.perform(get("/uploads/covers/" + id + ".webp"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/webp"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().bytes(bytes));
    }
}
