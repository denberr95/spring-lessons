package com.personal.springlessons.component.access;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.personal.springlessons.model.dto.response.GenericErrorResponseDTO;
import com.personal.springlessons.util.Methods;

import org.springframework.http.MediaType;

import tools.jackson.databind.json.JsonMapper;

/**
 * Writes the body of the 401 and 403 responses, in the format of the other errors. The handlers
 * write it themselves instead of calling {@code response.sendError}: that forwards the request to
 * the error page, which reads the body of a multipart request again, fails and answers 500.
 */
final class AccessErrorResponseWriter {

  private AccessErrorResponseWriter() {}

  static void write(JsonMapper jsonMapper, HttpServletRequest request, HttpServletResponse response,
      String message) throws IOException {
    GenericErrorResponseDTO body = new GenericErrorResponseDTO();
    body.setCategory(Methods.retrieveDomainCategory(request.getRequestURI()));
    body.setMessage(message);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    jsonMapper.writeValue(response.getOutputStream(), body);
  }
}
