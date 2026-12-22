package com.personal.springlessons.model.dto.response;

import java.util.Objects;

public class DuplicatedItemsResponseDTO extends BaseErrorResponseDTO {

  private DuplicatedItemsAdditionalDetailsDTO additionalData;

  public DuplicatedItemsResponseDTO() {
    // no-args constructor for Jackson deserialization
  }

  public DuplicatedItemsAdditionalDetailsDTO getAdditionalData() {
    return this.additionalData;
  }

  public void setAdditionalData(DuplicatedItemsAdditionalDetailsDTO additionalData) {
    this.additionalData = additionalData;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o)
      return true;
    if (!(o instanceof DuplicatedItemsResponseDTO that))
      return false;
    if (!super.equals(o))
      return false;
    return Objects.equals(this.additionalData, that.additionalData);
  }

  @Override
  public int hashCode() {
    return Objects.hash(super.hashCode(), this.additionalData);
  }

  @Override
  public String toString() {
    return "DuplicatedItemsResponseDTO{" + super.toString() + ", additionalData="
        + this.additionalData + '}';
  }
}
