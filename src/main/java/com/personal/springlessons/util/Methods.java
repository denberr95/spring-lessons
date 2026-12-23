package com.personal.springlessons.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.personal.springlessons.exception.InvalidUUIDException;
import com.personal.springlessons.model.lov.DomainCategory;

import org.hibernate.exception.ConstraintViolationException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.info.GitProperties;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

public final class Methods {

  private static final Logger log = LoggerFactory.getLogger(Methods.class);

  private Methods() {
    throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
  }

  /**
   * Tells whether the exception, or one of its causes, is the violation of the database constraint
   * with the given name.
   */
  public static boolean isConstraintViolation(Throwable exception, String constraintName) {
    for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException violation
          && constraintName.equalsIgnoreCase(violation.getConstraintName())) {
        return true;
      }
    }
    return false;
  }

  public static UUID idValidation(@Nullable String id) {
    log.debug("UUID to validate: '{}'", id);
    if (id == null || id.isBlank()) {
      throw new InvalidUUIDException(id);
    }
    try {
      UUID result = UUID.fromString(id);
      log.debug("UUID: '{}' is valid", id);
      return result;
    } catch (IllegalArgumentException _) {
      throw new InvalidUUIDException(id);
    }
  }

  public static String dateTimeFormatter(String format, LocalDateTime localDateTime) {
    log.debug("DateTime to format: '{}' with format: '{}'", localDateTime, format);
    String result = DateTimeFormatter.ofPattern(format).format(localDateTime);
    log.debug("DateTime formatted: '{}'", result);
    return result;
  }

  public static DomainCategory retrieveDomainCategory(@Nullable String uri) {
    log.debug("Check Domain Category from uri: '{}'", uri);
    DomainCategory result = DomainCategory.NA;
    if (uri == null) {
      return result;
    }
    String lowerUri = uri.toLowerCase(Locale.ROOT);
    for (DomainCategory e : DomainCategory.values()) {
      if (lowerUri.contains(e.getValue().toLowerCase(Locale.ROOT))) {
        result = e;
        break;
      }
    }
    log.debug("Domain Category retrieved: '{}'", result);
    return result;
  }

  public static Message<Object> createKafkaMessage(Object payload, String topic) {
    log.debug("Generate kafka message: '{}' to send at topic: '{}'", payload, topic);
    Message<Object> result =
        MessageBuilder.withPayload(payload).setHeader(KafkaHeaders.TOPIC, topic).build();
    log.debug("Kafka Message generated: '{}'", result.getPayload());
    return result;
  }

  public static String getApplicationVersion(GitProperties gitProperties) {
    return "v%s".formatted(gitProperties.get("build.version"));
  }

  public static String createFile(String folder, String name, String fileExtension,
      boolean useTimestamp) throws IOException {
    log.debug("Create file with name: '{}', extension: '{}', timestamp: '{}'", name, fileExtension,
        useTimestamp);
    String fileName = generateFileName(name, fileExtension, useTimestamp);
    Path filePath = createFilePath(folder, fileName);
    String file = createFile(filePath);
    log.debug("File created: '{}'", file);
    return file;
  }

  public static String generateFileName(String name, String fileExtension, boolean useTimestamp) {
    if (!useTimestamp) {
      return name + fileExtension;
    }
    String tms = Methods.dateTimeFormatter(Constants.S_DATE_TIME_FORMAT_1,
        LocalDateTime.now(ZoneOffset.UTC));
    return name + Constants.C_UNDERSCORE + tms + fileExtension;
  }

  public static boolean isValidFileType(String fileName, List<String> fileTypes) {
    log.debug("Check if file: '{}' is valid respect to available file types: '{}'", fileName,
        fileTypes);
    boolean result = false;
    if (!fileName.isBlank() && !fileTypes.isEmpty()) {
      result = fileTypes.stream().anyMatch(fileName::endsWith);
    }
    return result;
  }

  public static MultiValueMap<String, String> addEtag(Long version) {
    log.debug("Create ETag version: '{}'", version);
    MultiValueMap<String, String> headers = new LinkedMultiValueMap<>();
    headers.add(Constants.S_ETAG, Constants.S_DOUBLE_QUOTE + version + Constants.S_DOUBLE_QUOTE);
    return headers;
  }

  public static MultiValueMap<String, String> addTotalRecord(int total) {
    log.debug("Create X-Total-Records: '{}'", total);
    MultiValueMap<String, String> headers = new LinkedMultiValueMap<>();
    headers.add(Constants.S_X_TOTAL_RECORDS, String.valueOf(total));
    return headers;
  }

  public static @Nullable String getEtag(MultiValueMap<String, String> map) {
    log.debug("Retrieve ETag value");
    String result = null;
    String etag = map.getFirst(Constants.S_ETAG);
    if (etag != null) {
      result = etag.replace(Constants.S_DOUBLE_QUOTE, Constants.S_EMPTY);
    }
    log.debug("ETag value retrieved: '{}'", result);
    return result;
  }

  public static String getEtag(String value) {
    log.debug("Retrieve ETag value: '{}'", value);
    String result = value.replace(Constants.S_DOUBLE_QUOTE, Constants.S_EMPTY);
    log.debug("ETag value retrieved: '{}'", result);
    return result;
  }

  public static @Nullable String firstNonBlank(@Nullable String... values) {
    log.debug("Retrieve first non blank value");
    String result = null;
    for (@Nullable String value : values) {
      if (value != null && !value.isBlank()) {
        result = value;
        break;
      }
    }
    log.debug("First non blank value retrieved: '{}'", result);
    return result;
  }

  public static @Nullable OffsetDateTime convertInstantToOffsetDateTime(@Nullable Instant instant) {
    log.debug("Convert Instant: '{}' to OffsetDateTime", instant);
    OffsetDateTime result = null;
    if (instant != null) {
      result = instant.atOffset(ZoneOffset.UTC);
    }
    log.debug("OffsetDateTime converted: '{}'", result);
    return result;
  }

  public static OffsetDateTime convertInstantToOffsetDateTime(long instantInMillis) {
    log.debug("Convert Instant: '{}' to OffsetDateTime", instantInMillis);
    OffsetDateTime result = Instant.ofEpochMilli(instantInMillis).atOffset(ZoneOffset.UTC);
    log.debug("OffsetDateTime converted: '{}'", result);
    return result;
  }

  private static Path createFilePath(String folder, String fileName) throws IOException {
    Path base = Paths.get(folder).toAbsolutePath().normalize();
    Path filePath = base.resolve(fileName).normalize();
    if (!base.equals(filePath.getParent())) {
      throw new IllegalArgumentException("Invalid file name: '" + fileName + "'");
    }
    Files.createDirectories(base);
    return filePath;
  }

  private static String createFile(Path filePath) throws IOException {
    return Files.createFile(filePath).toString();
  }
}
