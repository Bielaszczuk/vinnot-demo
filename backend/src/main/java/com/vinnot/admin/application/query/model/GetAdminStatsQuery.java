package com.vinnot.admin.application.query.model;

/**
 * The administrative dashboard counters.
 *
 * @param includeMembers whether to count members (total and active); only administrators see them
 */
public record GetAdminStatsQuery(boolean includeMembers) {
}
