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
import com.vinnot.wine.application.query.response.WineDetailsResponse;
import com.vinnot.wine.domain.model.Wine;
import com.vinnot.wine.domain.valueobject.GrapeComposition;
import com.vinnot.wine.domain.valueobject.GrapeComposition.Share;
import com.vinnot.wine.domain.valueobject.VineyardAltitude;
import com.vinnot.wine.domain.valueobject.WineType;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * #568 contract: staff wine writes accept each grape's share and the vineyard altitude range, answer them in the wine
 * details, and refuse impossible values with 400 {@code INVALID_GRAPE_COMPOSITION} or {@code INVALID_VINEYARD_ALTITUDE}.
 */
@WebMvcTest(WineAdminController.class)
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class})
class WineGrapeCompositionContractTest {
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
    void applyTheWineRules() throws Exception {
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
            CreateWineCommand command = invocation.getArgument(0, CreateWineCommand.class);
            GrapeComposition.of(command.grapeComposition());
            VineyardAltitude.ofNullable(command.vineyardAltitudeMinMeters(), command.vineyardAltitudeMaxMeters());
            return UUID.randomUUID();
        });
        doAnswer(invocation -> {
            UpdateWineCommand command = invocation.getArgument(0, UpdateWineCommand.class);
            VineyardAltitude.ofNullable(command.vineyardAltitudeMinMeters(), command.vineyardAltitudeMaxMeters());
            return null;
        }).when(update).execute(any());
        Wine wine = Wine.builder().id(UUID.randomUUID()).name("Piedra Parada Red Blend").wineType(WineType.RED)
                .grapeComposition(GrapeComposition.of(List.of(new Share("Merlot", 70), new Share("Pinot Noir", 30))))
                .vineyardAltitude(VineyardAltitude.of(300, 400)).build();
        when(detail.execute(any())).thenReturn(WineDetailsResponse.fromDomain(wine));
    }

    @Test
    void createsAWineWithItsSharesAndAltitudeAndAnswersThemInTheDetails() throws Exception {
        mvc.perform(staff(post("/admin/wines").servletPath("/admin/wines"))
                        .content("{\"name\":\"Piedra Parada Red Blend\",\"wineryId\":\"" + UUID.randomUUID()
                                + "\",\"wineType\":\"RED\",\"grapeComposition\":[{\"grape\":\"Merlot\",\"percent\":70},"
                                + "{\"grape\":\"Pinot Noir\",\"percent\":30}],\"vineyardAltitudeMinMeters\":300,"
                                + "\"vineyardAltitudeMaxMeters\":400}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.grapes[0]").value("Merlot"))
                .andExpect(jsonPath("$.grapeComposition[0].grape").value("Merlot"))
                .andExpect(jsonPath("$.grapeComposition[0].percent").value(70))
                .andExpect(jsonPath("$.grapeComposition[1].grape").value("Pinot Noir"))
                .andExpect(jsonPath("$.vineyardAltitudeMinMeters").value(300))
                .andExpect(jsonPath("$.vineyardAltitudeMaxMeters").value(400));

        var command = ArgumentCaptor.forClass(CreateWineCommand.class);
        verify(create).execute(command.capture());
        assertThat(command.getValue().grapeComposition()).containsExactly(new Share("Merlot", 70),
                new Share("Pinot Noir", 30));
        assertThat(command.getValue().vineyardAltitudeMinMeters()).isEqualTo(300);
        assertThat(command.getValue().vineyardAltitudeMaxMeters()).isEqualTo(400);
    }

    @Test
    void anUpdateCarriesTheSharesAndTheAltitudeToTheCommand() throws Exception {
        UUID id = UUID.randomUUID();
        mvc.perform(staff(patch("/admin/wines/{id}", id).servletPath("/admin/wines/" + id))
                        .content("{\"grapeComposition\":[{\"grape\":\"Malbec\",\"percent\":null}],"
                                + "\"vineyardAltitudeMinMeters\":1200,\"vineyardAltitudeMaxMeters\":1200,"
                                + "\"clearFields\":[\"descriptionEn\"]}"))
                .andExpect(status().isOk());

        var command = ArgumentCaptor.forClass(UpdateWineCommand.class);
        verify(update).execute(command.capture());
        assertThat(command.getValue().grapeComposition()).containsExactly(new Share("Malbec", null));
        assertThat(command.getValue().vineyardAltitudeMinMeters()).isEqualTo(1200);
        assertThat(command.getValue().clearFields()).containsExactly("descriptionEn");
    }

    /** The admin editors send [] for a wine without grapes and turn a null field into a clearFields entry. */
    @Test
    void anUpdateCarriesAnEmptyGrapeListAndTheClearedFields() throws Exception {
        UUID id = UUID.randomUUID();
        mvc.perform(staff(patch("/admin/wines/{id}", id).servletPath("/admin/wines/" + id))
                        .content("{\"grapeComposition\":[],\"clearFields\":[\"vineyardAltitudeMinMeters\","
                                + "\"vineyardAltitudeMaxMeters\"]}"))
                .andExpect(status().isOk());

        var command = ArgumentCaptor.forClass(UpdateWineCommand.class);
        verify(update).execute(command.capture());
        assertThat(command.getValue().grapeComposition()).isEmpty();
        assertThat(command.getValue().clearFields())
                .containsExactlyInAnyOrder("vineyardAltitudeMinMeters", "vineyardAltitudeMaxMeters");
    }

    @Test
    void theStaffWineDetailAnswersTheSharesAndTheAltitude() throws Exception {
        UUID id = UUID.randomUUID();
        mvc.perform(staff(get("/admin/wines/{id}", id).servletPath("/admin/wines/" + id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grapeComposition[0].grape").value("Merlot"))
                .andExpect(jsonPath("$.grapeComposition[1].percent").value(30))
                .andExpect(jsonPath("$.vineyardAltitudeMinMeters").value(300))
                .andExpect(jsonPath("$.vineyardAltitudeMaxMeters").value(400));
    }

    @Test
    void refusesImpossibleSharesOrAltitudesWithTheirOwnCodes() throws Exception {
        mvc.perform(staff(post("/admin/wines").servletPath("/admin/wines"))
                        .content("{\"name\":\"Blend\",\"wineryId\":\"" + UUID.randomUUID() + "\",\"wineType\":\"RED\","
                                + "\"grapeComposition\":[{\"grape\":\"Merlot\",\"percent\":80},"
                                + "{\"grape\":\"Malbec\",\"percent\":30}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_GRAPE_COMPOSITION"));
        UUID id = UUID.randomUUID();
        mvc.perform(staff(patch("/admin/wines/{id}", id).servletPath("/admin/wines/" + id))
                        .content("{\"vineyardAltitudeMinMeters\":1700,\"vineyardAltitudeMaxMeters\":900}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_VINEYARD_ALTITUDE"));
    }

    private static MockHttpServletRequestBuilder staff(MockHttpServletRequestBuilder request) {
        return request.with(authentication(new UsernamePasswordAuthenticationToken(UUID.randomUUID().toString(), null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"), new SimpleGrantedAuthority("WINE_CREATE"),
                                new SimpleGrantedAuthority("WINE_UPDATE")))))
                .header("Authorization", "Bearer test").header("X-Admin-Reauthentication", "proof")
                .contentType(MediaType.APPLICATION_JSON);
    }
}
