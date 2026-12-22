package com.personal.springlessons.controller.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;

import com.personal.springlessons.exception.items.DuplicatedItemsException;
import com.personal.springlessons.model.dto.response.DuplicatedItemsResponseDTO;
import com.personal.springlessons.model.lov.DomainCategory;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class ItemsRestControllerAdviceTest {

  private final ItemsRestControllerAdvice advice = new ItemsRestControllerAdvice();

  @Test
  void givenDuplicatedItemsException_whenHandleException_thenReturnConflict() {
    ResponseEntity<DuplicatedItemsResponseDTO> response =
        this.advice.handleDuplicatedItemsException(
            new DuplicatedItemsException(List.of("DUP-001"), List.of("EXT-001")));

    assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    DuplicatedItemsResponseDTO body = response.getBody();
    assertNotNull(body);
    assertEquals(DomainCategory.ITEMS, body.getCategory());
    assertEquals(List.of("DUP-001"), body.getAdditionalData().getDuplicatedBarcodes());
    assertEquals(List.of("EXT-001"), body.getAdditionalData().getExistingBarcodes());
  }
}
