package com.personal.springlessons.controller.books;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.sql.SQLException;
import java.util.List;

import com.personal.springlessons.exception.books.BookNotFoundException;
import com.personal.springlessons.exception.books.CSVContentValidationException;
import com.personal.springlessons.exception.books.DuplicatedBookException;
import com.personal.springlessons.exception.books.InvalidFileTypeException;
import com.personal.springlessons.model.dto.response.BaseErrorResponseDTO;
import com.personal.springlessons.model.dto.response.DuplicatedBookResponseDTO;
import com.personal.springlessons.model.dto.response.GenericErrorResponseDTO;
import com.personal.springlessons.util.Constants;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;

class BooksRestControllerAdviceTest {

  private final BooksRestControllerAdvice advice = new BooksRestControllerAdvice();

  private WebRequest createWebRequest() {
    return new ServletWebRequest(new MockHttpServletRequest("GET", "/spring-app/books"));
  }

  @Test
  void givenBookNotFoundException_whenHandleException_thenReturnNotFound() {
    ResponseEntity<?> response =
        this.advice.handleBookNotFoundException(new BookNotFoundException("some-id"));

    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
  }

  @Test
  void givenDuplicatedBookException_whenHandleException_thenReturnConflict() {
    ResponseEntity<?> response = this.advice
        .handleDuplicatedBookException(new DuplicatedBookException("Book Title", "existing-id"));

    assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
  }

  @Test
  void givenInvalidFileTypeException_whenHandleException_thenReturnBadRequest() {
    ResponseEntity<?> response = this.advice.handleInvalidFileTypeException(
        new InvalidFileTypeException("report.txt", List.of(".csv")), this.createWebRequest());

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
  }

  @Test
  void givenCSVContentValidationException_whenHandleException_thenReturnBadRequest() {
    ResponseEntity<?> response = this.advice.handleCSVContentValidationException(
        new CSVContentValidationException("books.csv", List.of()), this.createWebRequest());

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
  }

  private static DataIntegrityViolationException buildViolation(String constraintName) {
    ConstraintViolationException cause = new ConstraintViolationException("violation",
        new SQLException("duplicate key value"), constraintName);
    return new DataIntegrityViolationException("could not execute statement", cause);
  }

  @Test
  void givenBooksUniqueViolation_whenHandleException_thenReturnConflict() {
    ResponseEntity<BaseErrorResponseDTO> response =
        this.advice.handleDataIntegrityViolationException(
            buildViolation(Constants.DB_CONSTRAINT_UK_BOOKS), this.createWebRequest());

    assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    assertInstanceOf(DuplicatedBookResponseDTO.class, response.getBody());
    assertEquals(Constants.ERROR_MSG_DUPLICATED_BOOK, response.getBody().getMessage());
  }

  @Test
  void givenOtherConstraintViolation_whenHandleException_thenReturnInternalServerError() {
    ResponseEntity<BaseErrorResponseDTO> response = this.advice
        .handleDataIntegrityViolationException(buildViolation("fk_other"), this.createWebRequest());

    assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
    assertInstanceOf(GenericErrorResponseDTO.class, response.getBody());
  }
}
