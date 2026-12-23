package com.personal.springlessons.component.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import com.personal.springlessons.config.AppPropertiesConfig;
import com.personal.springlessons.exception.InvalidUUIDException;
import com.personal.springlessons.model.dto.ItemDTO;
import com.personal.springlessons.model.dto.OrderItemsDTO;
import com.personal.springlessons.model.dto.response.KafkaMessageItemDTO;
import com.personal.springlessons.model.entity.items.ItemsEntity;
import com.personal.springlessons.model.lov.Channel;
import com.personal.springlessons.model.lov.ItemStatus;
import com.personal.springlessons.repository.items.IItemsRepository;
import com.personal.springlessons.repository.items.IOrderItemsRepository;
import com.personal.springlessons.service.items.ItemsService;
import com.personal.springlessons.util.Constants;
import com.personal.springlessons.util.Methods;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.kafka.core.KafkaTemplate;

@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class ItemsListenerTest {

  @Autowired
  private ItemsService itemsService;

  @Autowired
  private IOrderItemsRepository orderItemsRepository;

  @Autowired
  private IItemsRepository itemsRepository;

  @Autowired
  private AppPropertiesConfig appPropertiesConfig;

  @Autowired
  private KafkaTemplate<String, KafkaMessageItemDTO> kafkaTemplate;

  @Autowired
  private ItemsKafkaListener itemsKafkaListener;

  private static final int TOTAL = 5;

  private List<ItemDTO> data = new ArrayList<>(TOTAL);

  @BeforeEach
  void init() {
    this.data.clear();
    for (int i = 0; i < TOTAL; i++) {
      String name = "Listener-Item-Name-" + i;
      String barcode = "Listener-Barcode-" + i;
      BigDecimal price = new BigDecimal("9999.99");

      ItemDTO itemDTO = new ItemDTO();
      itemDTO.setName(name);
      itemDTO.setBarcode(barcode);
      itemDTO.setPrice(price);
      this.data.add(itemDTO);
    }
  }

  @AfterEach
  void tearDown() throws IOException {
    this.itemsRepository.deleteAllInBatch();
    this.orderItemsRepository.deleteAllInBatch();
    Path csvDir = Paths.get(this.appPropertiesConfig.getCsvMetadata().getCsvDir());
    if (Files.exists(csvDir)) {
      List<Path> files = Files.list(csvDir).toList();
      for (Path p : files) {
        Files.delete(p);
      }
    }
  }

  @Test
  void givenNewItems_whenUploadItems_thenItemsShouldBeSaved() {
    OrderItemsDTO order = new OrderItemsDTO();
    order.setItems(this.data);

    this.itemsService.upload(order, Channel.NA);

    await().atMost(10, TimeUnit.SECONDS).until(() -> this.itemsRepository.count() == TOTAL);

    assertThat(this.itemsRepository.count()).isEqualTo(TOTAL);
  }

  @Test
  void givenDuplicatedBarcodeMessages_whenListenerReceivesThem_thenItemsShouldBeDiscarded() {
    OrderItemsDTO order = new OrderItemsDTO();
    order.setItems(this.data);

    OrderItemsDTO saved = this.itemsService.upload(order, Channel.NA);
    await().atMost(10, TimeUnit.SECONDS).until(() -> this.itemsRepository.count() == TOTAL);

    // ItemsService rejects a second upload with the same barcodes, so publish the messages
    // directly, as when two concurrent uploads both pass the service check.
    for (ItemDTO item : this.data) {
      KafkaMessageItemDTO message = new KafkaMessageItemDTO();
      message.setBarcode(item.getBarcode());
      message.setName(item.getName());
      message.setPrice(item.getPrice());
      message.setItemStatus(ItemStatus.UPLOAD);
      message.setIdOrderItems(saved.getId());
      this.kafkaTemplate.send(Methods.createKafkaMessage(message, Constants.TOPIC_ITEMS));
    }

    Path csvDir = Paths.get(this.appPropertiesConfig.getCsvMetadata().getCsvDir());
    await().atMost(10, TimeUnit.SECONDS).until(() -> {
      if (!Files.exists(csvDir)) {
        return false;
      }
      try (Stream<Path> files = Files.list(csvDir)) {
        return files.count() == TOTAL;
      }
    });

    assertThat(this.itemsRepository.count()).isEqualTo(TOTAL);
  }

  @Test
  void givenExistingItems_whenDeleteItems_thenItemShouldBeDeleted() {
    OrderItemsDTO order = new OrderItemsDTO();
    order.setItems(this.data);
    OrderItemsDTO saved = this.itemsService.upload(order, Channel.NA);

    await().atMost(10, TimeUnit.SECONDS).until(() -> this.itemsRepository.count() == TOTAL);

    List<ItemDTO> itemsWithIds = this.itemsRepository.findAll().stream().map(entity -> {
      ItemDTO item = new ItemDTO();
      item.setId(entity.getId().toString());
      item.setBarcode(entity.getBarcode());
      item.setName(entity.getName());
      item.setPrice(entity.getPrice());
      return item;
    }).toList();

    OrderItemsDTO deleteOrder = new OrderItemsDTO();
    deleteOrder.setId(saved.getId());
    deleteOrder.setItems(itemsWithIds);

    this.itemsService.delete(deleteOrder, Channel.NA);

    await().atMost(10, TimeUnit.SECONDS).until(() -> this.itemsRepository.count() == 0);

    assertThat(this.itemsRepository.count()).isZero();
  }

  private static KafkaMessageItemDTO buildDeleteMessage(String idItem, String idOrderItems) {
    KafkaMessageItemDTO message = new KafkaMessageItemDTO();
    message.setId(idItem);
    message.setIdOrderItems(idOrderItems);
    message.setItemStatus(ItemStatus.DELETE);
    return message;
  }

  @Test
  void givenItemOfAnotherOrder_whenDelete_thenItemIsKeptUntilTheRightOrderIsGiven() {
    OrderItemsDTO order = new OrderItemsDTO();
    order.setItems(this.data);
    OrderItemsDTO saved = this.itemsService.upload(order, Channel.NA);
    await().atMost(10, TimeUnit.SECONDS).until(() -> this.itemsRepository.count() == TOTAL);
    ItemsEntity item = this.itemsRepository.findAll().getFirst();
    String idItem = item.getId().toString();

    this.itemsKafkaListener.delete(buildDeleteMessage(idItem, UUID.randomUUID().toString()));

    assertThat(this.itemsRepository.existsById(item.getId())).isTrue();

    this.itemsKafkaListener.delete(buildDeleteMessage(idItem, saved.getId()));

    assertThat(this.itemsRepository.existsById(item.getId())).isFalse();
    assertThat(this.itemsRepository.count()).isEqualTo(TOTAL - 1);
  }

  @Test
  void givenMessageWithoutIds_whenDelete_thenThrowInvalidUUIDException() {
    KafkaMessageItemDTO message = buildDeleteMessage(null, null);

    assertThrows(InvalidUUIDException.class, () -> this.itemsKafkaListener.delete(message));
  }

  @Test
  void givenUploadMessageWithInvalidOrderId_whenListenerReceivesIt_thenMoveItToTheDeadLetterTopic(
      CapturedOutput output) {
    KafkaMessageItemDTO message = new KafkaMessageItemDTO();
    message.setBarcode("00000000");
    message.setName("Listener-Dead-Letter-Item");
    message.setPrice(new BigDecimal("1.00"));
    message.setItemStatus(ItemStatus.UPLOAD);
    message.setIdOrderItems("not-a-uuid");

    this.kafkaTemplate.send(Methods.createKafkaMessage(message, Constants.TOPIC_ITEMS));

    String expected = "Item message moved to dead-letter topic '" + Constants.TOPIC_ITEMS
        + Constants.TOPIC_SUFFIX_UPLOAD_DLT + "' after '" + InvalidUUIDException.class.getName();
    await().atMost(30, TimeUnit.SECONDS).until(() -> output.getAll().contains(expected));
    assertThat(this.itemsRepository.findByBarcode("00000000")).isEmpty();
  }

  @Test
  void givenUploadMessageOfMissingOrder_whenListenerReceivesIt_thenRetryItThenMoveItToDeadLetter(
      CapturedOutput output) {
    String missingOrderId = UUID.randomUUID().toString();
    KafkaMessageItemDTO message = new KafkaMessageItemDTO();
    message.setBarcode("00000001");
    message.setName("Listener-Retry-Item");
    message.setPrice(new BigDecimal("1.00"));
    message.setItemStatus(ItemStatus.UPLOAD);
    message.setIdOrderItems(missingOrderId);

    this.kafkaTemplate.send(Methods.createKafkaMessage(message, Constants.TOPIC_ITEMS));

    String deadLetter = "Item message moved to dead-letter topic '" + Constants.TOPIC_ITEMS
        + Constants.TOPIC_SUFFIX_UPLOAD_DLT + "'";
    await().atMost(30, TimeUnit.SECONDS).until(() -> output.getAll().lines()
        .anyMatch(line -> line.contains(deadLetter) && line.contains(missingOrderId)));
    long attempts = output.getAll().lines()
        .filter(line -> line.contains("Received item to upload") && line.contains(missingOrderId))
        .count();
    assertThat(attempts).isEqualTo(Long.parseLong(Constants.KAFKA_RETRY_ATTEMPTS));
    assertThat(this.itemsRepository.findByBarcode("00000001")).isEmpty();
  }

  @Test
  void givenDeadLetterHeaders_whenHandleDeadLetter_thenLogTheTopicAndTheException(
      CapturedOutput output) {
    KafkaMessageItemDTO message = buildDeleteMessage(null, null);
    String topic = Constants.TOPIC_ITEMS + Constants.TOPIC_SUFFIX_DELETE_DLT;

    this.itemsKafkaListener.handleDeadLetter(message, topic,
        InvalidUUIDException.class.getName().getBytes(StandardCharsets.UTF_8));
    this.itemsKafkaListener.handleDeadLetter(message, topic, null);

    assertThat(output.getAll())
        .contains("moved to dead-letter topic '" + topic + "' after '"
            + InvalidUUIDException.class.getName() + "'")
        .contains("moved to dead-letter topic '" + topic + "' after 'unknown'");
  }
}
