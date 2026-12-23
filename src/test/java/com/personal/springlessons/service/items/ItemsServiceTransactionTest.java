package com.personal.springlessons.service.items;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.TimeUnit;

import com.personal.springlessons.model.dto.ItemDTO;
import com.personal.springlessons.model.dto.OrderItemsDTO;
import com.personal.springlessons.model.lov.Channel;
import com.personal.springlessons.repository.items.IItemsRepository;
import com.personal.springlessons.repository.items.IOrderItemsRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.Message;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** The item messages leave only when the transaction that created them commits. */
@SpringBootTest
class ItemsServiceTransactionTest {

  @Autowired
  private ItemsService itemsService;

  @Autowired
  private IItemsRepository itemsRepository;

  @Autowired
  private IOrderItemsRepository orderItemsRepository;

  @Autowired
  private PlatformTransactionManager transactionManager;

  // Boot declares the template as KafkaTemplate<?, ?>: a narrower type finds no bean to wrap.
  @MockitoSpyBean
  private KafkaTemplate<?, ?> kafkaTemplate;

  @AfterEach
  void cleanup() {
    this.itemsRepository.deleteAllInBatch();
    this.orderItemsRepository.deleteAllInBatch();
  }

  private static OrderItemsDTO buildOrder(String barcode) {
    ItemDTO item = new ItemDTO();
    item.setName("Transaction Item " + barcode);
    item.setBarcode(barcode);
    item.setPrice(new BigDecimal("9.99"));
    OrderItemsDTO order = new OrderItemsDTO();
    order.setItems(List.of(item));
    return order;
  }

  @Test
  @SuppressWarnings("unchecked")
  void givenTransactionCommits_whenUpload_thenSendTheMessagesOnlyAfterTheCommit() {
    TransactionTemplate transaction = new TransactionTemplate(this.transactionManager);

    transaction.executeWithoutResult(_ -> {
      this.itemsService.upload(buildOrder("10000001"), Channel.NA);
      verify(this.kafkaTemplate, never()).send(any(Message.class));
    });

    verify(this.kafkaTemplate, times(1)).send(any(Message.class));
    await().atMost(10, TimeUnit.SECONDS)
        .until(() -> this.itemsRepository.findByBarcode("10000001").isPresent());
  }

  @Test
  @SuppressWarnings("unchecked")
  void givenTransactionRollsBack_whenUpload_thenSendNothingAndSaveNothing() {
    TransactionTemplate transaction = new TransactionTemplate(this.transactionManager);

    transaction.executeWithoutResult(status -> {
      this.itemsService.upload(buildOrder("10000002"), Channel.NA);
      status.setRollbackOnly();
    });

    verify(this.kafkaTemplate, never()).send(any(Message.class));
    assertThat(this.orderItemsRepository.count()).isZero();
  }
}
