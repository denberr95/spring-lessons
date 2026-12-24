package com.personal.springlessons.model.entity.revision;

import java.util.Optional;
import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;

import com.personal.springlessons.util.Constants;
import com.personal.springlessons.util.Methods;

import org.hibernate.envers.RevisionListener;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public class CustomRevisionEntityListener implements RevisionListener {

  private static final Logger log = LoggerFactory.getLogger(CustomRevisionEntityListener.class);

  private static final Pattern IP_ADDRESS_PATTERN = Pattern.compile(Constants.S_REGEX_IP_ADDRESS);

  @Override
  public void newRevision(Object revisionEntity) {
    CustomRevisionEntity rev = (CustomRevisionEntity) revisionEntity;

    log.debug("Adding additional information to revision number: '{}'", rev.getRev());

    getCurrentRequest().map(this::resolveIpAddress).ifPresent(rev::setIpAddress);
    getCurrentRequest().map(this::resolveRequestUri).ifPresent(rev::setRequestUri);
    getCurrentRequest().map(this::resolveHttpMethod).ifPresent(rev::setHttpMethod);

    rev.setClientId(this.resolveClientId());
    rev.setUsername(this.resolveUsername());

    log.debug("Revision enrichment completed for revision number: '{}'", rev.getRev());
  }

  private static Optional<HttpServletRequest> getCurrentRequest() {
    return Optional.ofNullable(RequestContextHolder.getRequestAttributes())
        .filter(ServletRequestAttributes.class::isInstance)
        .map(ServletRequestAttributes.class::cast).map(ServletRequestAttributes::getRequest);
  }

  private String resolveHttpMethod(HttpServletRequest request) {
    String result = request.getMethod();
    if (result == null || result.isBlank()) {
      result = Constants.S_UNKNOWN_HTTP_METHOD;
    }
    log.debug("Resolved HTTP method: '{}'", result);
    return result;
  }

  private String resolveRequestUri(HttpServletRequest request) {
    String result = request.getRequestURI();
    if (result == null || result.isBlank()) {
      result = Constants.S_UNKNOWN_REQUEST_URI;
    }
    log.debug("Resolved request URI: '{}'", result);
    return result;
  }

  // The address of the connection only: any client can set X-Forwarded-For. Behind a reverse proxy,
  // server.request.header.forwarded.strategy=web-server makes Jetty return the client address.
  private String resolveIpAddress(HttpServletRequest request) {
    String remoteAddress = request.getRemoteAddr();
    String result =
        remoteAddress != null && IP_ADDRESS_PATTERN.matcher(remoteAddress).matches() ? remoteAddress
            : Constants.S_UNKNOWN_IP_ADDRESS;
    log.debug("Resolved IP address: '{}'", result);
    return result;
  }

  private @Nullable String resolveClientId() {
    String result = null;
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
      result = Methods.firstNonBlank(jwt.getClaimAsString(Constants.S_AZP),
          jwt.getClaimAsString(Constants.S_CLIENT_ID), Constants.S_UNKNOWN_CLIENT_ID);
    }
    log.debug("Resolved clientId: '{}'", result);
    return result;
  }

  private @Nullable String resolveUsername() {
    String result = null;
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
      result = Methods.firstNonBlank(jwt.getClaimAsString(Constants.S_SUB),
          jwt.getClaimAsString(Constants.S_PREFERRED_USERNAME), Constants.S_UNKNOWN_USERNAME);
    }
    log.debug("Resolved username: '{}'", result);
    return result;
  }
}
