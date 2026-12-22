package com.personal.springlessons.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import jakarta.servlet.http.MappingMatch;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletMapping;
import org.springframework.mock.web.MockHttpServletRequest;

class ApiDocumentationVersionResolverTest {

  private static final String SERVLET_PATH = "/spring-app";

  private final ApiDocumentationVersionResolver resolver = new ApiDocumentationVersionResolver();

  private static MockHttpServletRequest request(String servletPath, String path) {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", servletPath + path);
    if (!servletPath.isEmpty()) {
      request.setServletPath(servletPath);
      request.setHttpServletMapping(new MockHttpServletMapping(servletPath.substring(1),
          servletPath + "/*", "dispatcherServlet", MappingMatch.PATH));
    }
    return request;
  }

  @ParameterizedTest
  @ValueSource(strings = {"/v3/api-docs", "/v3/api-docs/swagger-config", "/v3/api-docs/group",
      "/v3/api-docs.yaml", "/v3/api-docs.yaml/group", "/scalar", "/scalar/scalar.js",
      "/swagger-ui.html"})
  void givenDocumentationPath_whenResolveVersion_thenDocumentationVersion(String path) {
    assertEquals("1", this.resolver.resolveVersion(request("", path)));
    assertEquals("1", this.resolver.resolveVersion(request(SERVLET_PATH, path)));
  }

  @ParameterizedTest
  @ValueSource(strings = {"/books", "/items", "/", "/v3/api-docsx", "/scalarx", "/swagger-ui",
      "/swagger-ui/index.html", "/books/v3/api-docs"})
  void givenOtherPath_whenResolveVersion_thenNull(String path) {
    assertNull(this.resolver.resolveVersion(request("", path)));
    assertNull(this.resolver.resolveVersion(request(SERVLET_PATH, path)));
  }
}
