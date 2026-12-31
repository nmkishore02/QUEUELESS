package com.queueless.regression;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.queueless.entity.Role;
import com.queueless.entity.User;
import com.queueless.repository.TokenRepository;
import com.queueless.repository.UserRepository;
import com.queueless.security.JwtService;

/**
 * One test per defect found during manual and exploratory testing
 * (docs/manual-testing/BUG_REPORTS.md). Each failed before its fix, and stays
 * here so the defect cannot quietly return: that is what a regression test is.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BugFixRegressionTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private TokenRepository tokenRepository;
    @Autowired private JwtService jwtService;

    private String email;

    @BeforeEach
    void setUp() {
        email = "bug-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";
    }

    private ResultActions register(String json) throws Exception {
        return mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .characterEncoding(StandardCharsets.UTF_8).content(json));
    }

    private String customerAuth() {
        User user = userRepository.saveAndFlush(new User("Bug Tester", email, null, "hash", Role.CUSTOMER));
        return "Bearer " + jwtService.generateToken(user);
    }

    @Test
    void bug001_passwordOver72BytesIsRejectedWith400NotServerError() throws Exception {
        String password = "Aa1" + "é".repeat(40);   // 43 characters but 83 bytes
        assertEquals(43, password.length());

        register("{\"fullName\": \"Asha Rao\", \"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password", notNullValue()));
    }

    @Test
    void bug001_passwordOfExactly72BytesIsAccepted() throws Exception {
        String password = "Aa1" + "é".repeat(34) + "x";   // 3 + 68 + 1 = 72 bytes

        register("{\"fullName\": \"Asha Rao\", \"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password)))
                .andExpect(status().isOk());
    }

    @Test
    void bug002_nameThatIsOneCharacterAfterTrimmingIsRejected() throws Exception {
        register("{\"fullName\": \"A \", \"email\": \"%s\", \"password\": \"Passw0rd1\"}".formatted(email))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.fullName", is("Full name must be 2 to 100 characters")));
    }

    @Test
    void bug003_emailWithSurroundingSpacesIsTrimmedAndAccepted() throws Exception {
        register("{\"fullName\": \"Asha Rao\", \"email\": \"  %s  \", \"password\": \"Passw0rd1\"}".formatted(email))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email", is(email)));
    }

    @Test
    void bug004_emptyPhoneIsTreatedAsNotProvided() throws Exception {
        register("{\"fullName\": \"Asha Rao\", \"email\": \"%s\", \"phone\": \"\", \"password\": \"Passw0rd1\"}"
                .formatted(email))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.phone").doesNotExist());
    }

    @Test
    void bug005_emailWithoutDotInDomainIsRejected() throws Exception {
        register("{\"fullName\": \"Asha Rao\", \"email\": \"someone@localhost\", \"password\": \"Passw0rd1\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email", is("Email must be a valid email address")));
    }

    @Test
    void bug006_decimalServiceIdIsRejectedAndNoTokenIsCreated() throws Exception {
        String auth = customerAuth();
        long before = tokenRepository.count();

        mockMvc.perform(post("/api/tokens").header(HttpHeaders.AUTHORIZATION, auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"serviceId\": 2.5}"))
                .andExpect(status().isBadRequest());

        assertEquals(before, tokenRepository.count());
    }

    @Test
    void bug007_wrongTypeInUrlNamesTheOffendingParameter() throws Exception {
        String auth = customerAuth();

        mockMvc.perform(get("/api/tokens/abc").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("Invalid value for 'id'")));
    }
}
