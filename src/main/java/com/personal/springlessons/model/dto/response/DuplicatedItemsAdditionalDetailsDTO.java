package com.personal.springlessons.model.dto.response;

import java.util.List;
import java.util.Objects;

public class DuplicatedItemsAdditionalDetailsDTO {

  private List<String> duplicatedBarcodes = List.of();
  private List<String> existingBarcodes = List.of();

  public DuplicatedItemsAdditionalDetailsDTO() {
    // no-args constructor for Jackson deserialization
  }

  public List<String> getDuplicatedBarcodes() {
    return this.duplicatedBarcodes;
  }

  public void setDuplicatedBarcodes(List<String> duplicatedBarcodes) {
    this.duplicatedBarcodes = duplicatedBarcodes;
  }

  public List<String> getExistingBarcodes() {
    return this.existingBarcodes;
  }

  public void setExistingBarcodes(List<String> existingBarcodes) {
    this.existingBarcodes = existingBarcodes;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o)
      return true;
    if (!(o instanceof DuplicatedItemsAdditionalDetailsDTO that))
      return false;
    return Objects.equals(this.duplicatedBarcodes, that.duplicatedBarcodes)
        && Objects.equals(this.existingBarcodes, that.existingBarcodes);
  }

  @Override
  public int hashCode() {
    return Objects.hash(this.duplicatedBarcodes, this.existingBarcodes);
  }

  @Override
  public String toString() {
    return "DuplicatedItemsAdditionalDetailsDTO{duplicatedBarcodes=" + this.duplicatedBarcodes
        + ", existingBarcodes=" + this.existingBarcodes + '}';
  }
}
