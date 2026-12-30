package com.queueless.auth;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.queueless.entity.Role;
import com.queueless.entity.User;
import com.queueless.repository.UserRepository;
import com.queueless.security.JwtService;

/**
 * API-level tests: the full application (security filters, validation,
 * controllers, services, MySQL) driven through MockMvc, which sends requests
 * without opening a network port. @Transactional rolls every test back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthApiTest {

    private static final String PASSWORD = "Passw0rd1";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Value("${queueless.jwt.secret}") private String jwtSecret;

    private String email;

    @BeforeEach
    void setUp() {
        email = "user-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";
    }

    // ---------- helpers ----------

    private String registerBody(String fullName, String emailValue, String phone, String password) {
        return """
                {"fullName": %s, "email": %s, "phone": %s, "password": %s}
                """.formatted(quote(fullName), quote(emailValue), quote(phone), quote(password));
    }

    private String quote(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    private ResultActions register(String body) throws Exception {
        return mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions login(String emailValue, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(emailValue, password)));
    }

    private String registerAndLogin() throws Exception {
        register(registerBody("Asha Rao", email, "9876543210", PASSWORD)).andExpect(status().isCreated());
        String json = login(email, PASSWORD).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.token");
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    // ---------- registration ----------

    @Test
    void registerCreatesCustomerAndReturns201WithoutPassword() throws Exception {
        register(registerBody("Asha Rao", email, "9876543210", PASSWORD))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.fullName", is("Asha Rao")))
                .andExpect(jsonPath("$.email", is(email)))
                .andExpect(jsonPath("$.role", is("CUSTOMER")))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        User stored = userRepository.findByEmail(email).orElseThrow();
        assertNotEquals(PASSWORD, stored.getPasswordHash(), "password must not be stored in plain text");
        assertTrue(passwordEncoder.matches(PASSWORD, stored.getPasswordHash()));
    }

    @Test
    void registerIgnoresRoleSentByClient() throws Exception {
        String body = """
                {"fullName": "Sneaky", "email": "%s", "password": "%s", "role": "ADMIN"}
                """.formatted(email, PASSWORD);

        register(body).andExpect(status().isCreated()).andExpect(jsonPath("$.role", is("CUSTOMER")));
    }

    @Test
    void registerAcceptsMissingPhone() throws Exception {
        register(registerBody("Asha Rao", email, null, PASSWORD)).andExpect(status().isCreated());
    }

    @Test
    void registerWithExistingEmailReturns409EvenInDifferentCase() throws Exception {
        register(registerBody("Asha Rao", email, null, PASSWORD)).andExpect(status().isCreated());

        register(registerBody("Someone Else", email.toUpperCase(), null, PASSWORD))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.message", is("An account with this email already exists")))
                .andExpect(jsonPath("$.path", is("/api/auth/register")));
    }

    @Test
    void registerWithInvalidFieldsReturns400WithFieldErrors() throws Exception {
        register(registerBody("A", "not-an-email", "12345", "short"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", is("Validation failed")))
                .andExpect(jsonPath("$.fieldErrors.fullName", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.email", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.phone", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.password", notNullValue()));
    }

    @Test
    void registerWithEmptyBodyFieldsReturns400() throws Exception {
        register("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.fullName", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.email", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.password", notNullValue()));
    }

    @Test
    void registerWithPasswordWithoutDigitReturns400() throws Exception {
        register(registerBody("Asha Rao", email, null, "onlyletters"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password",
                        is("Password must contain at least one letter and one digit")));
    }

    @Test
    void registerWithMalformedJsonReturns400() throws Exception {
        register("{ this is not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("Request body is missing or is not valid JSON")));
    }

    // ---------- login ----------

    @Test
    void loginReturns200WithTokenAndUser() throws Exception {
        register(registerBody("Asha Rao", email, null, PASSWORD)).andExpect(status().isCreated());

        login(email, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andExpect(jsonPath("$.tokenType", is("Bearer")))
                .andExpect(jsonPath("$.expiresIn", is(3600)))
                .andExpect(jsonPath("$.user.email", is(email)))
                .andExpect(jsonPath("$.user.role", is("CUSTOMER")));
    }

    @Test
    void loginIsCaseInsensitiveOnEmail() throws Exception {
        register(registerBody("Asha Rao", email, null, PASSWORD)).andExpect(status().isCreated());

        login(email.toUpperCase(), PASSWORD).andExpect(status().isOk());
    }

    @Test
    void loginWithWrongPasswordReturns401() throws Exception {
        register(registerBody("Asha Rao", email, null, PASSWORD)).andExpect(status().isCreated());

        login(email, "WrongPass1")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", is("Invalid email or password")))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void loginWithUnknownEmailReturnsSame401Message() throws Exception {
        login("nobody-" + email, PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", is("Invalid email or password")));
    }

    @Test
    void loginWithBlankFieldsReturns400() throws Exception {
        login("", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.password", notNullValue()));
    }

    // ---------- protected routes ----------

    @Test
    void meWithValidTokenReturnsProfile() throws Exception {
        String token = registerAndLogin();

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email", is(email)))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void meWithoutTokenReturns401InApiErrorShape() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.error", is("Unauthorized")))
                .andExpect(jsonPath("$.path", is("/api/auth/me")));
    }

    @Test
    void meWithGarbageTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer("abc.def.ghi")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meWithExpiredTokenReturns401() throws Exception {
        register(registerBody("Asha Rao", email, null, PASSWORD)).andExpect(status().isCreated());
        User user = userRepository.findByEmail(email).orElseThrow();
        String expired = new JwtService(jwtSecret, -1).generateToken(user);

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(expired)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerOnAdminRouteReturns403() throws Exception {
        String token = registerAndLogin();

        mockMvc.perform(get("/api/admin/tokens").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.path", is("/api/admin/tokens")));
    }

    @Test
    void anonymousOnAdminRouteReturns401() throws Exception {
        mockMvc.perform(get("/api/admin/tokens")).andExpect(status().isUnauthorized());
    }

    @Test
    void adminPassesTheAdminRouteSecurityCheck() throws Exception {
        userRepository.saveAndFlush(new User("Test Admin", email, null, passwordEncoder.encode(PASSWORD), Role.ADMIN));
        String json = login(email, PASSWORD).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(json, "$.token");

        // No admin endpoints exist until Module 4, so anything except 401/403
        // proves the security layer let the admin through.
        mockMvc.perform(get("/api/admin/tokens").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().is(not(401)))
                .andExpect(status().is(not(403)));
    }
}
