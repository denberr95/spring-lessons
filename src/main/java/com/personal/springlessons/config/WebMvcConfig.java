package com.personal.springlessons.config;

import com.personal.springlessons.util.Constants;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ApiVersionConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class WebMvcConfig implements WebMvcConfigurer {

  private final String mcpEndpoint;

  public WebMvcConfig(
      @Value("${spring.ai.mcp.server.streamable-http.mcp-endpoint}") final String mcpEndpoint) {
    this.mcpEndpoint = mcpEndpoint;
  }

  @Override
  public void configureApiVersioning(ApiVersionConfigurer configurer) {
    // Resolvers run in order: the first non-null version wins.
    configurer.useVersionResolver(new UnversionedPathVersionResolver(this.mcpEndpoint))
        .useRequestHeader(Constants.S_API_VERSION);
  }
}
