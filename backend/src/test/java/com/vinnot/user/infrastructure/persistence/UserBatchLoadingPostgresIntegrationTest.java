package com.vinnot.user.infrastructure.persistence;

import com.vinnot.user.application.port.out.UserRepositoryPort;
import com.vinnot.user.domain.valueobject.Role;
import com.vinnot.user.domain.model.User;
import com.vinnot.user.infrastructure.persistence.adapter.AccountDeletionIntegrity;
import com.vinnot.user.infrastructure.persistence.adapter.UserPersistenceAdapter;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Loading the authors of a page of reviews must not issue one roles query per user (S7). */
@DataJpaTest(properties = {
        "spring.flyway.enabled=true", "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.open-in-view=false", "spring.jpa.properties.hibernate.generate_statistics=true"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(UserPersistenceAdapter.class)
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class UserBatchLoadingPostgresIntegrationTest {
    private static final int PAGE_SIZE = 20;

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepositoryPort users;
    @Autowired EntityManager entityManager;
    @Autowired EntityManagerFactory entityManagerFactory;
    @MockitoBean AccountDeletionIntegrity deletionIntegrity;

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void loadsAPageOfUsersWithTheirRolesInAFixedNumberOfQueries() {
        List<UUID> ids = new ArrayList<>();
        for (int index = 0; index < PAGE_SIZE; index++) {
            ids.add(insert("reviewer" + index, index % 5 == 0 ? Set.of("ROLE_USER", "ROLE_MODERATOR") : Set.of("ROLE_USER")));
        }
        UUID admin = insert("administrator", Set.of("ROLE_ADMIN"));
        ids.add(admin);
        entityManager.clear();
        var stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.clear();

        Map<UUID, User> loaded = users.findAllByIds(ids).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        // One query for the users, one for their roles, one for those roles' permissions.
        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(3);
        assertThat(loaded).hasSize(PAGE_SIZE + 1);
        assertThat(loaded.get(ids.get(0)).getRoles()).containsExactlyInAnyOrder(Role.USER, Role.MODERATOR);
        assertThat(loaded.get(ids.get(1)).getRoles()).containsExactly(Role.USER);
        assertThat(loaded.get(ids.get(1)).getUsername()).isEqualTo("reviewer1");
        assertThat(loaded.get(admin).getRoles()).containsExactly(Role.ADMIN);
    }

    @Test
    void stillLoadsASingleUserWithItsRoles() {
        UUID moderator = insert("single.moderator", Set.of("ROLE_MODERATOR"));
        entityManager.clear();

        assertThat(users.findById(moderator)).get()
                .satisfies(user -> assertThat(user.getRoles()).containsExactly(Role.MODERATOR));
        assertThat(users.findAllByIds(List.of())).isEmpty();
    }

    private UUID insert(String username, Set<String> roles) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users(id,username,email,password,first_name,last_name)
                VALUES (?,?,?,'unused-fixture-hash','Test','Reviewer')
                """, id, username, username + "@example.invalid");
        for (String role : roles) {
            jdbc.update("INSERT INTO user_roles(user_id, role_id) SELECT ?, id FROM roles WHERE name = ?", id, role);
        }
        return id;
    }
}
