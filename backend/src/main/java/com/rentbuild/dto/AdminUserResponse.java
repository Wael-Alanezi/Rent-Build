package com.rentbuild.dto;

import java.time.OffsetDateTime;

import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;

public record AdminUserResponse(Long id, String name, String email, String phone, Role role, boolean active,
                                boolean demoProtected, OffsetDateTime createdAt) {

    public static AdminUserResponse from(User user) {
        return new AdminUserResponse(user.getId(), user.getName(), user.getEmail(), user.getPhone(), user.getRole(),
                user.isActive(), user.isDemoProtected(), Times.riyadh(user.getCreatedAt()));
    }
}
