package com.personal.springlessons.component.access;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

@Component
public class CustomAuthenticationEntryPoint implements AuthenticationEntryPoint {

  private final BearerTokenAuthenticationEntryPoint bearerTokenEntryPoint =
      new BearerTokenAuthenticationEntryPoint();
  private final JsonMapper jsonMapper;

  public CustomAuthenticationEntryPoint(JsonMapper jsonMapper) {
    this.jsonMapper = jsonMapper;
  }

  /** Answers 401 with the WWW-Authenticate header of RFC 6750 and a JSON body. */
  @Override
  public void commence(HttpServletRequest request, HttpServletResponse response,
      AuthenticationException authException) throws IOException {
    this.bearerTokenEntryPoint.commence(request, response, authException);
    AccessErrorResponseWriter.write(this.jsonMapper, request, response,
        "Unauthorized: Authentication token was either missing or invalid.");
  }
}
