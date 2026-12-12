package com.vinnot.admin.infrastructure.web.controller;

import com.vinnot.legal.application.port.in.LegalAgreementUseCase;
import com.vinnot.shared.infrastructure.config.SecurityConfig;
import com.vinnot.shared.infrastructure.security.JwtAuthenticationFilter;
import com.vinnot.shared.infrastructure.security.RateLimitingFilter;
import com.vinnot.shared.infrastructure.security.RestAuthenticationEntryPoint;
import com.vinnot.user.application.port.out.ReauthenticationProofPort;
import com.vinnot.wine.application.command.model.CreateWineCommand;
import com.vinnot.wine.application.command.model.UpdateWineCommand;
import com.vinnot.wine.application.port.in.CheckWineReadAccessUseCase;
import com.vinnot.wine.application.port.in.CreateWineUseCase;
import com.vinnot.wine.application.port.in.DeleteWineUseCase;
import com.vinnot.wine.application.port.in.GetWineByIdUseCase;
import com.vinnot.wine.application.port.in.SearchWinesUseCase;
import com.vinnot.wine.application.port.in.ToggleWineActiveUseCase;
import com.vinnot.wine.application.port.in.ToggleWineFeaturedUseCase;
import com.vinnot.wine.application.port.in.UpdateWineUseCase;
import com.vinnot.wine.domain.model.Wine;
import com.vinnot.wine.infrastructure.web.controller.WineWriteController;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A vintage before 1900 answers 400 {@code INVALID_VINTAGE} with {@code details[0].field} {@code vintage} on the staff
 * and the member wine writes (#556), instead of the generic {@code E1001} a request annotation would answer first.
 */
@WebMvcTest({WineAdminController.class, WineWriteController.class})
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class})
class WineVintageErrorContractTest {
    @MockitoBean private ReauthenticationProofPort reauthenticationProofs;
    @MockitoBean private CheckWineReadAccessUseCase wineReadAccess;
    @MockitoBean private LegalAgreementUseCase legalAgreements;
    @MockitoBean private JwtAuthenticationFilter jwt;
    @MockitoBean private RateLimitingFilter limiter;
    @MockitoBean private CreateWineUseCase create;
    @MockitoBean private UpdateWineUseCase update;
    @MockitoBean private DeleteWineUseCase delete;
    @MockitoBean private ToggleWineFeaturedUseCase featured;
    @MockitoBean private ToggleWineActiveUseCase active;
    @MockitoBean private GetWineByIdUseCase detail;
    @MockitoBean private SearchWinesUseCase search;
    @Autowired private MockMvc mvc;

    @BeforeEach
    void applyTheCatalogRule() throws Exception {
        when(reauthenticationProofs.permits(any(), any(), any())).thenReturn(true);
        doAnswer(invocation -> {
            invocation.getArgument(2, FilterChain.class).doFilter(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(jwt).doFilter(any(), any(), any());
        doAnswer(invocation -> {
            invocation.getArgument(2, FilterChain.class).doFilter(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(limiter).doFilter(any(), any(), any());
        when(create.execute(any())).thenAnswer(invocation -> {
            Wine.requireCatalogVintage(invocation.getArgument(0, CreateWineCommand.class).vintage());
            return UUID.randomUUID();
        });
        doAnswer(invocation -> {
            Wine.requireCatalogVintage(invocation.getArgument(0, UpdateWineCommand.class).vintage());
            return null;
        }).when(update).execute(any());
    }

    @Test
    void theStaffWineWritesAnswerInvalidVintageNamingTheField() throws Exception {
        UUID id = UUID.randomUUID();
        expectInvalidVintage(post("/admin/wines").servletPath("/admin/wines"),
                "{\"name\":\"Centenario\",\"wineryId\":\"" + UUID.randomUUID()
                        + "\",\"wineType\":\"RED\",\"vintage\":1850}");
        expectInvalidVintage(patch("/admin/wines/{id}", id).servletPath("/admin/wines/" + id),
                "{\"vintage\":1850}");
    }

    @Test
    void theMemberWineWritesAnswerInvalidVintageNamingTheField() throws Exception {
        UUID id = UUID.randomUUID();
        expectInvalidVintage(post("/wines").servletPath("/wines"),
                "{\"name\":\"Centenario\",\"wineType\":\"RED\",\"vintage\":1850}");
        expectInvalidVintage(patch("/wines/{id}", id).servletPath("/wines/" + id), "{\"vintage\":1850}");
    }

    @Test
    void aVintageAfter2100IsStillAFieldValidationError() throws Exception {
        UUID id = UUID.randomUUID();
        mvc.perform(patch("/admin/wines/{id}", id).servletPath("/admin/wines/" + id).with(authentication(staff()))
                        .header("Authorization", "Bearer test").header("X-Admin-Reauthentication", "proof")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"vintage\":2101}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("E1001"))
                .andExpect(jsonPath("$.details[0].field").value("vintage"));
    }

    private void expectInvalidVintage(MockHttpServletRequestBuilder request, String body) throws Exception {
        mvc.perform(request.with(authentication(staff()))
                        .header("Authorization", "Bearer test").header("X-Admin-Reauthentication", "proof")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_VINTAGE"))
                .andExpect(jsonPath("$.details[0].field").value("vintage"));
    }

    private static UsernamePasswordAuthenticationToken staff() {
        return new UsernamePasswordAuthenticationToken(UUID.randomUUID().toString(), null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"), new SimpleGrantedAuthority("WINE_CREATE"),
                        new SimpleGrantedAuthority("WINE_UPDATE")));
    }
}
