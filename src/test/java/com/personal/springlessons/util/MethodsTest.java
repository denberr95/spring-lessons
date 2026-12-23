package com.personal.springlessons.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import com.personal.springlessons.exception.InvalidUUIDException;
import com.personal.springlessons.model.lov.DomainCategory;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.info.GitProperties;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

class MethodsTest {

  static Stream<Arguments> methodSourceFileNameData() {
    String formattedDate = Methods.dateTimeFormatter(Constants.S_DATE_TIME_FORMAT_1,
        LocalDateTime.now(ZoneOffset.UTC));
    return Stream.of(Arguments.of("report", ".pdf", true, "report_" + formattedDate + ".pdf"),
        Arguments.of("image", ".png", false, "image.png"));
  }

  static Stream<Arguments> methodSourceCheckFileType() {
    return Stream.of(Arguments.of("document.pdf", List.of(".pdf", ".txt"), true),
        Arguments.of("report.txt", List.of(".pdf", ".txt"), true),
        Arguments.of("image.jpg", List.of(".pdf", ".txt"), false),
        Arguments.of("archive.zip", List.of(".zip"), true),
        Arguments.of("presentation.ppt", List.of(), false));
  }

  @ParameterizedTest
  @CsvSource({"1.0.0, v1.0.0", ", vnull", "'', v"})
  void givenGitProperties_whenGetApplicationVersion_thenReturnFormattedVersion(String buildVersion,
      String expectedVersion) {
    GitProperties gitProperties = mock(GitProperties.class);
    when(gitProperties.get("build.version")).thenReturn(buildVersion);
    String version = Methods.getApplicationVersion(gitProperties);
    assertEquals(expectedVersion, version);
  }

  @Test
  void givenValidId_whenIdValidation_thenReturnValidUUID() {
    UUID actual = UUID.randomUUID();
    UUID expected = Methods.idValidation(actual.toString());
    assertEquals(expected, actual);
  }

  @Test
  void givenInvalidId_whenIdValidation_thenThrowInvalidUUIDException() {
    assertThrows(InvalidUUIDException.class, () -> {
      Methods.idValidation("fakeId");
    });
  }

  @Test
  void givenNullId_whenIdValidation_thenThrowInvalidUUIDException() {
    assertThrows(InvalidUUIDException.class, () -> {
      Methods.idValidation(null);
    });
  }

  @Test
  void giveValidUri_whenRetrieveDomainCategory_thenReturnSpecificDomainCategory() {
    DomainCategory actual = Methods.retrieveDomainCategory("/spring-app/books");
    assertEquals(DomainCategory.BOOKS, actual);
  }

  @Test
  void givenInvalidUri_whenRetrieveDomainCategory_thenReturnDefaultDomainCategory() {
    DomainCategory actual = Methods.retrieveDomainCategory("/fake-uri");
    assertEquals(DomainCategory.NA, actual);
  }

  @Test
  void givenDateTimeFormat_whenDateTimeTransformer_thenReturnDateTimeFormatter() {
    String format = "yyyy-MM-dd HH:mm:ss";
    LocalDateTime ldt = LocalDateTime.of(9999, 12, 31, 12, 30, 00);
    String expected = "9999-12-31 12:30:00";
    String actual = Methods.dateTimeFormatter(format, ldt);
    assertEquals(expected, actual);
  }

  @ParameterizedTest
  @MethodSource("methodSourceFileNameData")
  void givenFileMetadata_whenGenerateFileName_thenReturnFileName(String name, String fileExtension,
      boolean useTimestamp, String expectedResult) {
    String result = Methods.generateFileName(name, fileExtension, useTimestamp);
    assertEquals(expectedResult, result);
  }

  @ParameterizedTest
  @MethodSource("methodSourceCheckFileType")
  void givenFileName_whenCheckIsValid_thenReturnIsValid(String fiileName, List<String> fileTypes,
      boolean expectedResult) {
    boolean actual = Methods.isValidFileType(fiileName, fileTypes);
    assertEquals(expectedResult, actual);
  }

  @Test
  void givenSize_whenCreateTotalRecordKey_thenReturnMap() {
    int total = 42;
    MultiValueMap<String, String> headers = Methods.addTotalRecord(total);
    assertThat(headers).containsKey(Constants.S_X_TOTAL_RECORDS);
    assertThat(headers.getFirst(Constants.S_X_TOTAL_RECORDS)).isEqualTo(String.valueOf(total));
  }

  @Test
  void givenVersion_whenCreateETagKey_thenReturnMap() {
    Long version = 5L;
    MultiValueMap<String, String> headers = Methods.addEtag(version);
    assertThat(headers).containsKey(Constants.S_ETAG);
    assertThat(headers.getFirst(Constants.S_ETAG))
        .isEqualTo(Constants.S_DOUBLE_QUOTE + version + Constants.S_DOUBLE_QUOTE);
  }

  @Test
  void givenPopulatedMap_whenRetrieveETagValue_thenReturnValue() {
    String version = "ABC";
    MultiValueMap<String, String> headers = new LinkedMultiValueMap<>();
    headers.add(Constants.S_ETAG, Constants.S_DOUBLE_QUOTE + version + Constants.S_DOUBLE_QUOTE);

    String extracted = Methods.getEtag(headers);
    assertThat(extracted).isEqualTo(version);
  }

  @Test
  void givenStringEtag_whenRetrieveETagValue_thenReturnValue() {
    String version = "ABC";
    String actual = Methods.getEtag("\"ABC\"");
    assertThat(actual).isEqualTo(version);
  }

  @Test
  void givenOnlyNulls_whenFirstNonBlank_thenReturnNull() {
    String[] values = {null, null};
    String result = Methods.firstNonBlank(values);
    assertNull(result);
  }

  @Test
  void givenOnlyBlankValues_whenFirstNonBlank_thenReturnNull() {
    String[] values = {"", "   ", "\t", "\n"};
    String result = Methods.firstNonBlank(values);
    assertNull(result);
  }

  @Test
  void givenSingleNonBlankValue_whenFirstNonBlank_thenReturnValue() {
    String[] values = {"value"};
    String result = Methods.firstNonBlank(values);
    assertEquals("value", result);
  }


  @Test
  void givenNullAndBlankBeforeNonBlank_whenFirstNonBlank_thenReturnFirstNonBlank() {
    String[] values = {null, "", "   ", "first", "second"};
    String result = Methods.firstNonBlank(values);
    assertEquals("first", result);
  }

  @Test
  void givenMultipleNonBlankValues_whenFirstNonBlank_thenReturnFirst() {
    String[] values = {"one", "two", "three"};
    String result = Methods.firstNonBlank(values);
    assertEquals("one", result);
  }

  @Test
  void givenValidInstantInMillis_whenConvertInstantToOffsetDateTime_thenReturnCorrectOffsetDateTime() {
    long instantInMillis = Instant.parse("9999-12-31T12:30:00Z").toEpochMilli();
    OffsetDateTime result = Methods.convertInstantToOffsetDateTime(instantInMillis);
    assertNotNull(result, "Result should not be null");
    assertEquals(Instant.ofEpochMilli(instantInMillis).atOffset(ZoneOffset.UTC), result,
        "OffsetDateTime should match converted instant");
  }

  @Test
  void givenFileName_whenCreateFile_thenCreateFileInsideFolder(@TempDir Path tempDir)
      throws IOException {
    Path folder = tempDir.resolve("csv");

    String file = Methods.createFile(folder.toString(), "order_12345678", ".csv", false);

    assertEquals(folder.resolve("order_12345678.csv").toAbsolutePath().toString(), file);
    assertThat(Path.of(file)).exists();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"../outside", "../../outside", "sub/../../outside", "sub/inside", "/tmp/outside"})
  void givenFileNameOutsideFolder_whenCreateFile_thenThrowIllegalArgumentException(String name,
      @TempDir Path tempDir) throws IOException {
    Path folder = tempDir.resolve("csv");

    assertThrows(IllegalArgumentException.class,
        () -> Methods.createFile(folder.toString(), name, ".csv", false));
    try (var files = Files.walk(tempDir)) {
      assertThat(files.filter(Files::isRegularFile)).isEmpty();
    }
  }


  private static DataIntegrityViolationException buildViolation(String constraintName) {
    ConstraintViolationException violation =
        new ConstraintViolationException("violation", new SQLException(), constraintName);
    return new DataIntegrityViolationException("could not execute statement",
        new IllegalStateException("wrapper", violation));
  }

  @ParameterizedTest
  @ValueSource(strings = {"uk_books_name_pub_date_pages", "UK_BOOKS_NAME_PUB_DATE_PAGES"})
  void givenNestedConstraintViolation_whenIsConstraintViolation_thenTrue(String constraintName) {
    assertThat(Methods.isConstraintViolation(buildViolation(constraintName),
        "uk_books_name_pub_date_pages")).isTrue();
  }

  @Test
  void givenOtherConstraintName_whenIsConstraintViolation_thenFalse() {
    assertThat(Methods.isConstraintViolation(buildViolation("uk_items_barcode"),
        "uk_books_name_pub_date_pages")).isFalse();
  }

  @Test
  void givenConstraintViolationWithoutName_whenIsConstraintViolation_thenFalse() {
    assertThat(Methods.isConstraintViolation(buildViolation(null), "uk_books_name_pub_date_pages"))
        .isFalse();
  }

  @Test
  void givenExceptionWithoutCause_whenIsConstraintViolation_thenFalse() {
    assertThat(Methods.isConstraintViolation(new IllegalStateException("no cause"),
        "uk_books_name_pub_date_pages")).isFalse();
  }
}
