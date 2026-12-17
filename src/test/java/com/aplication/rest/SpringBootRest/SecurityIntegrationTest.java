package com.aplication.rest.SpringBootRest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end security tests: real Spring context, real JWT signing and
 * verification, H2 in-memory database.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    private JsonNode requestToken(String username, String password) throws Exception {
        String body = mvc.perform(post("/token")
                        .param("grantType", "password")
                        .param("username", username)
                        .param("password", password)
                        .param("withRefreshToken", "true"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).path("data");
    }

    @Test
    @DisplayName("POST /token returns an access token and a refresh token for valid credentials")
    void issuesTokens() throws Exception {
        JsonNode tokens = requestToken("user3", "1234");

        assertThat(tokens.path("accessToken").asText()).isNotBlank();
        assertThat(tokens.path("refreshToken").asText()).isNotBlank();
    }

    @Test
    @DisplayName("POST /token rejects a wrong password")
    void rejectsWrongPassword() throws Exception {
        mvc.perform(post("/token")
                        .param("grantType", "password")
                        .param("username", "user3")
                        .param("password", "wrong-password"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Protected endpoints return 401 without a token")
    void requiresToken() throws Exception {
        mvc.perform(get("/api/maker/getAll"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Protected endpoints return 401 with a tampered token")
    void rejectsTamperedToken() throws Exception {
        String token = requestToken("user", "1234").path("accessToken").asText();
        String tampered = token.substring(0, token.length() - 4) + "abcd";

        mvc.perform(get("/api/maker/getAll").header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("A USER token can read makers")
    void userCanRead() throws Exception {
        String token = requestToken("user", "1234").path("accessToken").asText();

        mvc.perform(get("/api/maker/getAll").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("A USER token cannot create makers (ADMIN scope required)")
    void userCannotWrite() throws Exception {
        String token = requestToken("user", "1234").path("accessToken").asText();

        mvc.perform(post("/api/maker/save")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test maker\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("A refresh token can be exchanged for a new access token")
    void refreshTokenFlow() throws Exception {
        String refreshToken = requestToken("user3", "1234").path("refreshToken").asText();

        mvc.perform(post("/token")
                        .param("grantType", "refreshToken")
                        .param("refreshToken", refreshToken)
                        .param("withRefreshToken", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());
    }
}
