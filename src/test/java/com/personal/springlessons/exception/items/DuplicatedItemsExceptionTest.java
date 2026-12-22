package com.personal.springlessons.exception.items;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class DuplicatedItemsExceptionTest {

  @Test
  void testDuplicatedItemsException() {
    List<String> duplicated = List.of("DUP-001");
    List<String> existing = List.of("EXT-001", "EXT-002");
    DuplicatedItemsException exception = new DuplicatedItemsException(duplicated, existing);
    String expectedMessage = String.format(
        "Items rejected: barcodes repeated in the request %s, barcodes that already exist %s",
        duplicated, existing);
    assertEquals(expectedMessage, exception.getMessage());
    assertEquals(duplicated, exception.getDuplicatedBarcodes());
    assertEquals(existing, exception.getExistingBarcodes());
    assertEquals(1L, DuplicatedItemsException.getSerialversionuid());
  }
}
