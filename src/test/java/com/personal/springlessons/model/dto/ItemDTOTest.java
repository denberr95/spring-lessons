package com.personal.springlessons.model.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import com.personal.springlessons.util.Constants;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ItemDTOTest {

  private static ValidatorFactory validatorFactory;
  private static Validator validator;

  @BeforeAll
  static void setUp() {
    validatorFactory = Validation.buildDefaultValidatorFactory();
    validator = validatorFactory.getValidator();
  }

  @AfterAll
  static void tearDown() {
    validatorFactory.close();
  }

  private static ItemDTO buildItem(String barcode) {
    ItemDTO item = new ItemDTO();
    item.setName("Item");
    item.setPrice(new BigDecimal("9.99"));
    item.setBarcode(barcode);
    return item;
  }

  @ParameterizedTest
  @ValueSource(strings = {"12345678", "123456789012", "1234567890123", "12345678901234"})
  void givenBarcodeOf8Or12Or13Or14Digits_whenValidate_thenNoViolations(String barcode) {
    Set<ConstraintViolation<ItemDTO>> violations = validator.validate(buildItem(barcode));

    assertThat(violations).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"1234567", "123456789", "1234567890", "12345678901", "123456789012345",
      "1234567a", "../../x", "12345678\n", " 12345678", "1234-5678"})
  void givenInvalidBarcode_whenValidate_thenBarcodeViolation(String barcode) {
    Set<ConstraintViolation<ItemDTO>> violations = validator.validate(buildItem(barcode));

    assertThat(violations).singleElement().satisfies(violation -> {
      assertThat(violation.getPropertyPath()).hasToString("barcode");
      assertThat(violation.getMessage()).isEqualTo(Constants.ERROR_MSG_BARCODE);
    });
  }
}
