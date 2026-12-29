package com.personal.springlessons.component.interceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import com.personal.springlessons.util.Constants;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

@Component
public class HttpClientInterceptor implements ClientHttpRequestInterceptor {

  private static final Logger log = LoggerFactory.getLogger(HttpClientInterceptor.class);

  private static final Pattern LINE_BREAKS = Pattern.compile(Constants.S_REGEX_LINE_BREAKS);
  private static final Pattern SPACES_AROUND_DELIMITERS =
      Pattern.compile(Constants.S_REGEX_SPACES_AROUND_JSON_DELIMITERS);

  @Override
  public ClientHttpResponse intercept(HttpRequest request, byte[] body,
      ClientHttpRequestExecution execution) throws IOException {
    this.logRequest(request, body);
    ClientHttpResponse response = execution.execute(request, body);
    this.logResponse(response);
    return response;
  }

  private void logRequest(HttpRequest request, byte[] body) {
    if (log.isInfoEnabled()) {
      log.info("--- HTTP Client Request ---");
      log.info("URI: '{}'", request.getURI());
      log.info("Method: '{}'", request.getMethod());
      log.info("Headers: '{}'", request.getHeaders());

      if (this.isMultipartData(request.getHeaders())) {
        this.logMultipartDetails(request.getHeaders());
      }
      if (body.length > 0) {
        log.info("Body: '{}'", compactBody(new String(body, StandardCharsets.UTF_8)));
      }
      log.info("--- HTTP Client Request ---");
    }
  }

  private void logResponse(ClientHttpResponse response) throws IOException {
    if (log.isInfoEnabled()) {
      log.info("--- HTTP Client Response ---");
      log.info("Status Code: '{}'", response.getStatusCode());
      log.info("Headers: '{}'", response.getHeaders());

      if (this.isMultipartData(response.getHeaders())) {
        this.logMultipartDetails(response.getHeaders());
      }
      if (response.getBody().readAllBytes().length > 0) {
        String body = StreamUtils.copyToString(response.getBody(), StandardCharsets.UTF_8);
        log.info("Body: '{}'", compactBody(body));
      }
      log.info("--- HTTP Client Response ---");
    }
  }

  /**
   * Puts a body on one line for the log: removes the line breaks, the tabs and the whitespace
   * around the JSON delimiters, and trims the result.
   *
   * @param body the body as text
   * @return the compact body
   */
  static String compactBody(String body) {
    String singleLine = LINE_BREAKS.matcher(body).replaceAll(Constants.S_EMPTY);
    return SPACES_AROUND_DELIMITERS.matcher(singleLine).replaceAll(Constants.S_EMPTY).trim();
  }

  private boolean isMultipartData(HttpHeaders headers) {
    MediaType contentType = headers.getContentType();
    return contentType != null && MediaType.MULTIPART_FORM_DATA.includes(contentType);
  }

  private void logMultipartDetails(HttpHeaders headers) {
    headers.forEach((headerName, headerValues) -> {
      if (HttpHeaders.CONTENT_DISPOSITION.equalsIgnoreCase(headerName)) {
        String fileName = headerValues.stream().filter(value -> value.contains("filename"))
            .map(value -> value.split("filename=")[1].replace(Constants.S_DOUBLE_QUOTE,
                Constants.S_EMPTY))
            .findFirst().orElse("Unknown Filename");
        log.info("File Name: '{}'", fileName);
      }
    });
  }
}
