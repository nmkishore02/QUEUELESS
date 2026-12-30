package com.queueless.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.Base64;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.queueless.entity.Role;
import com.queueless.entity.User;

/** Plain unit test: JwtService needs no Spring context and no database. */
class JwtServiceTest {

    private static final String SECRET = base64Key((byte) 1);
    private static final String OTHER_SECRET = base64Key((byte) 2);

    private static String base64Key(byte fill) {
        byte[] bytes = new byte[48];
        java.util.Arrays.fill(bytes, fill);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static User userWithId(long id, Role role) throws Exception {
        User user = new User("Test User", "test@queueless.local", null, "hash", role);
        Field idField = User.class.getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(user, id);
        return user;
    }

    @Test
    void tokenRoundTripKeepsIdEmailAndRole() throws Exception {
        JwtService service = new JwtService(SECRET, 60);

        Optional<AuthenticatedUser> parsed = service.parse(service.generateToken(userWithId(42L, Role.ADMIN)));

        assertTrue(parsed.isPresent());
        assertEquals(42L, parsed.get().id());
        assertEquals("test@queueless.local", parsed.get().email());
        assertEquals(Role.ADMIN, parsed.get().role());
        assertEquals(3600, service.getExpirySeconds());
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        JwtService alreadyExpired = new JwtService(SECRET, -1);

        assertTrue(alreadyExpired.parse(alreadyExpired.generateToken(userWithId(1L, Role.CUSTOMER))).isEmpty());
    }

    @Test
    void rejectsTokenSignedWithAnotherKey() throws Exception {
        String forged = new JwtService(OTHER_SECRET, 60).generateToken(userWithId(1L, Role.ADMIN));

        assertTrue(new JwtService(SECRET, 60).parse(forged).isEmpty());
    }

    @Test
    void rejectsTamperedAndMalformedTokens() throws Exception {
        JwtService service = new JwtService(SECRET, 60);
        String token = service.generateToken(userWithId(1L, Role.CUSTOMER));
        String[] parts = token.split("\\.");
        // Swap in a payload claiming to be an admin; the signature no longer matches.
        String fakePayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"1\",\"email\":\"x@y.z\",\"role\":\"ADMIN\"}".getBytes());

        assertTrue(service.parse(parts[0] + "." + fakePayload + "." + parts[2]).isEmpty());
        assertTrue(service.parse("not-a-token").isEmpty());
        assertTrue(service.parse("").isEmpty());
    }

    @Test
    void refusesToStartWithoutSecret() {
        assertThrows(IllegalStateException.class, () -> new JwtService("", 60));
    }
}
