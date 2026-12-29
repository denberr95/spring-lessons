package com.personal.springlessons.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.personal.springlessons.model.entity.books.BooksEntity;
import com.personal.springlessons.model.lov.Channel;
import com.personal.springlessons.repository.books.IBooksRepository;
import com.personal.springlessons.util.Constants;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/**
 * The MCP server end to end: the OAuth 2.0 protection of the endpoint, the JSON-RPC messages of the
 * Streamable HTTP transport without sessions, and the scopes that the tools check.
 */
@AutoConfigureRestTestClient
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class McpServerTest {

  private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT =
      new ParameterizedTypeReference<>() {};

  @Autowired
  private RestTestClient restTestClient;

  @Autowired
  private IBooksRepository booksRepository;

  @LocalServerPort
  private int port;

  @Value("${spring.mvc.servlet.path}")
  private String basePath;

  @Value("${spring.ai.mcp.server.streamable-http.mcp-endpoint}")
  private String mcpEndpoint;

  @Value("${spring.ai.mcp.server.name}")
  private String serverName;

  @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}")
  private String issuerUri;

  @Value("${app-config.mcp.resource-name}")
  private String resourceName;

  @Value("${test.access.idp-url}")
  private String idpUrl;

  @Value("${test.access.grant-type}")
  private String grantType;

  @Value("${test.access.client-id-full-permission}")
  private String clientIdFullPermission;

  @Value("${test.access.client-secret-full-permission}")
  private String clientSecretFullPermission;

  @Value("${test.access.client-id-no-permission}")
  private String clientIdNoPermission;

  @Value("${test.access.client-secret-no-permission}")
  private String clientSecretNoPermission;

  private String mcpUrl;
  private String metadataUrl;
  private String validToken;
  private String invalidToken;

  @BeforeEach
  void init() {
    this.mcpUrl = this.basePath + this.mcpEndpoint;
    this.metadataUrl = Constants.OAUTH2_PROTECTED_RESOURCE_PATH + this.mcpUrl;
    this.validToken =
        this.retrieveAccessToken(this.clientIdFullPermission, this.clientSecretFullPermission);
    this.invalidToken =
        this.retrieveAccessToken(this.clientIdNoPermission, this.clientSecretNoPermission);
  }

  @AfterEach
  void tearDown() {
    this.booksRepository.deleteAll();
  }

  private String retrieveAccessToken(String clientId, String clientSecret) {
    MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
    body.add("grant_type", this.grantType);
    body.add("client_id", clientId);
    body.add("client_secret", clientSecret);
    Map<String, Object> response = RestClient.create(this.idpUrl).post()
        .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(body).retrieve().body(JSON_OBJECT);
    return String.valueOf(response.get("access_token"));
  }

  private static Map<String, Object> request(String method, @Nullable Map<String, Object> params) {
    Map<String, Object> request = new LinkedHashMap<>();
    request.put("jsonrpc", "2.0");
    request.put("id", 1);
    request.put("method", method);
    if (params != null) {
      request.put("params", params);
    }
    return request;
  }

  /**
   * The capabilities are not empty: the test client writes JSON with the NON_EMPTY inclusion of the
   * application, which would drop an empty object, while MCP requires the field.
   */
  private static Map<String, Object> initializeRequest() {
    return request("initialize",
        Map.of("protocolVersion", "2025-06-18", "capabilities",
            Map.of("roots", Map.of("listChanged", true)), "clientInfo",
            Map.of("name", "spring-lessons-test", "version", "1.0.0")));
  }

  private static Map<String, Object> toolCallRequest(String tool, Map<String, Object> arguments) {
    return request("tools/call", Map.of("name", tool, "arguments", arguments));
  }

  private Map<String, Object> send(String token, Map<String, Object> request) {
    Map<String, Object> response = this.restTestClient.post().uri(this.mcpUrl)
        .headers(headers -> this.mcpHeaders(headers, token)).contentType(MediaType.APPLICATION_JSON)
        .body(request).exchange().expectStatus().isOk().expectBody(JSON_OBJECT).returnResult()
        .getResponseBody();
    assertNotNull(response);
    return response;
  }

  private void mcpHeaders(HttpHeaders headers, String token) {
    headers.setBearerAuth(token);
    headers.setAccept(List.of(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM));
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> object(Object value) {
    return (Map<String, Object>) value;
  }

  @SuppressWarnings("unchecked")
  private static List<Object> array(Object value) {
    return (List<Object>) value;
  }

  private static String firstText(Map<String, Object> result) {
    return String.valueOf(object(array(result.get("content")).getFirst()).get("text"));
  }

  @Test
  void givenNoToken_whenPostMcp_thenUnauthorizedWithTheMetadataUrl() {
    String expectedMetadata =
        "resource_metadata=\"http://localhost:" + this.port + this.metadataUrl + "\"";

    this.restTestClient.post().uri(this.mcpUrl).contentType(MediaType.APPLICATION_JSON)
        .body(initializeRequest()).exchange().expectStatus().isUnauthorized().expectHeader()
        .value(HttpHeaders.WWW_AUTHENTICATE,
            value -> assertTrue(value.contains(expectedMetadata), value));
  }

  @Test
  void givenNoToken_whenGetMetadata_thenProtectedResourceMetadata() {
    Map<String, Object> metadata = this.restTestClient.get().uri(this.metadataUrl).exchange()
        .expectStatus().isOk().expectBody(JSON_OBJECT).returnResult().getResponseBody();

    assertNotNull(metadata);
    assertEquals("http://localhost:" + this.port + this.mcpUrl, metadata.get("resource"));
    assertEquals(List.of(this.issuerUri), metadata.get("authorization_servers"));
    assertEquals(Constants.OAUTH2_SCOPES, metadata.get("scopes_supported"));
    assertEquals(this.resourceName, metadata.get("resource_name"));
    assertEquals(List.of("header"), metadata.get("bearer_methods_supported"));
    assertEquals(Boolean.FALSE, metadata.get("tls_client_certificate_bound_access_tokens"));
  }

  @Test
  void givenNotAllowedOrigin_whenPostMcp_thenForbidden() {
    this.restTestClient.post().uri(this.mcpUrl).headers(headers -> {
      this.mcpHeaders(headers, this.validToken);
      headers.setOrigin("https://attacker.example");
    }).contentType(MediaType.APPLICATION_JSON).body(initializeRequest()).exchange().expectStatus()
        .isForbidden();
  }

  @Test
  void givenSameOriginNotAllowed_whenPostMcp_thenForbidden() {
    // After a DNS rebinding the Origin has the host of the request, so CORS lets the request pass:
    // [::1] is such an origin, the same as the request and missing from the allowed origins.
    String sameOrigin = "http://[::1]:" + this.port;

    this.restTestClient.post().uri(URI.create(sameOrigin + this.mcpUrl)).headers(headers -> {
      this.mcpHeaders(headers, this.validToken);
      headers.setOrigin(sameOrigin);
    }).contentType(MediaType.APPLICATION_JSON).body(initializeRequest()).exchange().expectStatus()
        .isForbidden().expectHeader().doesNotExist(HttpHeaders.WWW_AUTHENTICATE).expectBody()
        .isEmpty();
  }

  @Test
  void givenAllowedOrigin_whenPreflight_thenCorsHeaders() {
    String origin = "http://localhost:6274";

    this.restTestClient.options().uri(this.mcpUrl).headers(headers -> {
      headers.setOrigin(origin);
      headers.setAccessControlRequestMethod(HttpMethod.POST);
      headers.setAccessControlRequestHeaders(
          List.of(HttpHeaders.AUTHORIZATION, Constants.MCP_HEADER_PROTOCOL_VERSION));
    }).exchange().expectStatus().isOk().expectHeader()
        .valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin).expectHeader()
        .value(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS,
            value -> assertTrue(value.contains(HttpHeaders.WWW_AUTHENTICATE), value));
  }

  @Test
  void givenNotAllowedOrigin_whenPreflight_thenForbidden() {
    this.restTestClient.options().uri(this.mcpUrl).headers(headers -> {
      headers.setOrigin("https://attacker.example");
      headers.setAccessControlRequestMethod(HttpMethod.POST);
    }).exchange().expectStatus().isForbidden();
  }

  @Test
  void givenToken_whenInitialize_thenServerInfoAndInstructionsWithTheCsvFormat() {
    Map<String, Object> result =
        object(this.send(this.validToken, initializeRequest()).get("result"));

    assertEquals(this.serverName, object(result.get("serverInfo")).get("name"));
    String instructions = String.valueOf(result.get("instructions"));
    assertTrue(instructions.contains("separated by ; and with every value between '."),
        instructions);
  }

  @Test
  void givenToken_whenListTools_thenReturnEveryTool() {
    Map<String, Object> result =
        object(this.send(this.validToken, request("tools/list", null)).get("result"));

    Set<Object> names = array(result.get("tools")).stream().map(tool -> object(tool).get("name"))
        .collect(Collectors.toSet());
    assertEquals(Set.of("list_books", "get_book", "create_book", "update_book", "delete_book",
        "get_book_history", "import_books_csv", "list_orders", "create_order",
        "delete_order_items"), names);
  }

  @Test
  void givenFullPermission_whenCreateBook_thenSaveItOnTheMcpChannel() {
    Map<String, Object> result = object(this
        .send(this.validToken, toolCallRequest("create_book", Map.of("name", "MCP Book",
            "numberOfPages", 120, "publicationDate", "2024-01-01", "genre", "Noir")))
        .get("result"));

    assertEquals(Boolean.FALSE, result.get("isError"));
    List<BooksEntity> books = this.booksRepository.findAll();
    assertEquals(1, books.size());
    assertEquals(Channel.MCP, books.getFirst().getChannel());
  }

  @Test
  void givenNoPermission_whenCallListBooks_thenErrorResult() {
    Map<String, Object> result =
        object(this.send(this.invalidToken, toolCallRequest("list_books", Map.of())).get("result"));

    assertEquals(Boolean.TRUE, result.get("isError"));
    assertTrue(firstText(result).contains("Access Denied"), firstText(result));
  }

  @Test
  void givenCsvWithoutBooks_whenCallImportBooksCsv_thenErrorResultWithTheFormat() {
    Map<String, Object> result = object(this
        .send(this.validToken,
            toolCallRequest("import_books_csv",
                Map.of("fileName", "books.csv", "csvContent", "NAME,GENRE\nA,NOIR")))
        .get("result"));

    assertEquals(Boolean.TRUE, result.get("isError"));
    assertTrue(firstText(result).contains("'NAME';'NUMBER_OF_PAGES';'PUBLICATION_DATE';'GENRE'"),
        firstText(result));
  }

  @Test
  void givenFullPermission_whenReadBooksCsv_thenReturnTheCsvFile() {
    Map<String, Object> result = object(this
        .send(this.validToken,
            request("resources/read", Map.of("uri", Constants.MCP_RESOURCE_BOOKS_CSV)))
        .get("result"));

    Map<String, Object> contents = object(array(result.get("contents")).getFirst());
    assertEquals(Constants.MCP_RESOURCE_BOOKS_CSV, contents.get("uri"));
    assertEquals(Constants.MEDIA_TYPE_TEXT_CSV, contents.get("mimeType"));
  }

  @Test
  void givenNoPermission_whenReadBooksCsv_thenJsonRpcError() {
    Map<String, Object> response = this.send(this.invalidToken,
        request("resources/read", Map.of("uri", Constants.MCP_RESOURCE_BOOKS_CSV)));

    assertNotNull(response.get("error"));
    assertNull(response.get("result"));
  }
}
