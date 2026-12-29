package com.personal.springlessons.config;

import java.util.List;
import java.util.stream.Stream;

import jakarta.servlet.http.HttpServletRequest;

import com.personal.springlessons.util.Constants;

import org.jspecify.annotations.Nullable;
import org.springframework.http.server.PathContainer;
import org.springframework.web.accept.ApiVersionResolver;
import org.springframework.web.util.ServletRequestPathUtils;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

/**
 * Resolves the API version of the endpoints that are not versioned: the springdoc documentation
 * (OpenAPI document, Swagger UI and Scalar) and the MCP server endpoint. API versioning applies to
 * every request mapping, the router functions included: without this resolver a request without the
 * {@code API-Version} header gets {@code 400 Bad Request}, so Swagger UI and Scalar cannot load and
 * no MCP client can connect. Any other path resolves to {@code null}, so the next resolver (the
 * request header) decides.
 *
 * <p>
 * The check springdoc already does for its own paths does not cover this application: it ignores
 * Scalar and compares the request path without removing the servlet path ({@code /spring-app}).
 *
 * <p>
 * Not a bean on purpose: Spring Boot adds every {@link ApiVersionResolver} bean to the API
 * versioning configuration, while {@link WebMvcConfig} registers this one explicitly, in front of
 * the header resolver.
 */
final class UnversionedPathVersionResolver implements ApiVersionResolver {

  /** A version supported by the application, required to select an unversioned mapping. */
  private static final String UNVERSIONED_PATH_VERSION = Constants.S_VAL_1;

  /** Default springdoc paths, relative to the servlet path. */
  private static final List<String> DOCUMENTATION_PATHS =
      List.of("/v3/api-docs/**", "/v3/api-docs.yaml/**", "/scalar/**", "/swagger-ui.html");

  private final List<PathPattern> unversionedPaths;

  /**
   * @param mcpEndpoint path of the MCP server endpoint, relative to the servlet path
   */
  UnversionedPathVersionResolver(final String mcpEndpoint) {
    this.unversionedPaths = Stream.concat(DOCUMENTATION_PATHS.stream(), Stream.of(mcpEndpoint))
        .map(PathPatternParser.defaultInstance::parse).toList();
  }

  @Override
  public @Nullable String resolveVersion(HttpServletRequest request) {
    PathContainer path = ServletRequestPathUtils.parse(request).pathWithinApplication();
    return this.unversionedPaths.stream().anyMatch(pattern -> pattern.matches(path))
        ? UNVERSIONED_PATH_VERSION
        : null;
  }
}
