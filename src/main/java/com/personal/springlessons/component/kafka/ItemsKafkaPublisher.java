package com.personal.springlessons.component.kafka;

import com.personal.springlessons.model.dto.response.KafkaMessageItemDTO;
import com.personal.springlessons.util.Constants;
import com.personal.springlessons.util.Methods;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;

/**
 * Sends the item messages only after the transaction that published them commits: a consumer can
 * never read a message whose order is not saved yet, and a rollback sends nothing.
 */
@Component
public class ItemsKafkaPublisher {

  private static final Logger log = LoggerFactory.getLogger(ItemsKafkaPublisher.class);
  private final ObservationRegistry observationRegistry;
  private final KafkaTemplate<String, KafkaMessageItemDTO> kafkaTemplate;

  public ItemsKafkaPublisher(ObservationRegistry observationRegistry,
      KafkaTemplate<String, KafkaMessageItemDTO> kafkaTemplate) {
    this.observationRegistry = observationRegistry;
    this.kafkaTemplate = kafkaTemplate;
  }

  /**
   * Runs after the commit, when the request can no longer fail: a message that cannot be sent or
   * delivered is logged and the others are still sent. Without a transaction it runs at once.
   */
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
  public void publish(ItemsMessagesEvent event) {
    event.messages().forEach(message -> this.send(message, Constants.TOPIC_ITEMS));
  }

  private void send(KafkaMessageItemDTO message, String topic) {
    Observation obs =
        Observation.createNotStarted("items.kafka.notification", this.observationRegistry)
            .contextualName("notify-kafka-message-items");
    if (message.getItemStatus() != null) {
      obs.lowCardinalityKeyValue(Constants.OPERATION, message.getItemStatus().name());
    }
    if (message.getIdOrderItems() != null) {
      obs.highCardinalityKeyValue(Constants.SPAN_KEY_ID_ORDER_ITEMS, message.getIdOrderItems());
    }
    if (message.getBarcode() != null) {
      obs.highCardinalityKeyValue(Constants.SPAN_KEY_BARCODE, message.getBarcode());
    }
    obs.start();
    try {
      Message<Object> kafkaMessage = Methods.createKafkaMessage(message, topic);
      this.kafkaTemplate.send(kafkaMessage).whenComplete((result, exception) -> {
        if (exception != null) {
          log.error("Failed to deliver item message to topic '{}': '{}'", topic, message,
              exception);
        }
      });
    } catch (Exception e) {
      obs.error(e);
      log.error("Failed to send item message to topic '{}': '{}'", topic, message, e);
    } finally {
      obs.stop();
    }
  }
}
