package com.personal.springlessons.model.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import com.personal.springlessons.util.Constants;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class OrderItemsDTOTest {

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

  private static OrderItemsDTO buildOrder(String orderId, String itemId) {
    ItemDTO item = new ItemDTO();
    item.setId(itemId);
    OrderItemsDTO order = new OrderItemsDTO();
    order.setId(orderId);
    order.setItems(List.of(item));
    return order;
  }

  private static List<String> violatedPaths(Set<ConstraintViolation<OrderItemsDTO>> violations) {
    return violations.stream().map(violation -> violation.getPropertyPath().toString()).sorted()
        .toList();
  }

  @Test
  void givenOrderAndItemIds_whenValidateOnDelete_thenNoViolations() {
    OrderItemsDTO order =
        buildOrder(UUID.randomUUID().toString(), UUID.randomUUID().toString().toUpperCase());

    assertThat(validator.validate(order, OnDelete.class)).isEmpty();
  }

  @Test
  void givenNoIds_whenValidateOnDelete_thenBothIdsAreRequired() {
    Set<ConstraintViolation<OrderItemsDTO>> violations =
        validator.validate(buildOrder(null, null), OnDelete.class);

    assertThat(violatedPaths(violations)).containsExactly("id", "items[0].id");
    assertThat(violations).extracting(ConstraintViolation::getMessage)
        .containsOnly(Constants.ERROR_MSG_NOT_BLANK);
  }

  @ParameterizedTest
  @ValueSource(strings = {"not-a-uuid", "12345678-1234-1234-1234-12345678901",
      "12345678-1234-1234-1234-1234567890123", "1234567812341234123412345678901z"})
  void givenMalformedIds_whenValidateOnDelete_thenUuidViolations(String id) {
    Set<ConstraintViolation<OrderItemsDTO>> violations =
        validator.validate(buildOrder(id, id), OnDelete.class);

    assertThat(violatedPaths(violations)).containsExactly("id", "items[0].id");
    assertThat(violations).extracting(ConstraintViolation::getMessage)
        .containsOnly(Constants.ERROR_MSG_UUID);
  }

  @Test
  void givenNoItems_whenValidateOnDelete_thenItemsAreRequired() {
    OrderItemsDTO order = new OrderItemsDTO();
    order.setId(UUID.randomUUID().toString());

    assertThat(violatedPaths(validator.validate(order, OnDelete.class))).containsExactly("items");
  }

  @Test
  void givenNewOrderWithoutIds_whenValidateOnUpload_thenNoViolations() {
    ItemDTO item = new ItemDTO();
    item.setName("Item");
    item.setPrice(new BigDecimal("9.99"));
    item.setBarcode("12345678");
    OrderItemsDTO order = new OrderItemsDTO();
    order.setItems(List.of(item));

    assertThat(validator.validate(order)).isEmpty();
  }
}
