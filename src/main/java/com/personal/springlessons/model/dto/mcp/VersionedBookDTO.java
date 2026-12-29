package com.personal.springlessons.model.dto.mcp;

import com.personal.springlessons.model.dto.BookDTO;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A book returned by the MCP tools, with its version: the REST API sends the version in the
 * {@code ETag} header, and the tools that change a book need it as the REST API needs
 * {@code If-Match}.
 *
 * @param book the book
 * @param version the version of the book
 */
public record VersionedBookDTO(@Schema(description="The book")BookDTO book,@Schema(description="Version of the book: pass it to update_book and delete_book")String version){}
