package com.vinnot.marketing.infrastructure.persistence;

import com.vinnot.marketing.application.port.out.AdminRecipients;
import com.vinnot.marketing.application.port.out.ReviewerDirectory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The administrators who approve social posts: active, not locked accounts holding {@code ROLE_ADMIN}, and the email and
 * username of whoever reviewed or edited a post (#489, #556).
 */
@Component
public class JdbcMarketingStaff implements AdminRecipients, ReviewerDirectory {
    private final JdbcTemplate jdbc;

    public JdbcMarketingStaff(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<UUID> admins() {
        return jdbc.queryForList("""
                SELECT DISTINCT u.id FROM users u JOIN user_roles ur ON ur.user_id = u.id JOIN roles r ON r.id = ur.role_id
                WHERE u.active AND NOT u.locked AND r.name = 'ROLE_ADMIN' ORDER BY u.id
                """, UUID.class);
    }

    @Override
    public Map<UUID, Reviewer> reviewersOf(Collection<UUID> accountIds) {
        Map<UUID, Reviewer> reviewers = new HashMap<>();
        if (accountIds.isEmpty()) {
            return reviewers;
        }
        jdbc.query("SELECT id, email, username FROM users WHERE id = ANY(?)",
                row -> { reviewers.put(row.getObject("id", UUID.class),
                        new Reviewer(row.getString("email"), row.getString("username"))); },
                (Object) accountIds.toArray(UUID[]::new));
        return reviewers;
    }
}
