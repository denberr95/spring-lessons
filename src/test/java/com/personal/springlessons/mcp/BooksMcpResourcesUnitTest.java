package com.personal.springlessons.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;

import com.personal.springlessons.model.dto.DownloadFileDTO;
import com.personal.springlessons.service.books.BooksService;
import com.personal.springlessons.util.Constants;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import io.modelcontextprotocol.spec.McpSchema.ReadResourceResult;
import io.modelcontextprotocol.spec.McpSchema.TextResourceContents;

@ExtendWith(MockitoExtension.class)
class BooksMcpResourcesUnitTest {

  @Mock
  private BooksService booksService;

  @InjectMocks
  private BooksMcpResources booksMcpResources;

  @Test
  void givenBooks_whenReadBooksCsv_thenReturnTheCsvFileAsText() {
    String csv = "\"GENRE\",\"NAME\"\n\"NOIR\",\"Città\"\n";
    DownloadFileDTO file = new DownloadFileDTO();
    file.setFileName("books.csv");
    file.setContent(csv.getBytes(StandardCharsets.UTF_8));
    when(this.booksService.download()).thenReturn(file);

    ReadResourceResult result = this.booksMcpResources.booksCsv();

    TextResourceContents contents = (TextResourceContents) result.contents().getFirst();
    assertEquals(Constants.MCP_RESOURCE_BOOKS_CSV, contents.uri());
    assertEquals(Constants.MEDIA_TYPE_TEXT_CSV, contents.mimeType());
    assertEquals(csv, contents.text());
  }
}
