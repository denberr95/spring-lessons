package com.personal.springlessons.component.access;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

@Component
public class CustomAccessDeniedHandler implements AccessDeniedHandler {

  private final BearerTokenAccessDeniedHandler bearerTokenAccessDeniedHandler =
      new BearerTokenAccessDeniedHandler();
  private final JsonMapper jsonMapper;

  public CustomAccessDeniedHandler(JsonMapper jsonMapper) {
    this.jsonMapper = jsonMapper;
  }

  /** Answers 403 with the WWW-Authenticate header of RFC 6750 and a JSON body. */
  @Override
  public void handle(HttpServletRequest request, HttpServletResponse response,
      AccessDeniedException accessDeniedException) throws IOException {
    this.bearerTokenAccessDeniedHandler.handle(request, response, accessDeniedException);
    AccessErrorResponseWriter.write(this.jsonMapper, request, response,
        "Access Denied: Invalid grant permission to access to this resource: "
            + request.getRequestURI());
  }
}
