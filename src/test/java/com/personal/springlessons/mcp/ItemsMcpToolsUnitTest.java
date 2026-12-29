package com.personal.springlessons.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

import com.personal.springlessons.model.dto.ItemDTO;
import com.personal.springlessons.model.dto.OrderItemsDTO;
import com.personal.springlessons.model.dto.mcp.NewItemDTO;
import com.personal.springlessons.model.dto.wrapper.OrderItemsWrapperDTO;
import com.personal.springlessons.model.lov.Channel;
import com.personal.springlessons.service.items.ItemsService;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class ItemsMcpToolsUnitTest {

  private static final String ORDER_ID = "8f5d8d6e-7b0a-4c1e-9d2f-3a4b5c6d7e8f";
  private static final String ITEM_ID = "1a2b3c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5d";

  private static ValidatorFactory validatorFactory;

  @Mock
  private ItemsService itemsService;

  private ItemsMcpTools itemsMcpTools;

  @BeforeAll
  static void setUpValidator() {
    validatorFactory = Validation.buildDefaultValidatorFactory();
  }

  @AfterAll
  static void tearDownValidator() {
    validatorFactory.close();
  }

  @BeforeEach
  void setUp() {
    this.itemsMcpTools = new ItemsMcpTools(this.itemsService, validatorFactory.getValidator());
  }

  @Test
  void givenNoPage_whenListOrders_thenReturnTheFirstPageOfTwenty() {
    OrderItemsWrapperDTO page = new OrderItemsWrapperDTO();
    when(this.itemsService.getAll(PageRequest.of(0, 20))).thenReturn(page);

    assertSame(page, this.itemsMcpTools.listOrders(null, null));
  }

  @Test
  void givenPageAndSize_whenListOrders_thenReturnThatPage() {
    OrderItemsWrapperDTO page = new OrderItemsWrapperDTO();
    when(this.itemsService.getAll(PageRequest.of(2, 100))).thenReturn(page);

    assertSame(page, this.itemsMcpTools.listOrders(2, 100));
  }

  @ParameterizedTest
  @CsvSource(value = {"-1,20", "0,0", "0,101", "-1,null"}, nullValues = "null")
  void givenInvalidPageOrSize_whenListOrders_thenThrowIllegalArgumentException(
      @Nullable Integer page, @Nullable Integer size) {
    assertThrows(IllegalArgumentException.class, () -> this.itemsMcpTools.listOrders(page, size));
    verifyNoInteractions(this.itemsService);
  }

  @Test
  void givenValidItems_whenCreateOrder_thenUploadTheOrderOnTheMcpChannel() {
    OrderItemsDTO created = new OrderItemsDTO();
    when(this.itemsService.upload(any(OrderItemsDTO.class), eq(Channel.MCP))).thenReturn(created);

    OrderItemsDTO result = this.itemsMcpTools
        .createOrder(List.of(new NewItemDTO("Pen", new BigDecimal("1.50"), "12345678")));

    assertSame(created, result);
    ArgumentCaptor<OrderItemsDTO> order = ArgumentCaptor.forClass(OrderItemsDTO.class);
    verify(this.itemsService).upload(order.capture(), eq(Channel.MCP));
    ItemDTO item = order.getValue().getItems().getFirst();
    assertEquals("Pen", item.getName());
    assertEquals(new BigDecimal("1.50"), item.getPrice());
    assertEquals("12345678", item.getBarcode());
  }

  @Test
  void givenInvalidItems_whenCreateOrder_thenThrowConstraintViolationException() {
    List<NewItemDTO> items = List.of(new NewItemDTO("", BigDecimal.ZERO, "123"));

    assertThrows(ConstraintViolationException.class, () -> this.itemsMcpTools.createOrder(items));
    verifyNoInteractions(this.itemsService);
  }

  @Test
  void givenNoItems_whenCreateOrder_thenThrowConstraintViolationException() {
    List<NewItemDTO> items = List.of();

    assertThrows(ConstraintViolationException.class, () -> this.itemsMcpTools.createOrder(items));
    verifyNoInteractions(this.itemsService);
  }

  @Test
  void givenValidIds_whenDeleteOrderItems_thenSendTheRequestOnTheMcpChannel() {
    String result = this.itemsMcpTools.deleteOrderItems(ORDER_ID, List.of(ITEM_ID));

    ArgumentCaptor<OrderItemsDTO> order = ArgumentCaptor.forClass(OrderItemsDTO.class);
    verify(this.itemsService).delete(order.capture(), eq(Channel.MCP));
    assertEquals(ORDER_ID, order.getValue().getId());
    assertEquals(ITEM_ID, order.getValue().getItems().getFirst().getId());
    assertEquals("Request to delete 1 items of order '" + ORDER_ID + "' sent", result);
  }

  @Test
  void givenInvalidIds_whenDeleteOrderItems_thenThrowConstraintViolationException() {
    List<String> itemIds = List.of("abc");

    assertThrows(ConstraintViolationException.class,
        () -> this.itemsMcpTools.deleteOrderItems(ORDER_ID, itemIds));
    verifyNoInteractions(this.itemsService);
  }
}
