package com.personal.springlessons.service.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.personal.springlessons.exception.SpringLessonsApplicationException;
import com.personal.springlessons.exception.items.DuplicatedItemsException;
import com.personal.springlessons.model.dto.ItemDTO;
import com.personal.springlessons.model.dto.OrderItemsDTO;
import com.personal.springlessons.model.dto.response.KafkaMessageItemDTO;
import com.personal.springlessons.model.entity.items.ItemsEntity;
import com.personal.springlessons.model.entity.items.OrderItemsEntity;
import com.personal.springlessons.model.lov.Channel;
import com.personal.springlessons.repository.items.IItemsRepository;
import com.personal.springlessons.repository.items.IOrderItemsRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.Message;

import io.micrometer.observation.ObservationRegistry;

@ExtendWith(MockitoExtension.class)
class ItemsServiceUnitTest {

  @Mock
  private IOrderItemsRepository orderItemsRepository;

  @Mock
  private IItemsRepository itemsRepository;

  @Mock
  private KafkaTemplate<String, KafkaMessageItemDTO> kafkaTemplate;

  private ItemsService itemsService;

  @BeforeEach
  void setUp() {
    ObservationRegistry observationRegistry = ObservationRegistry.create();
    this.itemsService = new ItemsService(observationRegistry, this.orderItemsRepository,
        this.itemsRepository, this.kafkaTemplate);
  }

  private OrderItemsDTO buildOrder(String... barcodes) {
    List<ItemDTO> items = Arrays.stream(barcodes).map(barcode -> {
      ItemDTO item = new ItemDTO();
      item.setBarcode(barcode);
      item.setName("Test Item " + barcode);
      item.setPrice(new BigDecimal("9.99"));
      return item;
    }).toList();
    OrderItemsDTO order = new OrderItemsDTO();
    order.setItems(items);
    return order;
  }

  @Test
  @SuppressWarnings("unchecked")
  void givenKafkaSendThrows_whenUpload_thenThrowSpringLessonsApplicationException() {
    UUID orderId = UUID.randomUUID();
    OrderItemsEntity savedEntity = new OrderItemsEntity();
    savedEntity.setId(orderId);

    OrderItemsDTO order = this.buildOrder("BARCODE-001");

    when(this.orderItemsRepository.saveAndFlush(any())).thenReturn(savedEntity);
    when(this.kafkaTemplate.send(any(Message.class)))
        .thenThrow(new RuntimeException("kafka error"));

    assertThrows(SpringLessonsApplicationException.class,
        () -> this.itemsService.upload(order, Channel.INSOMNIA));
  }

  @Test
  void givenBarcodeRepeatedInRequest_whenUpload_thenThrowDuplicatedItemsExceptionAndSaveNothing() {
    OrderItemsDTO order = this.buildOrder("DUP-001", "DUP-002", "DUP-001");

    DuplicatedItemsException exception = assertThrows(DuplicatedItemsException.class,
        () -> this.itemsService.upload(order, Channel.INSOMNIA));

    assertEquals(List.of("DUP-001"), exception.getDuplicatedBarcodes());
    assertEquals(List.of(), exception.getExistingBarcodes());
    verify(this.orderItemsRepository, never()).saveAndFlush(any());
    verifyNoInteractions(this.kafkaTemplate);
  }

  @Test
  void givenBarcodeAlreadyExisting_whenUpload_thenThrowDuplicatedItemsExceptionAndSaveNothing() {
    ItemsEntity existing = new ItemsEntity();
    existing.setBarcode("EXT-001");
    when(this.itemsRepository.findByBarcodeIn(any())).thenReturn(List.of(existing));

    OrderItemsDTO order = this.buildOrder("EXT-001", "NEW-001");

    DuplicatedItemsException exception = assertThrows(DuplicatedItemsException.class,
        () -> this.itemsService.upload(order, Channel.INSOMNIA));

    assertEquals(List.of(), exception.getDuplicatedBarcodes());
    assertEquals(List.of("EXT-001"), exception.getExistingBarcodes());
    verify(this.orderItemsRepository, never()).saveAndFlush(any());
    verifyNoInteractions(this.kafkaTemplate);
  }
}
