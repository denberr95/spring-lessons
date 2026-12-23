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

import com.personal.springlessons.component.kafka.ItemsMessagesEvent;
import com.personal.springlessons.exception.items.DuplicatedItemsException;
import com.personal.springlessons.model.dto.ItemDTO;
import com.personal.springlessons.model.dto.OrderItemsDTO;
import com.personal.springlessons.model.dto.response.KafkaMessageItemDTO;
import com.personal.springlessons.model.entity.items.ItemsEntity;
import com.personal.springlessons.model.entity.items.OrderItemsEntity;
import com.personal.springlessons.model.lov.Channel;
import com.personal.springlessons.model.lov.ItemStatus;
import com.personal.springlessons.repository.items.IItemsRepository;
import com.personal.springlessons.repository.items.IOrderItemsRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import io.micrometer.observation.ObservationRegistry;

@ExtendWith(MockitoExtension.class)
class ItemsServiceUnitTest {

  @Mock
  private IOrderItemsRepository orderItemsRepository;

  @Mock
  private IItemsRepository itemsRepository;

  @Mock
  private ApplicationEventPublisher applicationEventPublisher;

  private ItemsService itemsService;

  @BeforeEach
  void setUp() {
    ObservationRegistry observationRegistry = ObservationRegistry.create();
    this.itemsService = new ItemsService(observationRegistry, this.orderItemsRepository,
        this.itemsRepository, this.applicationEventPublisher);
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

  private List<KafkaMessageItemDTO> capturePublishedMessages() {
    ArgumentCaptor<ItemsMessagesEvent> captor = ArgumentCaptor.forClass(ItemsMessagesEvent.class);
    verify(this.applicationEventPublisher).publishEvent(captor.capture());
    return captor.getValue().messages();
  }

  @Test
  void givenOrder_whenUpload_thenPublishOneUploadMessagePerItemWithTheSavedOrderId() {
    UUID orderId = UUID.randomUUID();
    OrderItemsEntity savedEntity = new OrderItemsEntity();
    savedEntity.setId(orderId);
    when(this.orderItemsRepository.saveAndFlush(any())).thenReturn(savedEntity);

    OrderItemsDTO result =
        this.itemsService.upload(this.buildOrder("BARCODE-001", "BARCODE-002"), Channel.INSOMNIA);

    assertEquals(orderId.toString(), result.getId());
    List<KafkaMessageItemDTO> messages = this.capturePublishedMessages();
    assertEquals(List.of("BARCODE-001", "BARCODE-002"),
        messages.stream().map(KafkaMessageItemDTO::getBarcode).toList());
    messages.forEach(message -> {
      assertEquals(ItemStatus.UPLOAD, message.getItemStatus());
      assertEquals(orderId.toString(), message.getIdOrderItems());
    });
  }

  @Test
  void givenOrder_whenDelete_thenPublishOneDeleteMessagePerItemWithItsIds() {
    String orderId = UUID.randomUUID().toString();
    String firstItemId = UUID.randomUUID().toString();
    String secondItemId = UUID.randomUUID().toString();
    OrderItemsDTO order = this.buildOrder("BARCODE-001", "BARCODE-002");
    order.setId(orderId);
    order.getItems().get(0).setId(firstItemId);
    order.getItems().get(1).setId(secondItemId);

    this.itemsService.delete(order, Channel.INSOMNIA);

    List<KafkaMessageItemDTO> messages = this.capturePublishedMessages();
    assertEquals(List.of(firstItemId, secondItemId),
        messages.stream().map(KafkaMessageItemDTO::getId).toList());
    messages.forEach(message -> {
      assertEquals(ItemStatus.DELETE, message.getItemStatus());
      assertEquals(orderId, message.getIdOrderItems());
    });
    verifyNoInteractions(this.orderItemsRepository, this.itemsRepository);
  }

  @Test
  void givenBarcodeRepeatedInRequest_whenUpload_thenThrowDuplicatedItemsExceptionAndSaveNothing() {
    OrderItemsDTO order = this.buildOrder("DUP-001", "DUP-002", "DUP-001");

    DuplicatedItemsException exception = assertThrows(DuplicatedItemsException.class,
        () -> this.itemsService.upload(order, Channel.INSOMNIA));

    assertEquals(List.of("DUP-001"), exception.getDuplicatedBarcodes());
    assertEquals(List.of(), exception.getExistingBarcodes());
    verify(this.orderItemsRepository, never()).saveAndFlush(any());
    verifyNoInteractions(this.applicationEventPublisher);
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
    verifyNoInteractions(this.applicationEventPublisher);
  }
}
