package com.area.adapter.inbound.rest;

import com.area.adapter.inbound.rest.contract.LoginRequestDto;
import com.area.adapter.inbound.rest.contract.LoginResponseDto;
import com.area.adapter.inbound.rest.contract.LoginUserDto;
import com.area.core.entity.DomainException;
import com.area.core.entity.ErrorCode;
import com.area.core.entity.User;
import com.area.infrastructure.security.TokenService;
import com.area.infrastructure.security.UserDirectory;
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
    public LoginResponseDto login(@RequestBody LoginRequestDto request) {
        User user = users.authenticate(request.getUsername(), request.getPassword())
                .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED, "Unknown user or wrong password"));
        return new LoginResponseDto(tokens.issue(user), TOKEN_TYPE, tokens.ttlSeconds(),
                new LoginUserDto(user.username(), LoginUserDto.RoleEnum.fromValue(user.role().name())));
    }
}
