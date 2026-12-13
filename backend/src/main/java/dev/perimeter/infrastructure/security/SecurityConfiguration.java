package dev.perimeter.infrastructure.security;

import dev.perimeter.core.entity.ProblemCode;
import dev.perimeter.core.entity.Role;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfiguration {

    private static final String ROLE_PREFIX = "ROLE_";
    private static final String API = "/api/v1/**";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ProblemWriter problems) throws Exception {
        String[] consoleRoles = {Role.OPERATOR.name(), Role.SUPERVISOR.name()};
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/reports/batch").hasRole(Role.INGEST.name())
                        .requestMatchers(HttpMethod.GET, "/api/v1/stats").authenticated()
                        .requestMatchers(API).hasAnyRole(consoleRoles)
                        .anyRequest().permitAll())
                .oauth2ResourceServer(server -> server
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(roleConverter()))
                        .authenticationEntryPoint((request, response, failure) -> problems.write(
                                request, response, ProblemCode.UNAUTHENTICATED, "A valid bearer token is required"))
                        .accessDeniedHandler((request, response, denied) -> problems.write(
                                request, response, ProblemCode.FORBIDDEN, "Your role may not call this endpoint")))
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint((request, response, failure) -> problems.write(
                                request, response, ProblemCode.UNAUTHENTICATED, "A valid bearer token is required"))
                        .accessDeniedHandler((request, response, denied) -> problems.write(
                                request, response, ProblemCode.FORBIDDEN, "Your role may not call this endpoint")));
        return http.build();
    }

    @Bean
    JwtDecoder jwtDecoder(TokenService tokens) {
        return tokens.decoder();
    }

    private static JwtAuthenticationConverter roleConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt ->
                List.of(new SimpleGrantedAuthority(ROLE_PREFIX + jwt.getClaimAsString(TokenService.ROLE_CLAIM))));
        return converter;
    }
}
