package com.personal.springlessons.config;

import static org.junit.jupiter.api.Assertions.assertFalse;

import com.personal.springlessons.util.Constants;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.client.RestTestClient;

@AutoConfigureRestTestClient
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class WebMvcConfigTest {

  @Autowired
  private RestTestClient restTestClient;

  @Value("${spring.mvc.servlet.path}")
  private String basePath;

  @ParameterizedTest
  @ValueSource(strings = {"/v3/api-docs", "/v3/api-docs.yaml", "/v3/api-docs/swagger-config",
      "/scalar", "/scalar/scalar.js", "/swagger-ui.html", "/swagger-ui/index.html"})
  void givenDocumentationPathWithoutApiVersion_whenGet_thenNoError(String path) {
    this.restTestClient.get().uri(this.basePath + path).exchange().expectStatus()
        .value(status -> assertFalse(HttpStatus.valueOf(status).isError(),
            () -> path + " answered " + status));
  }

  @Test
  void givenDocumentationPathWithApiVersion_whenGet_thenOk() {
    this.restTestClient.get().uri(this.basePath + "/v3/api-docs")
        .header(Constants.S_API_VERSION, "1").exchange().expectStatus().isOk();
  }

  @ParameterizedTest
  @ValueSource(strings = {"/books", "/items"})
  void givenApiPathWithoutApiVersion_whenGet_thenBadRequest(String path) {
    this.restTestClient.get().uri(this.basePath + path).exchange().expectStatus().isBadRequest();
  }
}
