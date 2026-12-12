package com.vinnot.admin.infrastructure.web.controller;

import com.vinnot.admin.application.port.in.GetAdminReviewByIdUseCase;
import com.vinnot.admin.application.port.in.GetAdminStatsUseCase;
import com.vinnot.admin.application.port.in.GetAdminUserByIdUseCase;
import com.vinnot.admin.application.port.in.SearchAdminEventsUseCase;
import com.vinnot.admin.application.port.in.SearchAdminReviewsUseCase;
import com.vinnot.admin.application.port.in.SearchAdminUsersUseCase;
import com.vinnot.admin.application.query.model.AdminEventSortField;
import com.vinnot.admin.application.query.model.AdminReviewSortField;
import com.vinnot.admin.application.query.model.AdminUserSortField;
import com.vinnot.admin.application.query.model.SearchAdminEventsQuery;
import com.vinnot.admin.application.query.model.SearchAdminReviewsQuery;
import com.vinnot.admin.application.query.model.SearchAdminUsersQuery;
import com.vinnot.event.application.port.in.CancelEventUseCase;
import com.vinnot.event.application.port.in.CreateEventUseCase;
import com.vinnot.event.application.port.in.GetEventByIdUseCase;
import com.vinnot.event.application.port.in.PublishEventUseCase;
import com.vinnot.event.application.port.in.UpdateEventUseCase;
import com.vinnot.legal.application.port.in.LegalAgreementUseCase;
import com.vinnot.review.application.port.in.DeleteReviewUseCase;
import com.vinnot.shared.application.query.ListSort;
import com.vinnot.shared.domain.valueobject.PageQuery;
import com.vinnot.shared.infrastructure.config.SecurityConfig;
import com.vinnot.shared.infrastructure.security.JwtAuthenticationFilter;
import com.vinnot.shared.infrastructure.security.RateLimitingFilter;
import com.vinnot.shared.infrastructure.security.RestAuthenticationEntryPoint;
import com.vinnot.user.application.port.in.AssignRoleUseCase;
import com.vinnot.user.application.port.in.BanUserUseCase;
import com.vinnot.user.application.port.in.DeleteUserAdminUseCase;
import com.vinnot.user.application.port.in.UnbanUserUseCase;
import com.vinnot.user.application.port.in.UpdateUserAdminUseCase;
import com.vinnot.user.application.port.out.ReauthenticationProofPort;
import com.vinnot.wine.application.port.in.CheckWineReadAccessUseCase;
import com.vinnot.wine.application.port.in.CreateWineUseCase;
import com.vinnot.wine.application.port.in.DeleteWineUseCase;
import com.vinnot.wine.application.port.in.GetWineByIdUseCase;
import com.vinnot.wine.application.port.in.GetWineSubmissionImageUseCase;
import com.vinnot.wine.application.port.in.GetWineSubmissionUseCase;
import com.vinnot.wine.application.port.in.ReviewWineSubmissionUseCase;
import com.vinnot.wine.application.port.in.SearchWineSubmissionsUseCase;
import com.vinnot.wine.application.port.in.SearchWinesUseCase;
import com.vinnot.wine.application.port.in.ToggleWineActiveUseCase;
import com.vinnot.wine.application.port.in.ToggleWineFeaturedUseCase;
import com.vinnot.wine.application.port.in.UpdateWineUseCase;
import com.vinnot.wine.application.query.model.SearchWineSubmissionsQuery;
import com.vinnot.wine.application.query.model.SearchWinesQuery;
import com.vinnot.wine.application.query.model.WineSubmissionSortField;
import com.vinnot.wine.domain.model.WineSubmissionStatus;
import com.vinnot.wine.infrastructure.web.controller.WineSubmissionAdminController;
import com.vinnot.wineroute.application.port.in.AddRouteStopUseCase;
import com.vinnot.wineroute.application.port.in.ArchiveWineRouteUseCase;
import com.vinnot.wineroute.application.port.in.CreateWineRouteUseCase;
import com.vinnot.wineroute.application.port.in.DeleteWineRouteUseCase;
import com.vinnot.wineroute.application.port.in.GetWineRouteByIdUseCase;
import com.vinnot.wineroute.application.port.in.PublishWineRouteUseCase;
import com.vinnot.wineroute.application.port.in.SearchAllWineRoutesUseCase;
import com.vinnot.wineroute.application.port.in.UpdateWineRouteUseCase;
import com.vinnot.wineroute.application.query.model.SearchAllWineRoutesQuery;
import com.vinnot.wineroute.application.query.model.WineRouteSortField;
import com.vinnot.winery.application.port.in.CreateWineryUseCase;
import com.vinnot.winery.application.port.in.DeleteWineryUseCase;
import com.vinnot.winery.application.port.in.GetWineryByIdUseCase;
import com.vinnot.winery.application.port.in.SearchWineriesUseCase;
import com.vinnot.winery.application.port.in.UpdateWineryUseCase;
import com.vinnot.winery.application.query.model.SearchWineriesQuery;
import com.vinnot.winery.application.query.model.WinerySortField;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Staff lists accept {@code sortBy} (one of the list's column keys) and {@code sortDirection} ({@code asc} or
 * {@code desc}), both ignoring case (#556). An unknown value answers 400 {@code E1001} naming the parameter; without
 * {@code sortBy} the list keeps its default order.
 */
@WebMvcTest({WineAdminController.class, WineryAdminController.class, WineRouteAdminController.class,
        EventAdminController.class, ReviewAdminController.class, UserAdminController.class,
        WineSubmissionAdminController.class})
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class})
@MockitoBean(types = {CreateWineUseCase.class, UpdateWineUseCase.class, DeleteWineUseCase.class,
        ToggleWineFeaturedUseCase.class, ToggleWineActiveUseCase.class, GetWineByIdUseCase.class,
        CreateWineryUseCase.class, UpdateWineryUseCase.class, DeleteWineryUseCase.class, GetWineryByIdUseCase.class,
        CreateWineRouteUseCase.class, UpdateWineRouteUseCase.class, AddRouteStopUseCase.class,
        PublishWineRouteUseCase.class, ArchiveWineRouteUseCase.class, DeleteWineRouteUseCase.class,
        GetWineRouteByIdUseCase.class, CreateEventUseCase.class, UpdateEventUseCase.class, PublishEventUseCase.class,
        CancelEventUseCase.class, GetEventByIdUseCase.class, GetAdminReviewByIdUseCase.class,
        DeleteReviewUseCase.class, GetAdminStatsUseCase.class, GetWineSubmissionUseCase.class,
        GetWineSubmissionImageUseCase.class, ReviewWineSubmissionUseCase.class, GetAdminUserByIdUseCase.class,
        UpdateUserAdminUseCase.class, BanUserUseCase.class, UnbanUserUseCase.class, AssignRoleUseCase.class,
        DeleteUserAdminUseCase.class})
class AdminListSortingControllerTest {
    @MockitoBean private ReauthenticationProofPort reauthenticationProofs;
    @MockitoBean private CheckWineReadAccessUseCase wineReadAccess;
    @MockitoBean private LegalAgreementUseCase legalAgreements;
    @MockitoBean private JwtAuthenticationFilter jwt;
    @MockitoBean private RateLimitingFilter limiter;
    @MockitoBean private SearchWinesUseCase wines;
    @MockitoBean private SearchWineriesUseCase wineries;
    @MockitoBean private SearchAllWineRoutesUseCase routes;
    @MockitoBean private SearchAdminEventsUseCase events;
    @MockitoBean private SearchAdminReviewsUseCase reviews;
    @MockitoBean private SearchAdminUsersUseCase users;
    @MockitoBean private SearchWineSubmissionsUseCase submissions;
    @Autowired private MockMvc mvc;

    @BeforeEach
    void passThroughFilters() throws Exception {
        when(reauthenticationProofs.permits(any(), any(), any())).thenReturn(true);
        doAnswer(invocation -> {
            invocation.getArgument(2, FilterChain.class).doFilter(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(jwt).doFilter(any(), any(), any());
        doAnswer(invocation -> {
            invocation.getArgument(2, FilterChain.class).doFilter(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(limiter).doFilter(any(), any(), any());
    }

    @Test
    void usersAreOrderedByTheRequestedColumnInEitherDirection() throws Exception {
        list("/admin/users?sortBy=lastLoginAt&sortDirection=desc");
        verify(users).execute(new SearchAdminUsersQuery(null, 0, 20,
                new ListSort<>(AdminUserSortField.LAST_LOGIN_AT, PageQuery.SortDirection.DESC)));
        list("/admin/users?search=ana&sortBy=EMAIL&sortDirection=ASC");
        verify(users).execute(new SearchAdminUsersQuery("ana", 0, 20,
                new ListSort<>(AdminUserSortField.EMAIL, PageQuery.SortDirection.ASC)));
        list("/admin/users?sortBy=status");
        verify(users).execute(new SearchAdminUsersQuery(null, 0, 20,
                new ListSort<>(AdminUserSortField.STATUS, PageQuery.SortDirection.ASC)));
    }

    @Test
    void reviewsAreOrderedByTheRequestedColumnInEitherDirection() throws Exception {
        list("/admin/reviews?sortBy=rating&sortDirection=desc");
        verify(reviews).execute(new SearchAdminReviewsQuery(null, 0, 20,
                new ListSort<>(AdminReviewSortField.RATING, PageQuery.SortDirection.DESC)));
        list("/admin/reviews?sortBy=likesCount&sortDirection=asc");
        verify(reviews).execute(new SearchAdminReviewsQuery(null, 0, 20,
                new ListSort<>(AdminReviewSortField.LIKES_COUNT, PageQuery.SortDirection.ASC)));
    }

    @Test
    void eventsAreOrderedByTheRequestedColumnInEitherDirection() throws Exception {
        list("/admin/events?type=TASTING&sortBy=startDate&sortDirection=desc");
        verify(events).execute(new SearchAdminEventsQuery(null, "TASTING", null, 0, 20,
                new ListSort<>(AdminEventSortField.START_DATE, PageQuery.SortDirection.DESC)));
        list("/admin/events?sortBy=currentAttendees&sortDirection=asc");
        verify(events).execute(new SearchAdminEventsQuery(null, null, null, 0, 20,
                new ListSort<>(AdminEventSortField.CURRENT_ATTENDEES, PageQuery.SortDirection.ASC)));
    }

    @Test
    void routesAreOrderedByTheRequestedColumnInEitherDirection() throws Exception {
        list("/admin/routes?sortBy=estimatedDuration&sortDirection=desc");
        verify(routes).execute(new SearchAllWineRoutesQuery(null, 0, 20,
                new ListSort<>(WineRouteSortField.ESTIMATED_DURATION, PageQuery.SortDirection.DESC)));
        list("/admin/routes?sortBy=name&sortDirection=asc");
        verify(routes).execute(new SearchAllWineRoutesQuery(null, 0, 20,
                new ListSort<>(WineRouteSortField.NAME, PageQuery.SortDirection.ASC)));
    }

    @Test
    void wineriesAreOrderedByTheRequestedColumnInEitherDirection() throws Exception {
        list("/admin/wineries?country=Argentina&sortBy=establishedYear&sortDirection=desc");
        verify(wineries).execute(new SearchWineriesQuery(null, "Argentina", null, 0, 20,
                new ListSort<>(WinerySortField.ESTABLISHED_YEAR, PageQuery.SortDirection.DESC)));
        list("/admin/wineries?sortBy=name&sortDirection=asc");
        verify(wineries).execute(new SearchWineriesQuery(null, null, null, 0, 20,
                new ListSort<>(WinerySortField.NAME, PageQuery.SortDirection.ASC)));
    }

    @Test
    void submissionsAreOrderedByTheRequestedColumnInEitherDirection() throws Exception {
        list("/admin/wine-submissions?sortBy=wineryName&sortDirection=desc");
        verify(submissions).execute(new SearchWineSubmissionsQuery(null, null, 0, 20,
                new ListSort<>(WineSubmissionSortField.WINERY_NAME, PageQuery.SortDirection.DESC), "es"));
        list("/admin/wine-submissions?status=PENDING&sortBy=createdAt&sortDirection=asc");
        verify(submissions).execute(new SearchWineSubmissionsQuery(
                WineSubmissionStatus.PENDING, null, 0, 20,
                new ListSort<>(WineSubmissionSortField.CREATED_AT, PageQuery.SortDirection.ASC), "es"));
    }

    @Test
    void winesPassTheStaffCatalogOrderOptionInEitherDirection() throws Exception {
        list("/admin/wines?sortBy=wineType&sortDirection=desc");
        verify(wines).execute(new SearchWinesQuery(null, null, null, null, null, null, null, null, null, null, null,
                "type", "desc", true, 0, 20));
        list("/admin/wines?sortBy=ratingAverage&sortDirection=asc");
        verify(wines).execute(new SearchWinesQuery(null, null, null, null, null, null, null, null, null, null, null,
                "rating", "asc", true, 0, 20));
        list("/admin/wines?sortBy=isActive");
        verify(wines).execute(new SearchWinesQuery(null, null, null, null, null, null, null, null, null, null, null,
                "active", "asc", true, 0, 20));
    }

    @Test
    void withoutSortByEveryListKeepsItsDefaultOrder() throws Exception {
        for (String section : List.of("wines", "wineries", "routes", "events", "reviews", "users",
                "wine-submissions")) {
            list("/admin/" + section + "?sortDirection=desc");
        }
        verify(wines).execute(new SearchWinesQuery(null, null, null, 0, 20, true));
        verify(wineries).execute(new SearchWineriesQuery(null, null, null, 0, 20, null));
        verify(routes).execute(new SearchAllWineRoutesQuery(null, 0, 20, null));
        verify(events).execute(new SearchAdminEventsQuery(null, null, null, 0, 20, null));
        verify(reviews).execute(new SearchAdminReviewsQuery(null, 0, 20, null));
        verify(users).execute(new SearchAdminUsersQuery(null, 0, 20, null));
        verify(submissions).execute(new SearchWineSubmissionsQuery(null, null, 0, 20, null, "es"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"wines", "wineries", "routes", "events", "reviews", "users", "wine-submissions"})
    void anUnknownColumnIsRejectedNamingSortBy(String section) throws Exception {
        mvc.perform(get("/admin/" + section + "?sortBy=password").with(asAdmin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("E1001"))
                .andExpect(jsonPath("$.details[0].field").value("sortBy"))
                .andExpect(jsonPath("$.details[0].message").value(startsWith("Must be one of: ")));
        verifyNoSearch();
    }

    @ParameterizedTest
    @ValueSource(strings = {"wines", "wineries", "routes", "events", "reviews", "users", "wine-submissions"})
    void anUnknownDirectionIsRejectedNamingSortDirection(String section) throws Exception {
        mvc.perform(get("/admin/" + section + "?sortBy=name&sortDirection=up").with(asAdmin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("E1001"))
                .andExpect(jsonPath("$.details[0].field").value("sortDirection"))
                .andExpect(jsonPath("$.details[0].message").value("Must be one of: asc, desc"));
        verifyNoSearch();
    }

    @Test
    void withoutSortByAnUnknownDirectionIsIgnoredAndTheDefaultOrderKept() throws Exception {
        for (String section : List.of("wines", "wineries", "routes", "events", "reviews", "users",
                "wine-submissions")) {
            list("/admin/" + section + "?sortDirection=up");
        }
        verify(wines).execute(new SearchWinesQuery(null, null, null, 0, 20, true));
        verify(wineries).execute(new SearchWineriesQuery(null, null, null, 0, 20, null));
        verify(routes).execute(new SearchAllWineRoutesQuery(null, 0, 20, null));
        verify(events).execute(new SearchAdminEventsQuery(null, null, null, 0, 20, null));
        verify(reviews).execute(new SearchAdminReviewsQuery(null, 0, 20, null));
        verify(users).execute(new SearchAdminUsersQuery(null, 0, 20, null));
        verify(submissions).execute(new SearchWineSubmissionsQuery(null, null, 0, 20, null, "es"));
    }

    private void verifyNoSearch() {
        verifyNoInteractions(wines, wineries, routes, events, reviews, users, submissions);
    }

    private void list(String path) throws Exception {
        mvc.perform(get(path).with(asAdmin())).andExpect(status().isOk());
    }

    private RequestPostProcessor asAdmin() {
        return request -> {
            request.setServletPath(request.getRequestURI());
            request.addHeader("Authorization", "Bearer test");
            request.addHeader("X-Admin-Reauthentication", "proof");
            return authentication(new UsernamePasswordAuthenticationToken(UUID.randomUUID().toString(), null,
                    List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))).postProcessRequest(request);
        };
    }
}
