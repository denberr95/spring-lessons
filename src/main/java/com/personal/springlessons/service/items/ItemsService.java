package com.personal.springlessons.service.items;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.personal.springlessons.component.kafka.ItemsMessagesEvent;
import com.personal.springlessons.exception.items.DuplicatedItemsException;
import com.personal.springlessons.model.dto.ItemDTO;
import com.personal.springlessons.model.dto.OrderItemsDTO;
import com.personal.springlessons.model.dto.response.KafkaMessageItemDTO;
import com.personal.springlessons.model.dto.wrapper.OrderItemsWrapperDTO;
import com.personal.springlessons.model.entity.items.ItemsEntity;
import com.personal.springlessons.model.entity.items.OrderItemsEntity;
import com.personal.springlessons.model.lov.Channel;
import com.personal.springlessons.model.lov.ItemStatus;
import com.personal.springlessons.repository.items.IItemsRepository;
import com.personal.springlessons.repository.items.IOrderItemsRepository;
import com.personal.springlessons.util.Constants;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.observation.annotation.Observed;

@Transactional
@Service
public class ItemsService {

  private final ObservationRegistry observationRegistry;
  private final IOrderItemsRepository orderItemsRepository;
  private final IItemsRepository itemsRepository;
  private final ApplicationEventPublisher applicationEventPublisher;

  public ItemsService(ObservationRegistry observationRegistry,
      IOrderItemsRepository orderItemsRepository, IItemsRepository itemsRepository,
      ApplicationEventPublisher applicationEventPublisher) {
    this.observationRegistry = observationRegistry;
    this.orderItemsRepository = orderItemsRepository;
    this.itemsRepository = itemsRepository;
    this.applicationEventPublisher = applicationEventPublisher;
  }

  @Observed(name = "items.upload", contextualName = "upload-order-items")
  public OrderItemsDTO upload(final OrderItemsDTO order, final Channel channel) {
    Observation current = this.observationRegistry.getCurrentObservation();
    if (current != null) {
      current.highCardinalityKeyValue(Constants.SPAN_KEY_NUMBER_ITEMS_TO_UPLOAD,
          String.valueOf(order.getItems().size()));
    }

    this.verifyBarcodes(order.getItems());

    OrderItemsEntity data = new OrderItemsEntity();
    data.setChannel(channel);
    OrderItemsEntity saved = this.orderItemsRepository.saveAndFlush(data);

    // ItemsKafkaPublisher sends the messages after the commit, when the order exists.
    List<KafkaMessageItemDTO> messages = order.getItems().stream()
        .map(i -> this.buildKafkaMessage(i, ItemStatus.UPLOAD, saved.getId().toString())).toList();
    this.applicationEventPublisher.publishEvent(new ItemsMessagesEvent(messages));

    OrderItemsDTO result = new OrderItemsDTO();
    result.setId(saved.getId().toString());
    result.setItems(order.getItems());
    return result;
  }

  @Observed(name = "items.delete", contextualName = "delete-order-items")
  public void delete(final OrderItemsDTO order, final Channel channel) {
    Observation current = this.observationRegistry.getCurrentObservation();
    if (current != null) {
      current.highCardinalityKeyValue(Constants.SPAN_KEY_NUMBER_ITEMS_TO_DELETE,
          String.valueOf(order.getItems().size()));
    }

    List<KafkaMessageItemDTO> messages = order.getItems().stream().map(i -> {
      KafkaMessageItemDTO message = this.buildKafkaMessage(i, ItemStatus.DELETE, order.getId());
      message.setId(i.getId());
      return message;
    }).toList();
    this.applicationEventPublisher.publishEvent(new ItemsMessagesEvent(messages));
  }

  @Observed(name = "items.retrieval", contextualName = "get-all-order-items")
  @Transactional(readOnly = true)
  public OrderItemsWrapperDTO getAll(Pageable pageable) {
    Page<OrderItemsEntity> page = this.orderItemsRepository.findAll(pageable);

    List<OrderItemsDTO> content = page.getContent().stream().map(orderEntity -> {
      OrderItemsDTO orderItemsDto = new OrderItemsDTO();
      orderItemsDto.setId(orderEntity.getId().toString());
      orderItemsDto.setQuantity(orderEntity.getItems().size());

      List<ItemDTO> itemsDto = orderEntity.getItems().stream().map(itemEntity -> {
        ItemDTO item = new ItemDTO();
        item.setId(itemEntity.getId().toString());
        item.setBarcode(itemEntity.getBarcode());
        item.setName(itemEntity.getName());
        item.setPrice(itemEntity.getPrice());
        return item;
      }).toList();

      orderItemsDto.setItems(itemsDto);
      return orderItemsDto;
    }).toList();

    OrderItemsWrapperDTO result = new OrderItemsWrapperDTO();
    result.setContent(content);
    result.setPage(page.getNumber());
    result.setSize(page.getSize());
    result.setTotalElements(page.getTotalElements());
    result.setTotalPages(page.getTotalPages());

    Observation current = this.observationRegistry.getCurrentObservation();
    if (current != null) {
      current
          .highCardinalityKeyValue(Constants.SPAN_KEY_TOTAL_ORDERS,
              String.valueOf(result.getTotalElements()))
          .highCardinalityKeyValue(Constants.SPAN_KEY_PAGE_NUMBER, String.valueOf(result.getPage()))
          .highCardinalityKeyValue(Constants.SPAN_KEY_PAGE_SIZE, String.valueOf(result.getSize()));
    }

    return result;
  }

  /**
   * Rejects the upload before the order is created when a barcode is repeated in the request or
   * already exists, so that the consumer never discards every item and leaves an empty order.
   */
  private void verifyBarcodes(List<ItemDTO> items) {
    Set<String> barcodes = new LinkedHashSet<>();
    Set<String> duplicated = new LinkedHashSet<>();
    for (ItemDTO item : items) {
      if (!barcodes.add(item.getBarcode())) {
        duplicated.add(item.getBarcode());
      }
    }
    List<String> existing = this.itemsRepository.findByBarcodeIn(barcodes).stream()
        .map(ItemsEntity::getBarcode).sorted().toList();
    if (!duplicated.isEmpty() || !existing.isEmpty()) {
      throw new DuplicatedItemsException(List.copyOf(duplicated), existing);
    }
  }

  private KafkaMessageItemDTO buildKafkaMessage(ItemDTO item, ItemStatus status,
      @Nullable String orderId) {
    KafkaMessageItemDTO message = new KafkaMessageItemDTO();
    message.setBarcode(item.getBarcode());
    message.setName(item.getName());
    message.setPrice(item.getPrice());
    message.setItemStatus(status);
    message.setIdOrderItems(orderId);
    return message;
  }
}
