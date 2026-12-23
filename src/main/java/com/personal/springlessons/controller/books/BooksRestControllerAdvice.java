package com.personal.springlessons.controller.books;

import com.personal.springlessons.exception.books.BookNotFoundException;
import com.personal.springlessons.exception.books.CSVContentValidationException;
import com.personal.springlessons.exception.books.DuplicatedBookException;
import com.personal.springlessons.exception.books.InvalidFileTypeException;
import com.personal.springlessons.model.dto.response.BaseErrorResponseDTO;
import com.personal.springlessons.model.dto.response.BookNotFoundAdditionalDetailsDTO;
import com.personal.springlessons.model.dto.response.BookNotFoundResponseDTO;
import com.personal.springlessons.model.dto.response.DuplicatedBookAdditionalDetailsDTO;
import com.personal.springlessons.model.dto.response.DuplicatedBookResponseDTO;
import com.personal.springlessons.model.dto.response.GenericErrorAdditionalDetailsDTO;
import com.personal.springlessons.model.dto.response.GenericErrorResponseDTO;
import com.personal.springlessons.model.dto.response.InvalidCSVContentAdditionalDetailsDTO;
import com.personal.springlessons.model.dto.response.InvalidCSVContentResponseDTO;
import com.personal.springlessons.model.dto.response.InvalidFileTypeAdditionalDetailsDTO;
import com.personal.springlessons.model.dto.response.InvalidFileTypeResponseDTO;
import com.personal.springlessons.model.lov.DomainCategory;
import com.personal.springlessons.util.Constants;
import com.personal.springlessons.util.Methods;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;

@RestControllerAdvice(assignableTypes = BooksRestController.class)
public class BooksRestControllerAdvice {

  private static final Logger log = LoggerFactory.getLogger(BooksRestControllerAdvice.class);

  @ExceptionHandler(BookNotFoundException.class)
  public ResponseEntity<BookNotFoundResponseDTO> handleBookNotFoundException(
      BookNotFoundException exception) {
    log.error("Book not found exception", exception);
    BookNotFoundResponseDTO result = new BookNotFoundResponseDTO();
    BookNotFoundAdditionalDetailsDTO details = new BookNotFoundAdditionalDetailsDTO();
    details.setId(exception.getId());
    result.setCategory(DomainCategory.BOOKS);
    result.setMessage(exception.getMessage());
    result.setAdditionalData(details);
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(result);
  }

  @ExceptionHandler(DuplicatedBookException.class)
  public ResponseEntity<DuplicatedBookResponseDTO> handleDuplicatedBookException(
      DuplicatedBookException exception) {
    log.error("Duplicated book exception", exception);
    DuplicatedBookResponseDTO result = new DuplicatedBookResponseDTO();
    DuplicatedBookAdditionalDetailsDTO details = new DuplicatedBookAdditionalDetailsDTO();
    result.setCategory(DomainCategory.BOOKS);
    result.setMessage(exception.getMessage());
    details.setOriginalId(exception.getId());
    result.setAdditionalData(details);
    return ResponseEntity.status(HttpStatus.CONFLICT).body(result);
  }

  /**
   * The services check for duplicated books before saving, so the unique constraint fails only when
   * a concurrent request saves the same book in between: answer 409 as for the other duplicates.
   */
  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<BaseErrorResponseDTO> handleDataIntegrityViolationException(
      DataIntegrityViolationException exception, WebRequest webRequest) {
    if (Methods.isConstraintViolation(exception, Constants.DB_CONSTRAINT_UK_BOOKS)) {
      log.error("Duplicated book saved by a concurrent request", exception);
      DuplicatedBookResponseDTO result = new DuplicatedBookResponseDTO();
      result.setCategory(DomainCategory.BOOKS);
      result.setMessage(Constants.ERROR_MSG_DUPLICATED_BOOK);
      return ResponseEntity.status(HttpStatus.CONFLICT).body(result);
    }
    log.error("Data integrity violation exception", exception);
    GenericErrorResponseDTO result = new GenericErrorResponseDTO();
    GenericErrorAdditionalDetailsDTO details = new GenericErrorAdditionalDetailsDTO();
    result.setCategory(Methods.retrieveDomainCategory(webRequest.getDescription(false)));
    result.setMessage("Generic exception !");
    details.setExceptionMessage(exception.getMessage());
    details.setExceptionName(exception.getClass().getName());
    result.setAdditionalData(details);
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(result);
  }

  @ExceptionHandler(InvalidFileTypeException.class)
  public ResponseEntity<InvalidFileTypeResponseDTO> handleInvalidFileTypeException(
      InvalidFileTypeException exception, WebRequest webRequest) {
    log.error("Invalid file type exception", exception);
    InvalidFileTypeResponseDTO result = new InvalidFileTypeResponseDTO();
    InvalidFileTypeAdditionalDetailsDTO details = new InvalidFileTypeAdditionalDetailsDTO();
    result.setCategory(DomainCategory.BOOKS);
    result.setMessage(exception.getMessage());
    details.setFileName(exception.getFileName());
    details.setValidFileTypes(exception.getValidFileTypes());
    result.setAdditionalData(details);
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(result);
  }

  @ExceptionHandler(CSVContentValidationException.class)
  public ResponseEntity<InvalidCSVContentResponseDTO> handleCSVContentValidationException(
      CSVContentValidationException exception, WebRequest webRequest) {
    log.error("CSV content validation exception", exception);
    InvalidCSVContentResponseDTO result = new InvalidCSVContentResponseDTO();
    InvalidCSVContentAdditionalDetailsDTO details = new InvalidCSVContentAdditionalDetailsDTO();
    result.setCategory(DomainCategory.BOOKS);
    result.setMessage(exception.getMessage());
    result.setTotalRows(exception.getRows().size());
    details.setRows(exception.getRows());
    result.setAdditionalData(details);
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(result);
  }
}
