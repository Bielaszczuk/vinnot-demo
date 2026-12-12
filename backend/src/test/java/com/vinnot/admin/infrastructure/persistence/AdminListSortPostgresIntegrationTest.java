package com.vinnot.admin.infrastructure.persistence;

import com.vinnot.admin.application.query.model.AdminEventSortField;
import com.vinnot.admin.application.query.model.AdminReviewSortField;
import com.vinnot.admin.application.query.model.AdminUserSortField;
import com.vinnot.event.application.port.out.EventRegistrationPointsPort;
import com.vinnot.event.domain.model.Event;
import com.vinnot.event.infrastructure.persistence.adapter.EventPersistenceAdapter;
import com.vinnot.review.domain.model.Review;
import com.vinnot.review.infrastructure.persistence.adapter.ReviewPersistenceAdapter;
import com.vinnot.review.infrastructure.persistence.mapper.ReviewPersistenceMapperImpl;
import com.vinnot.shared.application.query.ListSort;
import com.vinnot.shared.application.query.SortableField;
import com.vinnot.shared.domain.valueobject.PageQuery;
import com.vinnot.shared.domain.valueobject.PageResult;
import com.vinnot.user.domain.model.User;
import com.vinnot.user.infrastructure.persistence.adapter.AccountDeletionIntegrity;
import com.vinnot.user.infrastructure.persistence.adapter.UserPersistenceAdapter;
import com.vinnot.wine.application.query.model.WineSubmissionSortField;
import com.vinnot.wine.domain.model.WineSubmission;
import com.vinnot.wine.infrastructure.persistence.adapter.WineSubmissionPersistenceAdapter;
import com.vinnot.wineroute.application.query.model.WineRouteSortField;
import com.vinnot.wineroute.domain.model.WineRoute;
import com.vinnot.wineroute.infrastructure.persistence.adapter.WineRoutePersistenceAdapter;
import com.vinnot.winery.application.query.model.WinerySortField;
import com.vinnot.winery.domain.model.Winery;
import com.vinnot.winery.infrastructure.persistence.adapter.WineryPersistenceAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Staff lists ordered by a column (#556): each sortable field orders the whole result in both directions before
 * paging, rows without a value of a nullable field go last, and without a requested order each list keeps its
 * previous order.
 */
@DataJpaTest(properties = {"spring.flyway.enabled=true", "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.open-in-view=false"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({UserPersistenceAdapter.class, ReviewPersistenceAdapter.class, ReviewPersistenceMapperImpl.class,
        EventPersistenceAdapter.class, WineRoutePersistenceAdapter.class, WineryPersistenceAdapter.class,
        WineSubmissionPersistenceAdapter.class})
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AdminListSortPostgresIntegrationTest {
    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    private static final Instant BASE = Instant.parse("2026-01-01T10:00:00Z");

    @MockitoBean private AccountDeletionIntegrity deletionIntegrity;
    @MockitoBean private EventRegistrationPointsPort registrationPoints;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserPersistenceAdapter users;
    @Autowired private ReviewPersistenceAdapter reviews;
    @Autowired private EventPersistenceAdapter events;
    @Autowired private WineRoutePersistenceAdapter routes;
    @Autowired private WineryPersistenceAdapter wineries;
    @Autowired private WineSubmissionPersistenceAdapter submissions;

    private UUID author;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @BeforeEach
    void author() {
        author = user("srtauthor", "author@example.invalid", null, false, true);
    }

    @Test
    void ordersStaffUsersByEmailSignInAndAccountState() {
        user("srtu_carla", "a@example.invalid", null, false, true);
        user("srtu_ana", "b@example.invalid", BASE.plusSeconds(60), true, true);
        user("srtu_bruno", "c@example.invalid", BASE, false, false);

        assertThat(usernames(PageQuery.of(0, 20, "username", PageQuery.SortDirection.ASC)))
                .containsExactly("srtu_ana", "srtu_bruno", "srtu_carla");
        assertThat(usernames(page(AdminUserSortField.EMAIL, false)))
                .containsExactly("srtu_carla", "srtu_ana", "srtu_bruno");
        assertThat(usernames(page(AdminUserSortField.EMAIL, true)))
                .containsExactly("srtu_bruno", "srtu_ana", "srtu_carla");
        assertThat(usernames(page(AdminUserSortField.LAST_LOGIN_AT, true)))
                .containsExactly("srtu_ana", "srtu_bruno", "srtu_carla");
        assertThat(usernames(page(AdminUserSortField.LAST_LOGIN_AT, false)))
                .containsExactly("srtu_bruno", "srtu_ana", "srtu_carla");
        assertThat(usernames(page(AdminUserSortField.STATUS, false)))
                .containsExactly("srtu_bruno", "srtu_carla", "srtu_ana");
        assertThat(usernames(page(AdminUserSortField.STATUS, true)))
                .containsExactly("srtu_ana", "srtu_carla", "srtu_bruno");
    }

    @Test
    void ordersStaffReviewsByRatingLikesAndTitle() {
        UUID wine = UUID.randomUUID();
        jdbc.update("INSERT INTO wines(id,name,wine_type,is_active) VALUES (?,'Sort wine','RED',true)", wine);
        review(wine, "srtkw b", 3, 10, BASE);
        review(wine, "srtkw a", 5, 0, BASE.plusSeconds(120));
        review(wine, "srtkw c", 4, 5, BASE.plusSeconds(60));

        assertThat(titles(PageQuery.of(0, 20, "createdAt", PageQuery.SortDirection.DESC)))
                .containsExactly("srtkw a", "srtkw c", "srtkw b");
        assertThat(titles(page(AdminReviewSortField.RATING, true))).containsExactly("srtkw a", "srtkw c", "srtkw b");
        assertThat(titles(page(AdminReviewSortField.RATING, false))).containsExactly("srtkw b", "srtkw c", "srtkw a");
        assertThat(titles(page(AdminReviewSortField.LIKES_COUNT, false)))
                .containsExactly("srtkw a", "srtkw c", "srtkw b");
        assertThat(titles(page(AdminReviewSortField.TITLE, true))).containsExactly("srtkw c", "srtkw b", "srtkw a");
    }

    /** Reviews with an empty or blank title go last in both directions, like reviews without one. */
    @Test
    void putsStaffReviewsWithoutATitleLastInBothDirections() {
        UUID wine = UUID.randomUUID();
        jdbc.update("INSERT INTO wines(id,name,wine_type,is_active) VALUES (?,'srtblank wine','RED',true)", wine);
        titledReview(wine, "Bravo", "with bravo", 1);
        titledReview(wine, "", "empty", 2);
        titledReview(wine, "Alfa", "with alfa", 3);
        titledReview(wine, null, "missing", 4);
        titledReview(wine, "   ", "blank", 5);

        for (boolean descending : List.of(false, true)) {
            PageQuery byTitle = page(AdminReviewSortField.TITLE, descending);
            List<String> titled = descending ? List.of("with bravo", "with alfa") : List.of("with alfa", "with bravo");
            for (List<String> found : List.of(comments(reviews.searchByKeyword("srtblank", byTitle)),
                    comments(reviews.findAll(byTitle)))) {
                assertThat(found.subList(0, 2)).containsExactlyElementsOf(titled);
                assertThat(found.subList(2, found.size())).containsExactlyInAnyOrder("empty", "missing", "blank");
            }
        }
    }

    @Test
    void ordersStaffEventsByAttendeesAndCityAndKeepsTheSoonestFirstDefault() {
        event("srtev b", BASE.plusSeconds(3_600), BASE.plusSeconds(10), "Mendoza", 7);
        event("srtev a", BASE.plusSeconds(7_200), BASE, null, 2);
        event("srtev c", BASE.plusSeconds(3_600), BASE.plusSeconds(20), "Cafayate", 4);

        assertThat(eventTitles(PageQuery.of(0, 20))).containsExactly("srtev c", "srtev b", "srtev a");
        assertThat(eventTitles(page(AdminEventSortField.CURRENT_ATTENDEES, true)))
                .containsExactly("srtev b", "srtev c", "srtev a");
        assertThat(eventTitles(page(AdminEventSortField.LOCATION_CITY, false)))
                .containsExactly("srtev c", "srtev b", "srtev a");
        assertThat(eventTitles(page(AdminEventSortField.LOCATION_CITY, true)))
                .containsExactly("srtev b", "srtev c", "srtev a");
        assertThat(eventTitles(page(AdminEventSortField.TITLE, true)))
                .containsExactly("srtev c", "srtev b", "srtev a");
    }

    /** Events with an empty or blank city go last in both directions, like events without one. */
    @Test
    void putsStaffEventsWithoutACityLastInBothDirections() {
        event("srtcity b", BASE.plusSeconds(3_600), BASE, "Mendoza", 1);
        event("srtcity empty", BASE.plusSeconds(3_600), BASE, "", 1);
        event("srtcity a", BASE.plusSeconds(3_600), BASE, "Cafayate", 1);
        event("srtcity blank", BASE.plusSeconds(3_600), BASE, "  ", 1);
        event("srtcity missing", BASE.plusSeconds(3_600), BASE, null, 1);

        List<String> ascending = cityEventTitles(page(AdminEventSortField.LOCATION_CITY, false));
        List<String> descending = cityEventTitles(page(AdminEventSortField.LOCATION_CITY, true));

        assertThat(ascending).startsWith("srtcity a", "srtcity b");
        assertThat(descending).startsWith("srtcity b", "srtcity a");
        assertThat(ascending.subList(2, 5))
                .containsExactlyInAnyOrder("srtcity empty", "srtcity blank", "srtcity missing");
        assertThat(descending.subList(2, 5))
                .containsExactlyInAnyOrder("srtcity empty", "srtcity blank", "srtcity missing");
    }

    @Test
    void ordersStaffRoutesByDurationAndNameAndKeepsTheNewestFirstDefault() {
        route("srtrt b", 90, null, BASE);
        route("srtrt a", null, null, BASE.plusSeconds(60));
        route("srtrt c", 30, null, BASE.plusSeconds(30));

        assertThat(routeNames(PageQuery.of(0, 20))).containsExactly("srtrt a", "srtrt c", "srtrt b");
        assertThat(routeNames(page(WineRouteSortField.ESTIMATED_DURATION, false)))
                .containsExactly("srtrt c", "srtrt b", "srtrt a");
        assertThat(routeNames(page(WineRouteSortField.ESTIMATED_DURATION, true)))
                .containsExactly("srtrt b", "srtrt c", "srtrt a");
        assertThat(routeNames(page(WineRouteSortField.NAME, true))).containsExactly("srtrt c", "srtrt b", "srtrt a");
    }

    /**
     * The staff Duration column shows the Short, Medium or Long category, so it orders by that category first, with
     * the hours as the second key; routes without a category go last in both directions.
     */
    @Test
    void ordersStaffRoutesByDurationCategoryThenHoursWithUncategorizedRoutesLast() {
        route("srtrt short 6h", 360, "SHORT", BASE);
        route("srtrt long 4h", 240, "LONG", BASE.plusSeconds(10));
        route("srtrt medium", 120, "MEDIUM", BASE.plusSeconds(20));
        route("srtrt none", 30, null, BASE.plusSeconds(30));
        route("srtrt short 2h", 120, "SHORT", BASE.plusSeconds(40));

        assertThat(routeNames(page(WineRouteSortField.ESTIMATED_DURATION, false))).containsExactly(
                "srtrt short 2h", "srtrt short 6h", "srtrt medium", "srtrt long 4h", "srtrt none");
        assertThat(routeNames(page(WineRouteSortField.ESTIMATED_DURATION, true))).containsExactly(
                "srtrt long 4h", "srtrt medium", "srtrt short 6h", "srtrt short 2h", "srtrt none");
    }

    @Test
    void ordersStaffWineriesByFoundingYearAndKeepsTheNameDefault() {
        winery("srtwy b", 1990);
        winery("srtwy a", null);
        winery("srtwy c", 1885);

        assertThat(wineryNames(PageQuery.of(0, 20))).containsExactly("srtwy a", "srtwy b", "srtwy c");
        assertThat(wineryNames(page(WinerySortField.ESTABLISHED_YEAR, false)))
                .containsExactly("srtwy c", "srtwy b", "srtwy a");
        assertThat(wineryNames(page(WinerySortField.ESTABLISHED_YEAR, true)))
                .containsExactly("srtwy b", "srtwy c", "srtwy a");
        assertThat(wineryNames(page(WinerySortField.NAME, true))).containsExactly("srtwy c", "srtwy b", "srtwy a");
    }

    @Test
    void ordersStaffSubmissionsByStatusAndNamesAndKeepsTheNewestFirstDefault() {
        submission("srtsub b", "Bodega Z", "PENDING", BASE);
        submission("srtsub a", "Bodega Y", "REJECTED", BASE.plusSeconds(60));
        submission("srtsub c", "Bodega X", "APPROVED", BASE.plusSeconds(30));

        assertThat(submissionNames(PageQuery.of(0, 20, "createdAt", PageQuery.SortDirection.DESC)))
                .containsExactly("srtsub a", "srtsub c", "srtsub b");
        assertThat(submissionNames(page(WineSubmissionSortField.STATUS, false)))
                .containsExactly("srtsub c", "srtsub b", "srtsub a");
        assertThat(submissionNames(page(WineSubmissionSortField.WINERY_NAME, false)))
                .containsExactly("srtsub c", "srtsub a", "srtsub b");
        assertThat(submissionNames(page(WineSubmissionSortField.WINE_NAME, true)))
                .containsExactly("srtsub c", "srtsub b", "srtsub a");
    }

    @Test
    void breaksTiesByIdSoOffsetPagesNeitherRepeatNorSkipRows() {
        for (int index = 0; index < 6; index++) {
            winery("srtwy tie " + index, 2000);
        }
        PageQuery first = new ListSort<>(WinerySortField.ESTABLISHED_YEAR, PageQuery.SortDirection.ASC)
                .toPageQuery(0, 3);
        PageQuery second = new ListSort<>(WinerySortField.ESTABLISHED_YEAR, PageQuery.SortDirection.ASC)
                .toPageQuery(1, 3);
        List<UUID> ids = new ArrayList<>();
        wineries.search("srtwy tie", null, null, first).content().forEach(winery -> ids.add(winery.getId()));
        wineries.search("srtwy tie", null, null, second).content().forEach(winery -> ids.add(winery.getId()));

        assertThat(ids).containsExactlyElementsOf(jdbc.queryForList(
                "SELECT id FROM wineries WHERE name LIKE 'srtwy tie%' ORDER BY id", UUID.class));
    }

    private static <F extends Enum<F> & SortableField> PageQuery page(F field, boolean descending) {
        return new ListSort<>(field, descending ? PageQuery.SortDirection.DESC : PageQuery.SortDirection.ASC)
                .toPageQuery(0, 20);
    }

    private List<String> usernames(PageQuery page) {
        return users.searchByKeyword("srtu_", page).content().stream().map(User::getUsername).toList();
    }

    private List<String> titles(PageQuery page) {
        return reviews.searchByKeyword("srtkw", page).content().stream().map(Review::getTitle).toList();
    }

    private List<String> eventTitles(PageQuery page) {
        return events.searchAll("srtev", null, null, page).content().stream().map(Event::getTitle).toList();
    }

    private List<String> cityEventTitles(PageQuery page) {
        return events.searchAll("srtcity", null, null, page).content().stream().map(Event::getTitle).toList();
    }

    private static List<String> comments(PageResult<Review> page) {
        return page.content().stream().map(Review::getComment).toList();
    }

    private List<String> routeNames(PageQuery page) {
        return routes.searchAll("srtrt", page).content().stream().map(WineRoute::getName).toList();
    }

    private List<String> wineryNames(PageQuery page) {
        return wineries.search("srtwy", null, null, page).content().stream().map(Winery::getName).toList();
    }

    private List<String> submissionNames(PageQuery page) {
        return submissions.search(null, "srtsub", page).content().stream().map(WineSubmission::getWineName).toList();
    }

    private UUID user(String username, String email, Instant lastLogin, boolean locked, boolean active) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users(id,username,email,password,first_name,last_name,active,locked,last_login_at)
                VALUES (?,?,?,'fixture','Sort','Fixture',?,?,?)
                """, id, username, email, active, locked, timestamp(lastLogin));
        return id;
    }

    private void review(UUID wine, String title, int rating, int likes, Instant createdAt) {
        jdbc.update("""
                INSERT INTO reviews(id,wine_id,user_id,rating,title,comment,likes_count,publication_status,created_at)
                VALUES (?,?,?,?,?,'Sorted',?,'APPROVED',?)
                """, UUID.randomUUID(), wine, user("srtreviewer" + likes, likes + "@review.invalid", null, false, true),
                rating, title, likes, timestamp(createdAt));
    }

    private void titledReview(UUID wine, String title, String comment, int index) {
        jdbc.update("""
                INSERT INTO reviews(id,wine_id,user_id,rating,title,comment,likes_count,publication_status,created_at)
                VALUES (?,?,?,4,?,?,0,'APPROVED',?)
                """, UUID.randomUUID(), wine, user("srtblank" + index, index + "@blank.invalid", null, false, true),
                title, comment, timestamp(BASE.plusSeconds(index)));
    }

    private void event(String title, Instant start, Instant createdAt, String city, int attendees) {
        jdbc.update("""
                INSERT INTO events(id,title,event_type,start_date,end_date,organizer_id,status,location_city,
                                   current_attendees,created_at)
                VALUES (?,?,'TASTING',?,?,?,'PUBLISHED',?,?,?)
                """, UUID.randomUUID(), title, timestamp(start), timestamp(start.plusSeconds(3_600)), author, city,
                attendees, timestamp(createdAt));
    }

    private void route(String name, Integer minutes, String category, Instant createdAt) {
        jdbc.update("""
                INSERT INTO wine_routes(id,name,created_by,status,estimated_duration_minutes,difficulty,created_at)
                VALUES (?,?,?,'DRAFT',?,?,?)
                """, UUID.randomUUID(), name, author, minutes, category, timestamp(createdAt));
    }

    private void winery(String name, Integer establishedYear) {
        jdbc.update("INSERT INTO wineries(id,name,is_active,established_year) VALUES (?,?,true,?)",
                UUID.randomUUID(), name, establishedYear);
    }

    private void submission(String wineName, String wineryName, String status, Instant createdAt) {
        jdbc.update("""
                INSERT INTO wine_submissions(id,submitted_by,wine_name,winery_name,status,created_at)
                VALUES (?,?,?,?,?,?)
                """, UUID.randomUUID(), author, wineName, wineryName, status, timestamp(createdAt));
    }

    private static Timestamp timestamp(Instant instant) {
        return Objects.isNull(instant) ? null : Timestamp.from(instant);
    }
}
