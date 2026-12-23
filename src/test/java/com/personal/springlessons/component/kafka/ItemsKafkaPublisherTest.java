package com.personal.springlessons.component.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.personal.springlessons.model.dto.response.KafkaMessageItemDTO;
import com.personal.springlessons.model.lov.ItemStatus;
import com.personal.springlessons.util.Constants;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.kafka.support.SendResult;
import org.springframework.messaging.Message;

import io.micrometer.observation.ObservationRegistry;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class ItemsKafkaPublisherTest {

  @Mock
  private KafkaTemplate<String, KafkaMessageItemDTO> kafkaTemplate;

  private ItemsKafkaPublisher publisher;

  @BeforeEach
  void setUp() {
    this.publisher = new ItemsKafkaPublisher(ObservationRegistry.create(), this.kafkaTemplate);
  }

  private static KafkaMessageItemDTO buildMessage(String barcode) {
    KafkaMessageItemDTO message = new KafkaMessageItemDTO();
    message.setBarcode(barcode);
    message.setItemStatus(ItemStatus.UPLOAD);
    message.setIdOrderItems("order-id");
    return message;
  }

  @Test
  @SuppressWarnings({"unchecked", "rawtypes"})
  void givenMessages_whenPublish_thenSendEachToTheItemsTopic() {
    when(this.kafkaTemplate.send(any(Message.class)))
        .thenReturn(CompletableFuture.completedFuture(null));

    this.publisher.publish(
        new ItemsMessagesEvent(List.of(buildMessage("00000001"), buildMessage("00000002"))));

    ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
    verify(this.kafkaTemplate, times(2)).send(captor.capture());
    assertThat(captor.getAllValues())
        .allSatisfy(sent -> assertThat(sent.getHeaders().get(KafkaHeaders.TOPIC))
            .isEqualTo(Constants.TOPIC_ITEMS))
        .extracting(sent -> ((KafkaMessageItemDTO) sent.getPayload()).getBarcode())
        .containsExactly("00000001", "00000002");
  }

  @Test
  @SuppressWarnings("unchecked")
  void givenFirstSendThrows_whenPublish_thenLogItAndStillSendTheOthers(CapturedOutput output) {
    when(this.kafkaTemplate.send(any(Message.class)))
        .thenThrow(new IllegalStateException("kafka error"))
        .thenReturn(CompletableFuture.completedFuture(null));

    assertDoesNotThrow(() -> this.publisher.publish(
        new ItemsMessagesEvent(List.of(buildMessage("00000001"), buildMessage("00000002")))));

    verify(this.kafkaTemplate, times(2)).send(any(Message.class));
    assertThat(output).contains("Failed to send item message to topic");
  }

  @Test
  @SuppressWarnings("unchecked")
  void givenDeliveryFails_whenPublish_thenLogIt(CapturedOutput output) {
    CompletableFuture<SendResult<String, KafkaMessageItemDTO>> failed =
        CompletableFuture.failedFuture(new IllegalStateException("broker unavailable"));
    when(this.kafkaTemplate.send(any(Message.class))).thenReturn(failed);

    assertDoesNotThrow(
        () -> this.publisher.publish(new ItemsMessagesEvent(List.of(buildMessage("00000001")))));

    assertThat(output).contains("Failed to deliver item message to topic");
  }

  @Test
  @SuppressWarnings("unchecked")
  void givenMessageWithoutOptionalFields_whenPublish_thenSendIt() {
    when(this.kafkaTemplate.send(any(Message.class)))
        .thenReturn(CompletableFuture.completedFuture(null));

    this.publisher.publish(new ItemsMessagesEvent(List.of(new KafkaMessageItemDTO())));

    verify(this.kafkaTemplate).send(any(Message.class));
  }
}
