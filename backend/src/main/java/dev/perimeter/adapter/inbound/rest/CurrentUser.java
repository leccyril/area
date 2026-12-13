package dev.perimeter.adapter.inbound.rest;

import dev.perimeter.core.entity.User;
import dev.perimeter.infrastructure.security.TokenService;
import org.springframework.security.oauth2.jwt.Jwt;

final class CurrentUser {

    private CurrentUser() {
    }

    static User of(Jwt jwt) {
        return TokenService.toUser(jwt);
    }
}
