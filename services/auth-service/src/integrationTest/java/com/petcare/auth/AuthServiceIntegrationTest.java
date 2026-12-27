package com.petcare.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.petcare.test.PostgresTestConfiguration;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.UriComponentsBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class AuthServiceIntegrationTest {

  private static final String REDIRECT_URI = "http://localhost:3000/callback";

  @Autowired private MockMvc mvc;
  @Autowired private JwtDecoder jwtDecoder;

  @Test
  void issuesServiceTokens() throws Exception {
    var response =
        mvc.perform(
                post("/oauth2/token")
                    .with(httpBasic("visits-service", "visits-local"))
                    .param("grant_type", "client_credentials")
                    .param("scope", "vets.read"))
            .andExpect(status().isOk())
            .andReturn();

    var token = jwtDecoder.decode(accessToken(response.getResponse().getContentAsString()));
    assertThat(token.getAudience()).containsExactly("petcare-api");
    assertThat(token.getClaimAsStringList("scope")).containsExactly("vets.read");
  }

  @Test
  void signsUsersInWithAuthorizationCodeAndPkce() throws Exception {
    var verifier = "a-code-verifier-that-is-at-least-43-characters-long";
    var session = login();

    var redirect =
        mvc.perform(
                get("/oauth2/authorize")
                    .cookie(session)
                    .accept(MediaType.TEXT_HTML)
                    .queryParam("response_type", "code")
                    .queryParam("client_id", "petcare-web")
                    .queryParam("redirect_uri", REDIRECT_URI)
                    .queryParam("scope", "openid profile")
                    .queryParam("code_challenge", sha256(verifier))
                    .queryParam("code_challenge_method", "S256"))
            .andExpect(status().is3xxRedirection())
            .andReturn()
            .getResponse()
            .getRedirectedUrl();
    assertThat(redirect).startsWith(REDIRECT_URI);
    var code =
        UriComponentsBuilder.fromUriString(redirect).build().getQueryParams().getFirst("code");

    var response =
        mvc.perform(
                post("/oauth2/token")
                    .param("grant_type", "authorization_code")
                    .param("client_id", "petcare-web")
                    .param("redirect_uri", REDIRECT_URI)
                    .param("code", code)
                    .param("code_verifier", verifier))
            .andExpect(status().isOk())
            .andReturn();

    var token = jwtDecoder.decode(accessToken(response.getResponse().getContentAsString()));
    assertThat(token.getSubject()).isEqualTo("admin");
    assertThat(token.getClaimAsStringList("roles")).containsExactlyInAnyOrder("USER", "ADMIN");
  }

  @Test
  void publishesDiscoveryDocument() throws Exception {
    mvc.perform(get("/.well-known/openid-configuration"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.issuer").value("http://localhost:8084"));
  }

  private Cookie login() throws Exception {
    return mvc.perform(
            post("/login").with(csrf()).param("username", "admin").param("password", "admin-local"))
        .andExpect(status().is3xxRedirection())
        .andReturn()
        .getResponse()
        .getCookie("SESSION");
  }

  private static String accessToken(String json) {
    return JsonPath.read(json, "$.access_token");
  }

  private static String sha256(String value) throws Exception {
    var digest =
        MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII));
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
  }
}
