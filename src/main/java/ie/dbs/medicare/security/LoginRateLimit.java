package ie.dbs.medicare.security;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
class LoginRateLimit {
    private static final int ATTEMPTS_PER_WINDOW = 12;
    private static final int MAX_SOURCES = 2000;
    private static final Duration WINDOW = Duration.ofMinutes(2);
    private final Map<String, LoginAttempts> sources = new HashMap<>();

    synchronized boolean allowAttempt(String source) {
        Instant now = Instant.now();
        sources.values().removeIf(attempts -> !attempts.expiresAt().isAfter(now));
        LoginAttempts attempts = sources.get(source);
        if (attempts == null) {
            if (sources.size() >= MAX_SOURCES) {
                return false;
            }
            sources.put(source, new LoginAttempts(1, now.plus(WINDOW)));
            return true;
        }
        if (attempts.count() >= ATTEMPTS_PER_WINDOW) {
            return false;
        }
        sources.put(source, new LoginAttempts(attempts.count() + 1, attempts.expiresAt()));
        return true;
    }

    private record LoginAttempts(int count, Instant expiresAt) {
    }
}
