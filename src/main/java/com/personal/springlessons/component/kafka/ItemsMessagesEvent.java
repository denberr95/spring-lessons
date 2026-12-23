package com.personal.springlessons.component.kafka;

import java.util.List;

import com.personal.springlessons.model.dto.response.KafkaMessageItemDTO;

/** The item messages of one request, sent to Kafka by {@link ItemsKafkaPublisher}. */
public record ItemsMessagesEvent(List<KafkaMessageItemDTO>messages){

public ItemsMessagesEvent{messages=List.copyOf(messages);}}
