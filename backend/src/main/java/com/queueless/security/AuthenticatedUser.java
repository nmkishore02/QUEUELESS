package com.queueless.security;

import com.queueless.entity.Role;

/**
 * The logged-in user as read from a verified JWT. Controllers receive it with
 * @AuthenticationPrincipal, so they know who is calling without a database hit.
 */
public record AuthenticatedUser(Long id, String email, Role role) {
}
