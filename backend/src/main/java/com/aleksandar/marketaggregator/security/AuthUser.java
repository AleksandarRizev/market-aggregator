package com.aleksandar.marketaggregator.security;

import com.aleksandar.marketaggregator.model.Role;

public record AuthUser(Long id, String email, Role role) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
