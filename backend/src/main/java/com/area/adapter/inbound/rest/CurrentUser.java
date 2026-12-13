package com.area.adapter.inbound.rest;

import com.area.core.entity.User;
import com.area.infrastructure.security.TokenService;
import org.springframework.security.oauth2.jwt.Jwt;

final class CurrentUser {

    private CurrentUser() {
    }

    static User of(Jwt jwt) {
        return TokenService.toUser(jwt);
    }
}
