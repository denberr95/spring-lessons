package com.personal.springlessons.config;

import com.personal.springlessons.util.Constants;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ApiVersionConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class WebMvcConfig implements WebMvcConfigurer {

  @Override
  public void configureApiVersioning(ApiVersionConfigurer configurer) {
    // Resolvers run in order: the first non-null version wins.
    configurer.useVersionResolver(new ApiDocumentationVersionResolver())
        .useRequestHeader(Constants.S_API_VERSION);
  }
}
