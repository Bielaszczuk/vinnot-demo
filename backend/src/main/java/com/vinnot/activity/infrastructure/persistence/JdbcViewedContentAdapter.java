package com.vinnot.activity.infrastructure.persistence;

import com.vinnot.activity.application.port.out.ViewedContentPort;
import com.vinnot.activity.domain.model.ContentKind;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Checks the viewed content by primary key in the table of its kind. */
@Component
public class JdbcViewedContentAdapter implements ViewedContentPort {
    private final JdbcTemplate jdbc;

    public JdbcViewedContentAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean exists(ContentKind kind, UUID id) {
        String table = switch (kind) {
            case WINE -> "wines";
            case ROUTE -> "wine_routes";
            case EVENT -> "events";
            case WINERY -> "wineries";
        };
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM " + table + " WHERE id = ?)", Boolean.class, id));
    }
}
