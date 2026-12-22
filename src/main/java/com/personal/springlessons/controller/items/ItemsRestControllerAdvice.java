package com.personal.springlessons.controller.items;

import com.personal.springlessons.exception.items.DuplicatedItemsException;
import com.personal.springlessons.model.dto.response.DuplicatedItemsAdditionalDetailsDTO;
import com.personal.springlessons.model.dto.response.DuplicatedItemsResponseDTO;
import com.personal.springlessons.model.lov.DomainCategory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = ItemsRestController.class)
public class ItemsRestControllerAdvice {

  private static final Logger log = LoggerFactory.getLogger(ItemsRestControllerAdvice.class);

  @ExceptionHandler(DuplicatedItemsException.class)
  public ResponseEntity<DuplicatedItemsResponseDTO> handleDuplicatedItemsException(
      DuplicatedItemsException exception) {
    log.error("Duplicated items exception", exception);
    DuplicatedItemsResponseDTO result = new DuplicatedItemsResponseDTO();
    DuplicatedItemsAdditionalDetailsDTO details = new DuplicatedItemsAdditionalDetailsDTO();
    result.setCategory(DomainCategory.ITEMS);
    result.setMessage(exception.getMessage());
    details.setDuplicatedBarcodes(exception.getDuplicatedBarcodes());
    details.setExistingBarcodes(exception.getExistingBarcodes());
    result.setAdditionalData(details);
    return ResponseEntity.status(HttpStatus.CONFLICT).body(result);
  }
}
