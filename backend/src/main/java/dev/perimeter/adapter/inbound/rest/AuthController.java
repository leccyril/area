package dev.perimeter.adapter.inbound.rest;

import dev.perimeter.core.entity.DomainException;
import dev.perimeter.core.entity.ProblemCode;
import dev.perimeter.core.entity.User;
import dev.perimeter.infrastructure.security.TokenService;
import dev.perimeter.infrastructure.security.UserDirectory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private static final String TOKEN_TYPE = "Bearer";

    private final UserDirectory users;
    private final TokenService tokens;

    public AuthController(UserDirectory users, TokenService tokens) {
        this.users = users;
        this.tokens = tokens;
    }

    @PostMapping("/api/v1/auth/login")
    public LoginResponse login(@RequestBody LoginRequest request) {
        User user = users.authenticate(request.username(), request.password())
                .orElseThrow(() -> new DomainException(ProblemCode.UNAUTHENTICATED, "Unknown user or wrong password"));
        return new LoginResponse(tokens.issue(user), TOKEN_TYPE, tokens.ttlSeconds(),
                new UserDto(user.username(), user.role().name()));
    }

    public record LoginRequest(String username, String password) {
    }

    public record LoginResponse(String accessToken, String tokenType, long expiresInSec, UserDto user) {
    }

    public record UserDto(String username, String role) {
    }
}
