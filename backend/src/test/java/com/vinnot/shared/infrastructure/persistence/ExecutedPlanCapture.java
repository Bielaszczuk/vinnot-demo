package com.vinnot.shared.infrastructure.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Captures the plans PostgreSQL actually executed for the statements a repository call ran, with their real
 * parameters, through {@code auto_explain}. The container must preload it without setting
 * {@code auto_explain.log_min_duration} on the command line, which would override {@code ALTER SYSTEM}. Plans are
 * read back from the server log between two markers, so no SQL has to be rebuilt in the test.
 */
public final class ExecutedPlanCapture {

    /** One executed statement: its query text and the shared buffers its top plan node touched. */
    public record ExecutedPlan(String text, long sharedBuffers) {
    }

    private static final Pattern TOP_BUFFERS = Pattern.compile("Buffers: shared((?: hit=\\d+)?(?: read=\\d+)?)");
    private static final Pattern COUNT = Pattern.compile("(?:hit|read)=(\\d+)");
    private static final int MAX_ATTEMPTS = 5;
    private static final long RELOAD_PAUSE_MILLIS = 300;
    private static final int LOG_READS = 50;
    private static final long LOG_READ_PAUSE_MILLIS = 100;

    private final JdbcTemplate jdbcTemplate;
    private final PostgreSQLContainer postgres;

    public ExecutedPlanCapture(JdbcTemplate jdbcTemplate, PostgreSQLContainer postgres) {
        this.jdbcTemplate = jdbcTemplate;
        this.postgres = postgres;
    }

    /**
     * Runs the action with every statement explained, and returns the plans of the statements that read wines or
     * wineries. {@code pg_reload_conf()} is asynchronous: on a slow machine the pooled connection that runs the action
     * may not have applied the setting yet, and nothing is explained. The action is then run again, with a longer
     * pause, a bounded number of times; every action measured here is a read, so running it again changes nothing.
     */
    public List<ExecutedPlan> capture(Runnable action) {
        return capture(action, 1);
    }

    /**
     * Like {@link #capture(Runnable)}, for an action known to run at least {@code expectedPlans} statements: a
     * capture with fewer plans means the setting reached the connection only part way through, and is run again.
     */
    public List<ExecutedPlan> capture(Runnable action, int expectedPlans) {
        List<ExecutedPlan> plans = List.of();
        for (int attempt = 1; attempt <= MAX_ATTEMPTS && plans.size() < expectedPlans; attempt++) {
            plans = captureOnce(action, RELOAD_PAUSE_MILLIS * attempt);
        }
        return plans;
    }

    private List<ExecutedPlan> captureOnce(Runnable action, long pauseMillis) {
        String marker = UUID.randomUUID().toString();
        reload(0, pauseMillis);
        log("plan-capture-start-" + marker);
        try {
            action.run();
        } finally {
            reload(-1, RELOAD_PAUSE_MILLIS);
            log("plan-capture-end-" + marker);
        }
        String logs = logsWith("plan-capture-end-" + marker);
        int start = logs.indexOf("plan-capture-start-" + marker);
        int end = logs.indexOf("plan-capture-end-" + marker);
        return parse(logs.substring(start, end));
    }

    /** The container's log reaches the test with a delay, so it is read again until the end marker has arrived. */
    private String logsWith(String endMarker) {
        String logs = postgres.getLogs();
        for (int read = 1; read < LOG_READS && !logs.contains(endMarker); read++) {
            pause(LOG_READ_PAUSE_MILLIS);
            logs = postgres.getLogs();
        }
        if (!logs.contains(endMarker)) {
            throw new IllegalStateException("The PostgreSQL log never showed " + endMarker);
        }
        return logs;
    }

    /** Backends apply a reloaded setting before their next command; the pause lets idle pool connections do so. */
    private void reload(int minDuration, long pauseMillis) {
        jdbcTemplate.execute("ALTER SYSTEM SET auto_explain.log_min_duration = " + minDuration);
        jdbcTemplate.execute("SELECT pg_reload_conf()");
        pause(pauseMillis);
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        }
    }

    private void log(String message) {
        jdbcTemplate.execute("DO $$ BEGIN RAISE LOG '" + message + "'; END $$");
    }

    private static List<ExecutedPlan> parse(String section) {
        List<ExecutedPlan> plans = new ArrayList<>();
        for (String entry : section.split("duration: ")) {
            int queryText = entry.indexOf("Query Text:");
            if (queryText < 0) {
                continue;
            }
            String text = entry.substring(queryText);
            if (!text.contains("wine") || text.contains("auto_explain") || text.contains("RAISE LOG")) {
                continue;
            }
            Matcher buffers = TOP_BUFFERS.matcher(text);
            long shared = 0;
            if (buffers.find()) {
                Matcher count = COUNT.matcher(buffers.group(1));
                while (count.find()) {
                    shared += Long.parseLong(count.group(1));
                }
            }
            plans.add(new ExecutedPlan(text, shared));
        }
        return plans;
    }
}
