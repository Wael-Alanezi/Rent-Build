package com.rentbuild.security;

import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;

public record CurrentUser(Long id, String email, String name, Role role) {

    public static CurrentUser from(User user) {
        return new CurrentUser(user.getId(), user.getEmail(), user.getName(), user.getRole());
    }

    public boolean is(Role expected) {
        return role == expected;
    }
}
