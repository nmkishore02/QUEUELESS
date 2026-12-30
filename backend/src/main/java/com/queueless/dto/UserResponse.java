package com.queueless.dto;

import com.queueless.entity.Role;
import com.queueless.entity.User;

/** What the API reveals about a user. The password hash is never included. */
public record UserResponse(Long id, String fullName, String email, String phone, Role role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(), user.getRole());
    }
}
