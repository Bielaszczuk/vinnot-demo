package com.vinnot.marketing.infrastructure.web.dto;

/**
 * Body of {@code POST /admin/social-posts/{id}/reject}, optional: a {@code RejectReason} code in {@code reason} and, for
 * {@code OTHER}, an optional {@code detail} of up to 500 characters (#556). A reason that is not a code is what clients
 * before #556 sent and is kept as {@code OTHER} with that text as its detail.
 */
public record RejectSocialPostRequest(String reason, String detail) { }
