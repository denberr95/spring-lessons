package com.personal.springlessons.component.access;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class CustomAuthenticationEntryPointTest {

  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  private final CustomAuthenticationEntryPoint entryPoint =
      new CustomAuthenticationEntryPoint(this.jsonMapper);

  @Test
  void givenMissingToken_whenCommence_thenRespondUnauthorizedWithChallengeAndJsonBody()
      throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/spring-app/books/upload");
    MockHttpServletResponse response = new MockHttpServletResponse();

    this.entryPoint.commence(request, response,
        new InsufficientAuthenticationException("Full authentication is required"));

    assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
    // Without sendError the request is not forwarded to the error page.
    assertThat(response.getErrorMessage()).isNull();
    assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Bearer");
    assertThat(MediaType.parseMediaType(response.getContentType()))
        .satisfies(type -> assertThat(type.isCompatibleWith(MediaType.APPLICATION_JSON)).isTrue());
    JsonNode body = this.jsonMapper.readTree(response.getContentAsString());
    assertThat(body.get("category").asString()).isEqualTo("Books");
    assertThat(body.get("message").asString())
        .isEqualTo("Unauthorized: Authentication token was either missing or invalid.");
    assertThat(body.has("timestamp")).isTrue();
  }

  @Test
  void givenInvalidToken_whenCommence_thenChallengeNamesTheInvalidToken() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/spring-app/items");
    MockHttpServletResponse response = new MockHttpServletResponse();

    this.entryPoint.commence(request, response, new InvalidBearerTokenException("Jwt expired"));

    assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
    assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE))
        .contains("error=\"invalid_token\"");
    assertThat(this.jsonMapper.readTree(response.getContentAsString()).get("category").asString())
        .isEqualTo("Items");
  }
}
