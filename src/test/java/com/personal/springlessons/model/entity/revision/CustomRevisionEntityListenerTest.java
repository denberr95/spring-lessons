package com.personal.springlessons.model.entity.revision;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

import jakarta.servlet.http.HttpServletRequest;

import com.personal.springlessons.util.Constants;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class CustomRevisionEntityListenerTest {

  private final CustomRevisionEntityListener listener = new CustomRevisionEntityListener();

  private static MockHttpServletRequest request(String remoteAddress) {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/spring-app/books");
    request.setRemoteAddr(remoteAddress);
    return request;
  }

  private CustomRevisionEntity newRevision(HttpServletRequest request) {
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    CustomRevisionEntity revision = new CustomRevisionEntity();
    this.listener.newRevision(revision);
    return revision;
  }

  @AfterEach
  void tearDown() {
    RequestContextHolder.resetRequestAttributes();
  }

  @ParameterizedTest
  @ValueSource(strings = {"127.0.0.1", "[0:0:0:0:0:0:0:1]", "::1", "2001:db8::8a2e:370:7334",
      "0000:0000:0000:0000:0000:ffff:192.168.100.200"})
  void givenIpAddress_whenNewRevision_thenStoreIt(String remoteAddress) {
    CustomRevisionEntity revision = this.newRevision(request(remoteAddress));

    assertEquals(remoteAddress, revision.getIpAddress());
    assertEquals("/spring-app/books", revision.getRequestUri());
    assertEquals("POST", revision.getHttpMethod());
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "1", "unknown", "203.0.113.7, 198.51.100.1", "/tmp/app.sock",
      "[2001:db8::1", "0000:0000:0000:0000:0000:ffff:192.168.100.2001",
      "[0000:0000:0000:0000:0000:ffff:192.168.100.200]"})
  void givenInvalidIpAddress_whenNewRevision_thenStoreUnknown(String remoteAddress) {
    CustomRevisionEntity revision = this.newRevision(request(remoteAddress));

    assertEquals(Constants.S_UNKNOWN_IP_ADDRESS, revision.getIpAddress());
  }

  @Test
  void givenNoRemoteAddress_whenNewRevision_thenStoreUnknown() {
    CustomRevisionEntity revision = this.newRevision(mock(HttpServletRequest.class));

    assertEquals(Constants.S_UNKNOWN_IP_ADDRESS, revision.getIpAddress());
  }

  @Test
  void givenForwardedForHeader_whenNewRevision_thenStoreTheConnectionAddress() {
    MockHttpServletRequest request = request("127.0.0.1");
    request.addHeader("X-Forwarded-For", "203.0.113.7");

    CustomRevisionEntity revision = this.newRevision(request);

    assertEquals("127.0.0.1", revision.getIpAddress());
  }

  @Test
  void givenNoRequest_whenNewRevision_thenLeaveTheRequestDataEmpty() {
    CustomRevisionEntity revision = new CustomRevisionEntity();

    this.listener.newRevision(revision);

    assertNull(revision.getIpAddress());
    assertNull(revision.getRequestUri());
    assertNull(revision.getHttpMethod());
  }
}
