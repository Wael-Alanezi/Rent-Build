package com.rentbuild.dto;

import java.time.OffsetDateTime;

import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;

public record UserResponse(Long id, String name, String email, String phone, Role role, boolean active,
                           OffsetDateTime createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getPhone(), user.getRole(),
                user.isActive(), Times.riyadh(user.getCreatedAt()));
    }
}
