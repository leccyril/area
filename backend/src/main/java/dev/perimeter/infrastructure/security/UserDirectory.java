package dev.perimeter.infrastructure.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.perimeter.core.entity.Role;
import dev.perimeter.core.entity.User;
import dev.perimeter.infrastructure.properties.AppProperties;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class UserDirectory {

    private static final String UNKNOWN_USER_HASH_INPUT = "unknown-user-timing-equaliser";

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final Map<String, Account> accounts = new HashMap<>();
    private final String decoyHash = encoder.encode(UNKNOWN_USER_HASH_INPUT);

    public UserDirectory(AppProperties properties, ObjectMapper mapper) throws IOException {
        if (properties.usersFile() == null || properties.usersFile().isBlank()) {
            throw new IllegalStateException("USERS_FILE is not set: mount the users file and point USERS_FILE at it");
        }
        JsonNode users = mapper.readTree(Files.readAllBytes(Path.of(properties.usersFile())));
        for (JsonNode user : users) {
            String username = user.get("username").asText();
            Role role = Role.valueOf(user.get("role").asText());
            accounts.put(username, new Account(new User(username, role), encoder.encode(user.get("password").asText())));
        }
    }

    public Optional<User> authenticate(String username, String password) {
        Account account = username == null ? null : accounts.get(username);
        String hash = account == null ? decoyHash : account.passwordHash();
        boolean matches = encoder.matches(password == null ? "" : password, hash);
        return account != null && matches ? Optional.of(account.user()) : Optional.empty();
    }

    public int size() {
        return accounts.size();
    }

    private record Account(User user, String passwordHash) {
    }
}
