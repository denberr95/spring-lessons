package com.personal.springlessons.mcp;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import com.personal.springlessons.model.dto.DownloadFileDTO;
import com.personal.springlessons.service.books.BooksService;
import com.personal.springlessons.util.Constants;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.annotation.McpResource;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

import io.modelcontextprotocol.spec.McpSchema.ReadResourceResult;
import io.modelcontextprotocol.spec.McpSchema.TextResourceContents;

/** MCP resources on the books: the CSV export of the REST API, with the same scope. */
@Component
public class BooksMcpResources {

  private static final Logger log = LoggerFactory.getLogger(BooksMcpResources.class);

  private final BooksService booksService;

  public BooksMcpResources(BooksService booksService) {
    this.booksService = booksService;
  }

  @PreAuthorize(value = "hasAuthority('SCOPE_books:download')")
  @McpResource(uri = Constants.MCP_RESOURCE_BOOKS_CSV, name = "books-csv",
      title = "Books CSV export",
      description = "All the books of the catalogue as a CSV file, the same file that the "
          + "REST API downloads.",
      mimeType = Constants.MEDIA_TYPE_TEXT_CSV)
  public ReadResourceResult booksCsv() {
    log.info("Called MCP resource to download books");
    DownloadFileDTO file = this.booksService.download();
    String content = new String(Objects.requireNonNull(file.getContent()), StandardCharsets.UTF_8);
    TextResourceContents contents =
        TextResourceContents.builder(Constants.MCP_RESOURCE_BOOKS_CSV, content)
            .mimeType(Constants.MEDIA_TYPE_TEXT_CSV).build();
    return ReadResourceResult.builder(List.of(contents)).build();
  }
}
