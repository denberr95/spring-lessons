package com.personal.springlessons.config;

import java.util.List;

import jakarta.servlet.http.HttpServletResponse;

import com.personal.springlessons.component.access.CustomAccessDeniedHandler;
import com.personal.springlessons.component.access.CustomAuthenticationEntryPoint;
import com.personal.springlessons.util.Constants;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletPath;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.DefaultAuthenticationEventPublisher;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.DefaultSecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.UrlUtils;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.util.UriComponentsBuilder;

@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

  /**
   * Filter chain of the MCP server endpoint and of its OAuth 2.0 protected resource metadata (RFC
   * 9728), ahead of the chain of the REST API, as the MCP authorization specification asks. A
   * request without a valid token receives a 401 whose WWW-Authenticate header points to the
   * metadata, where MCP clients find Keycloak and the scopes; the tools then check the scopes with
   * {@code @PreAuthorize}, as the REST controllers do.
   */
  @Bean
  @Order(Ordered.HIGHEST_PRECEDENCE)
  DefaultSecurityFilterChain mcpSecurityFilterChain(HttpSecurity http,
      PathPatternRequestMatcher.Builder servletPathMatchers,
      DispatcherServletPath dispatcherServletPath, AppPropertiesConfig appPropertiesConfig,
      @Value("${spring.ai.mcp.server.streamable-http.mcp-endpoint}") String mcpEndpoint,
      @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuerUri) {
    // The MCP endpoint is a handler of the DispatcherServlet: the builder of Spring Boot puts
    // spring.mvc.servlet.path in front of the pattern.
    RequestMatcher mcpRequests = servletPathMatchers.matcher(mcpEndpoint);
    // A filter of this chain serves the metadata, outside the DispatcherServlet: no servlet path.
    RequestMatcher metadataRequests = PathPatternRequestMatcher.withDefaults()
        .matcher(Constants.OAUTH2_PROTECTED_RESOURCE_PATH + "/**");
    AppPropertiesConfig.Mcp mcp = appPropertiesConfig.getMcp();
    CorsConfiguration cors = mcpCorsConfiguration(mcp.getAllowedOrigins());
    // The metadata of the endpoint: the well-known path followed by the full path of the endpoint.
    String metadataPath = Constants.OAUTH2_PROTECTED_RESOURCE_PATH
        + dispatcherServletPath.getRelativePath(mcpEndpoint);
    // CSRF needs a credential that the browser sends by itself: here the bearer token travels in
    // the Authorization header, never in a cookie, and the chain keeps no session.
    http.securityMatchers(matchers -> matchers.requestMatchers(mcpRequests, metadataRequests))
        .cors(configurer -> configurer.configurationSource(corsConfigurationSource(cors)))
        .csrf((Customizer<CsrfConfigurer<HttpSecurity>>) CsrfConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(authorize -> authorize.requestMatchers(notAllowedOrigin(cors))
            .denyAll().requestMatchers(metadataRequests).permitAll().anyRequest().authenticated())
        .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults())
            .authenticationEntryPoint(mcpAuthenticationEntryPoint(metadataPath))
            // The only 403 of the chain comes from the Origin check, since the tools check the
            // scopes themselves: the insufficient_scope error of the default handler would ask the
            // MCP client to authorize again with other scopes.
            .accessDeniedHandler((request, response, exception) -> response
                .setStatus(HttpServletResponse.SC_FORBIDDEN))
            .protectedResourceMetadata(
                metadata -> metadata.protectedResourceMetadataCustomizer(builder -> builder
                    .authorizationServer(issuerUri).resourceName(mcp.getResourceName())
                    .scopes(scopes -> scopes.addAll(Constants.OAUTH2_SCOPES))
                    // Keycloak does not bind the tokens to a client certificate (RFC 8705).
                    .tlsClientCertificateBoundAccessTokens(false))));
    return http.build();
  }

  /**
   * The bearer token entry point of Spring Security, whose {@code resource_metadata} parameter
   * points to the metadata of the MCP endpoint instead of those of the root of the application.
   */
  private static AuthenticationEntryPoint mcpAuthenticationEntryPoint(String metadataPath) {
    BearerTokenAuthenticationEntryPoint entryPoint = new BearerTokenAuthenticationEntryPoint();
    entryPoint.setResourceMetadataParameterResolver(
        request -> UriComponentsBuilder.fromUriString(UrlUtils.buildFullRequestUrl(request))
            .replacePath(request.getContextPath() + metadataPath).replaceQuery(null).build()
            .toUriString());
    return entryPoint;
  }

  /**
   * The requests with an Origin header that is not allowed, rejected against DNS rebinding, as the
   * MCP transport specification asks. CORS rejects them only when they come from another origin:
   * after a DNS rebinding, the Origin of the page of the attacker has the same host as the request.
   * A request without Origin, such as those of Claude Code, does not match.
   */
  private static RequestMatcher notAllowedOrigin(CorsConfiguration cors) {
    return request -> {
      String origin = request.getHeader(HttpHeaders.ORIGIN);
      return origin != null && cors.checkOrigin(origin) == null;
    };
  }

  /**
   * CORS of the MCP chain, for the MCP clients that run in a browser, such as MCP Inspector: they
   * read the metadata and call the endpoint from another origin.
   */
  private static CorsConfiguration mcpCorsConfiguration(List<String> allowedOrigins) {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOriginPatterns(allowedOrigins);
    configuration.setAllowedMethods(List.of(HttpMethod.GET.name(), HttpMethod.POST.name(),
        HttpMethod.DELETE.name(), HttpMethod.OPTIONS.name()));
    configuration.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE,
        HttpHeaders.ACCEPT, Constants.MCP_HEADER_PROTOCOL_VERSION, Constants.MCP_HEADER_SESSION_ID,
        Constants.MCP_HEADER_LAST_EVENT_ID));
    configuration
        .setExposedHeaders(List.of(HttpHeaders.WWW_AUTHENTICATE, Constants.MCP_HEADER_SESSION_ID));
    return configuration;
  }

  private static CorsConfigurationSource corsConfigurationSource(CorsConfiguration configuration) {
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    // The chain matches only the MCP paths, so the configuration covers all of them.
    source.registerCorsConfiguration("/**", configuration);
    return source;
  }

  @Bean
  DefaultSecurityFilterChain configure(HttpSecurity http,
      CustomAccessDeniedHandler customAccessDeniedHandler,
      CustomAuthenticationEntryPoint customAuthenticationEntryPoint) {
    http.exceptionHandling(exceptionHandling -> exceptionHandling
        .authenticationEntryPoint(customAuthenticationEntryPoint)
        .accessDeniedHandler(customAccessDeniedHandler))
        .csrf((Customizer<CsrfConfigurer<HttpSecurity>>) CsrfConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .oauth2ResourceServer(
            oauth2 -> oauth2.authenticationEntryPoint(customAuthenticationEntryPoint)
                .accessDeniedHandler(customAccessDeniedHandler).jwt(Customizer.withDefaults()));
    return http.build();
  }

  @Bean
  DefaultAuthenticationEventPublisher authenticationEventPublisher(
      ApplicationEventPublisher applicationEventPublisher) {
    return new DefaultAuthenticationEventPublisher(applicationEventPublisher);
  }
}
