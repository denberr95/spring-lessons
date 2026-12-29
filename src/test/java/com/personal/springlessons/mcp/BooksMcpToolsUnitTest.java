package com.personal.springlessons.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import com.personal.springlessons.config.AppPropertiesConfig;
import com.personal.springlessons.exception.books.CSVContentValidationException;
import com.personal.springlessons.exception.books.InvalidFileTypeException;
import com.personal.springlessons.model.dto.BookDTO;
import com.personal.springlessons.model.dto.CsvRowValidationDTO;
import com.personal.springlessons.model.dto.InvalidCsvDTO;
import com.personal.springlessons.model.dto.mcp.VersionedBookDTO;
import com.personal.springlessons.model.dto.platformhistory.GetBookHistoryRequest;
import com.personal.springlessons.model.dto.platformhistory.GetBookHistoryResponse;
import com.personal.springlessons.model.dto.wrapper.BooksWrapperDTO;
import com.personal.springlessons.model.lov.Channel;
import com.personal.springlessons.model.lov.Genre;
import com.personal.springlessons.service.books.BooksService;
import com.personal.springlessons.util.Methods;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;

@ExtendWith(MockitoExtension.class)
class BooksMcpToolsUnitTest {

  private static final String ID = "8f5d8d6e-7b0a-4c1e-9d2f-3a4b5c6d7e8f";
  private static final String NAME = "Dune";
  private static final String DATE = "1965-08-01";

  private static ValidatorFactory validatorFactory;

  @Mock
  private BooksService booksService;

  private BooksMcpTools booksMcpTools;

  @BeforeAll
  static void setUpValidator() {
    validatorFactory = Validation.buildDefaultValidatorFactory();
  }

  @AfterAll
  static void tearDownValidator() {
    validatorFactory.close();
  }

  @BeforeEach
  void setUp() {
    Validator validator = validatorFactory.getValidator();
    AppPropertiesConfig appPropertiesConfig = new AppPropertiesConfig();
    appPropertiesConfig.setCsvMetadata(new AppPropertiesConfig.CsvMetadata());
    this.booksMcpTools = new BooksMcpTools(this.booksService, validator, appPropertiesConfig);
  }

  private static BookDTO book() {
    return new BookDTO(ID, NAME, 412, LocalDate.parse(DATE), Genre.SCIENCE_FICTION);
  }

  private static BooksWrapperDTO wrapper(BookDTO book, long version) {
    BooksWrapperDTO wrapper = new BooksWrapperDTO();
    wrapper.setBookDTO(book);
    wrapper.setHttpHeaders(Methods.addEtag(version));
    return wrapper;
  }

  private static String text(CallToolResult result) {
    return ((TextContent) result.content().getFirst()).text();
  }

  @Test
  void givenGenreDescription_whenRead_thenListEveryGenre() {
    Arrays.stream(Genre.values())
        .forEach(genre -> assertTrue(BooksMcpTools.GENRE_DESCRIPTION.contains(genre.getValue()),
            genre::getValue));
  }

  @Test
  void givenBooks_whenListBooks_thenReturnTheBooks() {
    BooksWrapperDTO wrapper = new BooksWrapperDTO();
    wrapper.setBookDTOs(List.of(book()));
    when(this.booksService.getAll()).thenReturn(wrapper);

    assertEquals(List.of(book()), this.booksMcpTools.listBooks());
  }

  @Test
  void givenBook_whenGetBook_thenReturnTheBookWithItsVersion() {
    when(this.booksService.getById(ID)).thenReturn(wrapper(book(), 3L));

    VersionedBookDTO result = this.booksMcpTools.getBook(ID);

    assertEquals(book(), result.book());
    assertEquals("3", result.version());
  }

  @Test
  void givenValidBook_whenCreateBook_thenSaveItOnTheMcpChannel() {
    when(this.booksService.save(any(BookDTO.class), eq(Channel.MCP)))
        .thenReturn(wrapper(book(), 0L));

    VersionedBookDTO result =
        this.booksMcpTools.createBook(NAME, 412, DATE, Genre.SCIENCE_FICTION.getValue());

    ArgumentCaptor<BookDTO> saved = ArgumentCaptor.forClass(BookDTO.class);
    verify(this.booksService).save(saved.capture(), eq(Channel.MCP));
    assertEquals(new BookDTO(null, NAME, 412, LocalDate.parse(DATE), Genre.SCIENCE_FICTION),
        saved.getValue());
    assertEquals("0", result.version());
  }

  @Test
  void givenInvalidFields_whenCreateBook_thenThrowConstraintViolationException() {
    String genre = Genre.NOIR.getValue();

    ConstraintViolationException exception = assertThrows(ConstraintViolationException.class,
        () -> this.booksMcpTools.createBook("", 0, DATE, genre));

    assertFalse(exception.getConstraintViolations().isEmpty());
    verifyNoInteractions(this.booksService);
  }

  @ParameterizedTest
  @ValueSource(strings = {"2026-13-01", "01/08/1965", ""})
  void givenInvalidDate_whenCreateBook_thenThrowIllegalArgumentException(String date) {
    String genre = Genre.NOIR.getValue();

    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
        () -> this.booksMcpTools.createBook(NAME, 412, date, genre));

    assertTrue(exception.getMessage().contains("yyyy-MM-dd"));
    verifyNoInteractions(this.booksService);
  }

  @Test
  void givenUnknownGenre_whenCreateBook_thenThrowIllegalArgumentException() {
    assertThrows(IllegalArgumentException.class,
        () -> this.booksMcpTools.createBook(NAME, 412, DATE, "Horror"));
    verifyNoInteractions(this.booksService);
  }

  @Test
  void givenValidBook_whenUpdateBook_thenUpdateItWithTheVersion() {
    when(this.booksService.update(eq(ID), any(BookDTO.class), eq(Channel.MCP), eq("2")))
        .thenReturn(wrapper(book(), 3L));

    VersionedBookDTO result =
        this.booksMcpTools.updateBook(ID, "2", NAME, 412, DATE, Genre.SCIENCE_FICTION.getValue());

    assertEquals("3", result.version());
  }

  @Test
  void givenInvalidFields_whenUpdateBook_thenThrowConstraintViolationException() {
    String genre = Genre.NOIR.getValue();

    assertThrows(ConstraintViolationException.class,
        () -> this.booksMcpTools.updateBook(ID, "2", "", 412, DATE, genre));
    verifyNoInteractions(this.booksService);
  }

  @Test
  void givenBook_whenDeleteBook_thenDeleteItWithTheVersion() {
    String result = this.booksMcpTools.deleteBook(ID, "*");

    verify(this.booksService).delete(ID, "*");
    assertTrue(result.contains(ID));
  }

  @Test
  void givenBook_whenGetBookHistory_thenAskTheHistoryOfTheBook() {
    GetBookHistoryResponse response = new GetBookHistoryResponse();
    when(this.booksService.getBookHistory(any(GetBookHistoryRequest.class))).thenReturn(response);

    assertSame(response, this.booksMcpTools.getBookHistory(ID));

    ArgumentCaptor<GetBookHistoryRequest> request =
        ArgumentCaptor.forClass(GetBookHistoryRequest.class);
    verify(this.booksService).getBookHistory(request.capture());
    assertEquals(ID, request.getValue().getBookId());
  }

  @Test
  void givenValidCsv_whenImportBooksCsv_thenReturnTheImportedBooks() {
    when(this.booksService.upload(Channel.MCP, "books.csv", "content")).thenReturn(2);

    CallToolResult result = this.booksMcpTools.importBooksCsv("books.csv", "content");

    assertNotEquals(Boolean.TRUE, result.isError());
    assertEquals("File 'books.csv' imported: 2 books", text(result));
  }

  @Test
  void givenCsvWithoutBooks_whenImportBooksCsv_thenReturnAnErrorThatDescribesTheFormat() {
    when(this.booksService.upload(Channel.MCP, "books.csv", "a,b")).thenReturn(0);

    CallToolResult result = this.booksMcpTools.importBooksCsv("books.csv", "a,b");

    assertTrue(result.isError());
    String text = text(result);
    assertTrue(text.startsWith("File 'books.csv' has no book."), text);
    assertTrue(text.contains("'NAME';'NUMBER_OF_PAGES';'PUBLICATION_DATE';'GENRE'"), text);
    assertTrue(text.contains("'Dune';'412';'1965-08-01';'SCIENCE_FICTION'"), text);
  }

  @Test
  void givenInvalidRows_whenImportBooksCsv_thenReturnAnErrorWithTheRows() {
    CsvRowValidationDTO validation = new CsvRowValidationDTO();
    validation.setField("name");
    validation.setValue("");
    validation.setMessage("Cannot be null or empty");
    InvalidCsvDTO row = new InvalidCsvDTO();
    row.setRow(1);
    row.setValidations(List.of(validation));
    when(this.booksService.upload(Channel.MCP, "books.csv", "content"))
        .thenThrow(new CSVContentValidationException("books.csv", List.of(row)));

    CallToolResult result = this.booksMcpTools.importBooksCsv("books.csv", "content");

    assertTrue(result.isError());
    assertEquals("CSV file: books.csv is invalid" + System.lineSeparator()
        + "Row 1: name '' Cannot be null or empty", text(result));
  }

  @Test
  void givenInvalidFileName_whenImportBooksCsv_thenPropagateTheException() {
    when(this.booksService.upload(Channel.MCP, "books.txt", "content"))
        .thenThrow(new InvalidFileTypeException("books.txt", List.of(".csv")));

    // Spring AI turns the exception into an error result.
    assertThrows(InvalidFileTypeException.class,
        () -> this.booksMcpTools.importBooksCsv("books.txt", "content"));
  }
}
