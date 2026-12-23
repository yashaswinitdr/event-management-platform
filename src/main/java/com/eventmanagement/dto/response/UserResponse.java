package com.eventmanagement.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import com.eventmanagement.entity.User;

import java.time.LocalDateTime;

/** A user as admins see it. Lists its fields one by one, so the password hash can never slip in. */
public record UserResponse(
        Long id,
        String email,
        String firstName,
        String lastName,
        User.Role role,
        @Schema(nullable = true) LocalDateTime createdAt
) {
    public static UserResponse of(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName(),
                user.getRole(), user.getCreatedAt());
    }
}
