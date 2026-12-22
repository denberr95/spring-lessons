package com.personal.springlessons.exception.items;

import java.util.List;

public class DuplicatedItemsException extends RuntimeException {

  private static final long serialVersionUID = 1L;
  private final List<String> duplicatedBarcodes;
  private final List<String> existingBarcodes;

  public DuplicatedItemsException(List<String> duplicatedBarcodes, List<String> existingBarcodes) {
    super(String.format(
        "Items rejected: barcodes repeated in the request %s, barcodes that already exist %s",
        duplicatedBarcodes, existingBarcodes));
    this.duplicatedBarcodes = List.copyOf(duplicatedBarcodes);
    this.existingBarcodes = List.copyOf(existingBarcodes);
  }

  public static long getSerialversionuid() {
    return serialVersionUID;
  }

  public List<String> getDuplicatedBarcodes() {
    return this.duplicatedBarcodes;
  }

  public List<String> getExistingBarcodes() {
    return this.existingBarcodes;
  }
}
