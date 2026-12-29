package com.personal.springlessons.mcp;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;

import com.personal.springlessons.config.AppPropertiesConfig;
import com.personal.springlessons.exception.books.CSVContentValidationException;
import com.personal.springlessons.model.dto.BookDTO;
import com.personal.springlessons.model.dto.InvalidCsvDTO;
import com.personal.springlessons.model.dto.mcp.VersionedBookDTO;
import com.personal.springlessons.model.dto.platformhistory.GetBookHistoryRequest;
import com.personal.springlessons.model.dto.platformhistory.GetBookHistoryResponse;
import com.personal.springlessons.model.dto.wrapper.BooksWrapperDTO;
import com.personal.springlessons.model.lov.Channel;
import com.personal.springlessons.model.lov.Genre;
import com.personal.springlessons.service.books.BooksService;
import com.personal.springlessons.util.Methods;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

import io.modelcontextprotocol.spec.McpSchema.CallToolResult;

/**
 * MCP tools on the books: the same operations as the REST API, with the same scopes, plus the
 * history of a book. A tool that fails sends the error to the client as a tool result.
 */
@Component
public class BooksMcpTools {

  private static final Logger log = LoggerFactory.getLogger(BooksMcpTools.class);

  static final String GENRE_DESCRIPTION =
      "Genre of the book: Noir, Fantasy, Science Fiction, Mystery, Romance or Not Available";
  private static final String ID_DESCRIPTION = "Id of the book, a UUID";
  private static final String VERSION_DESCRIPTION =
      "Current version of the book, as get_book returns it, or * to skip the check";
  /** Header row of the CSV import, with the column names that {@code BookCsv} binds. */
  private static final List<String> CSV_COLUMNS =
      List.of("NAME", "NUMBER_OF_PAGES", "PUBLICATION_DATE", "GENRE");
  /** A valid row of the CSV import, in the order of {@link #CSV_COLUMNS}. */
  private static final List<String> CSV_EXAMPLE_ROW =
      List.of("Dune", "412", "1965-08-01", "SCIENCE_FICTION");

  private final BooksService booksService;
  private final Validator validator;
  private final AppPropertiesConfig appPropertiesConfig;

  public BooksMcpTools(BooksService booksService, Validator validator,
      AppPropertiesConfig appPropertiesConfig) {
    this.booksService = booksService;
    this.validator = validator;
    this.appPropertiesConfig = appPropertiesConfig;
  }

  @PreAuthorize(value = "hasAuthority('SCOPE_books:get')")
  @McpTool(name = "list_books", title = "List books",
      description = "Lists all the books of the catalogue.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false,
          openWorldHint = false))
  public List<BookDTO> listBooks() {
    log.info("Called MCP tool to retrieve all books");
    return Objects.requireNonNull(this.booksService.getAll().getBookDTOs());
  }

  @PreAuthorize(value = "hasAuthority('SCOPE_books:get')")
  @McpTool(name = "get_book", title = "Get book",
      description = "Returns a book with its version, which update_book and delete_book need.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false,
          openWorldHint = false))
  public VersionedBookDTO getBook(@McpToolParam(description = ID_DESCRIPTION) String id) {
    log.info("Called MCP tool to retrieve book: '{}'", id);
    return toVersionedBook(this.booksService.getById(id));
  }

  @PreAuthorize(value = "hasAuthority('SCOPE_books:save')")
  @McpTool(name = "create_book", title = "Create book",
      description = "Creates a book. It fails when a book with the same name, publication date "
          + "and number of pages already exists.",
      annotations = @McpTool.McpAnnotations(destructiveHint = false, openWorldHint = false))
  public VersionedBookDTO createBook(
      @McpToolParam(description = "Name of the book, from 1 to 100 characters") String name,
      @McpToolParam(description = "Number of pages, at least 1") Integer numberOfPages,
      @McpToolParam(
          description = "Publication date, in the format yyyy-MM-dd") String publicationDate,
      @McpToolParam(description = GENRE_DESCRIPTION) String genre) {
    log.info("Called MCP tool to create new book");
    BookDTO book = this.validBook(name, numberOfPages, publicationDate, genre);
    return toVersionedBook(this.booksService.save(book, Channel.MCP));
  }

  @PreAuthorize(value = "hasAuthority('SCOPE_books:update')")
  @McpTool(name = "update_book", title = "Update book",
      description = "Replaces every field of a book. It fails when the version is not the "
          + "current one: read the book again with get_book.",
      annotations = @McpTool.McpAnnotations(idempotentHint = true, openWorldHint = false))
  public VersionedBookDTO updateBook(@McpToolParam(description = ID_DESCRIPTION) String id,
      @McpToolParam(description = VERSION_DESCRIPTION) String version,
      @McpToolParam(description = "Name of the book, from 1 to 100 characters") String name,
      @McpToolParam(description = "Number of pages, at least 1") Integer numberOfPages,
      @McpToolParam(
          description = "Publication date, in the format yyyy-MM-dd") String publicationDate,
      @McpToolParam(description = GENRE_DESCRIPTION) String genre) {
    log.info("Called MCP tool to update book: '{}'", id);
    BookDTO book = this.validBook(name, numberOfPages, publicationDate, genre);
    return toVersionedBook(this.booksService.update(id, book, Channel.MCP, version));
  }

  @PreAuthorize(value = "hasAuthority('SCOPE_books:delete')")
  @McpTool(name = "delete_book", title = "Delete book",
      description = "Deletes a book. It fails when the version is not the current one: read the "
          + "book again with get_book.",
      annotations = @McpTool.McpAnnotations(idempotentHint = true, openWorldHint = false))
  public String deleteBook(@McpToolParam(description = ID_DESCRIPTION) String id,
      @McpToolParam(description = VERSION_DESCRIPTION) String version) {
    log.info("Called MCP tool to delete book: '{}'", id);
    this.booksService.delete(id, version);
    return String.format("Book '%s' deleted", id);
  }

  @PreAuthorize(value = "hasAuthority('SCOPE_books:get')")
  @McpTool(name = "get_book_history", title = "Get book history",
      description = "Returns the revisions of a book, also when it is deleted: who changed it, "
          + "when, and its fields after each change. The history keeps the last 10 days.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false,
          openWorldHint = false))
  public GetBookHistoryResponse getBookHistory(
      @McpToolParam(description = ID_DESCRIPTION) String id) {
    log.info("Called MCP tool to retrieve the history of book: '{}'", id);
    GetBookHistoryRequest request = new GetBookHistoryRequest();
    request.setBookId(id);
    return this.booksService.getBookHistory(request);
  }

  @PreAuthorize(value = "hasAuthority('SCOPE_books:upload')")
  @McpTool(name = "import_books_csv", title = "Import books from CSV",
      description = "Imports books from the content of a CSV file, in the format that the "
          + "server instructions describe. It imports every row or none: when a row is invalid, "
          + "the result lists the invalid rows, and when the file has no book, the result "
          + "describes the format.",
      annotations = @McpTool.McpAnnotations(destructiveHint = false, openWorldHint = false))
  public CallToolResult importBooksCsv(
      @McpToolParam(description = "Name of the file, with the .csv extension") String fileName,
      @McpToolParam(description = "Content of the CSV file: a header row with the columns NAME, "
          + "NUMBER_OF_PAGES, PUBLICATION_DATE and GENRE, then one row per book") String csvContent) {
    log.info("Called MCP tool to upload csv books: '{}'", fileName);
    int imported;
    try {
      imported = this.booksService.upload(Channel.MCP, fileName, csvContent);
    } catch (CSVContentValidationException e) {
      return CallToolResult.builder().isError(true)
          .addTextContent(e.getMessage() + System.lineSeparator() + describeRows(e.getRows()))
          .build();
    }
    if (imported == 0) {
      // A file in another format, such as one separated by commas, reads as empty lines.
      return CallToolResult.builder().isError(true)
          .addTextContent(String.format("File '%s' has no book. %s", fileName, describeCsvFormat()))
          .build();
    }
    return CallToolResult.builder()
        .addTextContent(String.format("File '%s' imported: %d books", fileName, imported)).build();
  }

  /** The CSV format of the import, from the CSV settings of the application. */
  private String describeCsvFormat() {
    AppPropertiesConfig.CsvMetadata csvMetadata = this.appPropertiesConfig.getCsvMetadata();
    String separator = String.valueOf(csvMetadata.getColumnSeparator());
    String quote = String.valueOf(csvMetadata.getQuoteCharacter());
    return String.format(
        "Separate the columns with %s and put every value between %s, as in:%n%s%n%s", separator,
        quote, csvRow(CSV_COLUMNS, separator, quote), csvRow(CSV_EXAMPLE_ROW, separator, quote));
  }

  private static String csvRow(List<String> values, String separator, String quote) {
    return values.stream().map(value -> quote + value + quote)
        .collect(Collectors.joining(separator));
  }

  private BookDTO validBook(String name, Integer numberOfPages, String publicationDate,
      String genre) {
    BookDTO book =
        new BookDTO(null, name, numberOfPages, parseDate(publicationDate), Genre.fromString(genre));
    Set<ConstraintViolation<BookDTO>> violations = this.validator.validate(book);
    if (!violations.isEmpty()) {
      throw new ConstraintViolationException(violations);
    }
    return book;
  }

  private static LocalDate parseDate(String value) {
    try {
      return LocalDate.parse(value);
    } catch (DateTimeParseException e) {
      throw new IllegalArgumentException(
          String.format("Publication date '%s' is not a date in the format yyyy-MM-dd", value), e);
    }
  }

  private static VersionedBookDTO toVersionedBook(BooksWrapperDTO result) {
    return new VersionedBookDTO(Objects.requireNonNull(result.getBookDTO()),
        Objects.requireNonNull(Methods.getEtag(Objects.requireNonNull(result.getHttpHeaders()))));
  }

  private static String describeRows(List<InvalidCsvDTO> rows) {
    return rows.stream()
        .map(row -> "Row " + row.getRow() + ": "
            + Objects.requireNonNull(row.getValidations()).stream()
                .map(validation -> validation.getField() + " '" + validation.getValue() + "' "
                    + validation.getMessage())
                .collect(Collectors.joining("; ")))
        .collect(Collectors.joining(System.lineSeparator()));
  }
}
