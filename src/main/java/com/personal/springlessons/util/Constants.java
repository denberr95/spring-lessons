package com.personal.springlessons.util;

import java.util.List;

public final class Constants {

  private Constants() {
    throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
  }

  // Observation Key
  public static final String OPERATION = "operation";

  // Span Key Tag
  public static final String SPAN_KEY_FILE_NAME = "file.name";
  public static final String SPAN_KEY_TOTAL_ORDERS = "total.orders";
  public static final String SPAN_KEY_TOTAL_BOOKS = "total.books";
  public static final String SPAN_KEY_TOTAL_ROWS = "total.rows";
  public static final String SPAN_KEY_TOTAL_INVALID_ROWS = "total.invalid.rows";
  public static final String SPAN_KEY_BOOKS_NAME = "books.name";
  public static final String SPAN_KEY_OPERATION_TYPE = "operation.type";
  public static final String SPAN_KEY_BARCODE = "barcode";
  public static final String SPAN_KEY_NUMBER_ITEMS_TO_UPLOAD = "number.items.to.upload";
  public static final String SPAN_KEY_NUMBER_ITEMS_TO_DELETE = "number.items.to.delete";
  public static final String SPAN_KEY_ID_ORDER_ITEMS = "id.order.items";
  public static final String SPAN_KEY_ID_ITEMS = "id.items";
  public static final String SPAN_KEY_ID_BOOKS = "id.books";
  public static final String SPAN_KEY_ID_ACCOUNT = "id.account";
  public static final String SPAN_KEY_PAGE_NUMBER = "page.number";
  public static final String SPAN_KEY_PAGE_SIZE = "page.size";
  public static final String SPAN_KEY_HISTORY_CUTOFF = "history.cutoff";
  public static final String SPAN_KEY_TOTAL_REVISIONS = "total.revisions";

  // Database schemas
  public static final String DB_SCHEMA_SPRING_APP = "SPRING_APP";
  public static final String DB_SCHEMA_HISTORY = "HISTORY";
  public static final String DB_CONSTRAINT_UK_BOOKS = "uk_books_name_pub_date_pages";
  public static final String DB_TABLE_SHEDLOCK = DB_SCHEMA_SPRING_APP + ".shedlock";

  // Scheduled tasks: ShedLock keeps one row per lock name in DB_TABLE_SHEDLOCK.
  public static final String SCHEDULER_DEFAULT_LOCK_AT_MOST_FOR = "10m";
  public static final String LOCK_HISTORY_RETENTION = "history-retention";

  // MCP server: the scopes are those of the REST API, listed in the OAuth 2.0 protected resource
  // metadata that MCP clients read before they ask the authorization server for a token.
  public static final String MCP_RESOURCE_BOOKS_CSV = "books://csv";
  public static final String MEDIA_TYPE_TEXT_CSV = "text/csv";
  public static final String OAUTH2_PROTECTED_RESOURCE_PATH =
      "/.well-known/oauth-protected-resource";
  public static final List<String> OAUTH2_SCOPES =
      List.of("books:get", "books:save", "books:update", "books:delete", "books:download",
          "books:upload", "items:get", "items:upload", "items:delete");
  // Headers of the Streamable HTTP transport of MCP, allowed by the CORS configuration.
  public static final String MCP_HEADER_PROTOCOL_VERSION = "MCP-Protocol-Version";
  public static final String MCP_HEADER_SESSION_ID = "Mcp-Session-Id";
  public static final String MCP_HEADER_LAST_EVENT_ID = "Last-Event-ID";

  // Kafka Topics
  public static final String TOPIC_ITEMS = "topic-items";
  // Both listeners read TOPIC_ITEMS: distinct suffixes give each one its own retry and
  // dead-letter topics.
  public static final String TOPIC_SUFFIX_UPLOAD_RETRY = "-upload-retry";
  public static final String TOPIC_SUFFIX_UPLOAD_DLT = "-upload-dlt";
  public static final String TOPIC_SUFFIX_DELETE_RETRY = "-delete-retry";
  public static final String TOPIC_SUFFIX_DELETE_DLT = "-delete-dlt";
  public static final String KAFKA_RETRY_ATTEMPTS = "3";
  public static final long KAFKA_RETRY_DELAY_MS = 1000L;
  public static final double KAFKA_RETRY_MULTIPLIER = 2.0;

  // Error Messages
  public static final String ERROR_MSG_LEN_VALIDATION =
      "Must be between {min} and {max} characters long";
  public static final String ERROR_MSG_LIST_SIZE_VALIDATION =
      "Must be between {min} and {max} list size";
  public static final String ERROR_MSG_MIN_VALUE = "Must be greater than or equal to {value}";
  public static final String ERROR_MSG_NOT_BLANK = "Cannot be null or empty";
  public static final String ERROR_MSG_POSITIVE_VALUE = "Must be a positive value";
  public static final String ERROR_MSG_MAX_VALUE = "Must be less than or equal to {value}";
  public static final String ERROR_MSG_BARCODE = "Must be a barcode of 8, 12, 13 or 14 digits";
  public static final String ERROR_MSG_UUID = "Must be a UUID";
  public static final String ERROR_MSG_DUPLICATED_BOOK =
      "A book with the same name, publication date and number of pages already exists";
  public static final String ERROR_MSG_DUPLICATED_BOOK_ROW =
      "Same name, publication date and number of pages as row %d";

  // Int Values
  public static final int I_VAL_1 = 1;
  public static final int I_VAL_2 = 2;
  public static final int I_VAL_6 = 6;
  public static final int I_VAL_20 = 20;
  public static final int I_VAL_45 = 45;
  public static final int I_VAL_50 = 50;
  public static final int I_VAL_100 = 100;
  public static final int I_VAL_255 = 255;

  // String Values
  public static final String S_VAL_0_01 = "0.01";
  public static final String S_VAL_1 = "1";
  public static final String S_VAL_3 = "3";
  public static final String S_VAL_9999_99 = "9999.99";

  // Other Values
  public static final String S_EMPTY = "";
  public static final String S_DOT = ".";
  public static final String S_ASTERISK = "*";
  public static final String S_DOUBLE_QUOTE = "\"";
  public static final String S_REGEX_ANY_SPACE = "\\s+";
  public static final String S_REGEX_BARCODE = "^(\\d{8}|\\d{12}|\\d{13}|\\d{14})$";
  public static final String S_REGEX_UUID =
      "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";
  // An IPv4 or IPv6 address, at most 45 characters like the audit column. Jetty writes the IPv6
  // addresses in square brackets, for example [0:0:0:0:0:0:0:1].
  public static final String S_REGEX_IP_ADDRESS =
      "^([0-9A-Fa-f:.]{2,45}|\\[[0-9A-Fa-f:.]{2,43}\\])$";
  // Line breaks and tabs, removed from the logged HTTP bodies.
  public static final String S_REGEX_LINE_BREAKS = "[\\n\\r\\t]";
  // The whitespace before or after a JSON delimiter, removed from the logged HTTP bodies. The match
  // starts only at the first character of a run of whitespace, and the possessive quantifiers never
  // give characters back, so every run is read once and the time grows linearly with the body.
  public static final String S_REGEX_SPACES_AROUND_JSON_DELIMITERS =
      "(?<!\\s)\\s++(?=[{}\\[\\]:,])|(?<=[{}\\[\\]:,])\\s++";
  public static final String S_CSV = "csv";
  public static final String S_ETAG = "ETag";
  public static final String S_X_TOTAL_RECORDS = "X-Total-Records";
  public static final String S_API_VERSION = "API-Version";
  public static final String S_UNKNOWN_IP_ADDRESS = "UNKNOWN_IP_ADDRESS";
  public static final String S_UNKNOWN_CLIENT_ID = "UNKNOWN_CLIENT_ID";
  public static final String S_UNKNOWN_REQUEST_URI = "UNKNOWN_REQUEST_URI";
  public static final String S_UNKNOWN_HTTP_METHOD = "UNKNOWN_HTTP_METHOD";
  public static final String S_UNKNOWN_USERNAME = "UNKNOWN_USERNAME";
  public static final String S_AZP = "azp";
  public static final String S_CLIENT_ID = "client_id";
  public static final String S_PREFERRED_USERNAME = "preferred_username";
  public static final String S_SUB = "sub";
  public static final char C_SEMICOLON = ';';
  public static final char C_UNDERSCORE = '_';
  public static final char C_APOSTROPHE = '\'';

  // File System Extension
  public static final String CSV_EXT = S_DOT + S_CSV;

  // Date Time Format
  public static final String S_DATE_TIME_FORMAT_1 = "yyyyMMddHHmmss";
  public static final String S_DATE_FORMAT_1 = "yyyy-MM-dd";

  // XML Namespace
  public static final String S_XML_NAMESPACE_PLATFORM_HISTORY =
      "http://personal.com/springlessons/history";
  public static final String S_XML_NAMESPACE_PLATFORM_FAULT =
      "http://personal.com/springlessons/fault";

  // QName Soap Tag
  public static final String S_SOAP_TAG_TIMESTAMP = "timestamp";
  public static final String S_SOAP_TAG_EXCEPTION = "exception";
  public static final String S_SOAP_TAG_ID = "id";
}
