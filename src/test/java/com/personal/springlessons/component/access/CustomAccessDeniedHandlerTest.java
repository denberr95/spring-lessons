package com.personal.springlessons.component.access;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class CustomAccessDeniedHandlerTest {

  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  private final CustomAccessDeniedHandler handler = new CustomAccessDeniedHandler(this.jsonMapper);

  @Test
  void givenAccessDeniedException_whenHandle_thenRespondForbiddenWithChallengeAndJsonBody()
      throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/spring-app/books");
    MockHttpServletResponse response = new MockHttpServletResponse();

    this.handler.handle(request, response, new AccessDeniedException("Access denied"));

    assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_FORBIDDEN);
    // Without sendError the request is not forwarded to the error page.
    assertThat(response.getErrorMessage()).isNull();
    assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Bearer");
    assertThat(MediaType.parseMediaType(response.getContentType()))
        .satisfies(type -> assertThat(type.isCompatibleWith(MediaType.APPLICATION_JSON)).isTrue());
    JsonNode body = this.jsonMapper.readTree(response.getContentAsString());
    assertThat(body.get("category").asString()).isEqualTo("Books");
    assertThat(body.get("message").asString()).isEqualTo(
        "Access Denied: Invalid grant permission to access to this resource: /spring-app/books");
  }
}
