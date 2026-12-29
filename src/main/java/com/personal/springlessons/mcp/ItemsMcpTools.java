package com.personal.springlessons.mcp;

import java.util.List;
import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;

import com.personal.springlessons.model.dto.ItemDTO;
import com.personal.springlessons.model.dto.OnDelete;
import com.personal.springlessons.model.dto.OrderItemsDTO;
import com.personal.springlessons.model.dto.mcp.NewItemDTO;
import com.personal.springlessons.model.dto.wrapper.OrderItemsWrapperDTO;
import com.personal.springlessons.model.lov.Channel;
import com.personal.springlessons.service.items.ItemsService;
import com.personal.springlessons.util.Constants;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

/**
 * MCP tools on the item orders: the same operations as the REST API, with the same scopes. Like the
 * REST API, creating and deleting send the items to Kafka, and the listener writes them.
 */
@Component
public class ItemsMcpTools {

  private static final Logger log = LoggerFactory.getLogger(ItemsMcpTools.class);

  private final ItemsService itemsService;
  private final Validator validator;

  public ItemsMcpTools(ItemsService itemsService, Validator validator) {
    this.itemsService = itemsService;
    this.validator = validator;
  }

  @PreAuthorize(value = "hasAuthority('SCOPE_items:get')")
  @McpTool(name = "list_orders", title = "List orders",
      description = "Lists the orders with their items, one page at a time.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false,
          openWorldHint = false))
  public OrderItemsWrapperDTO listOrders(
      @McpToolParam(description = "Page to return, starting from 0. Default 0", required = false)
      @Nullable Integer page,
      @McpToolParam(description = "Orders in a page, from 1 to 100. Default 20", required = false)
      @Nullable Integer size) {
    int pageNumber = page == null ? 0 : page;
    int pageSize = size == null ? Constants.I_VAL_20 : size;
    if (pageNumber < 0 || pageSize < Constants.I_VAL_1 || pageSize > Constants.I_VAL_100) {
      throw new IllegalArgumentException(String.format(
          "Invalid page %d or size %d: the page starts from 0 and the size goes from 1 to 100",
          pageNumber, pageSize));
    }
    log.info("Called MCP tool to retrieve the orders, page {} of size {}", pageNumber, pageSize);
    return this.itemsService.getAll(PageRequest.of(pageNumber, pageSize));
  }

  @PreAuthorize(value = "hasAuthority('SCOPE_items:upload')")
  @McpTool(name = "create_order", title = "Create order",
      description = "Creates an order with its items. It returns the order id at once: the items "
          + "are written later, and an item whose barcode already exists is discarded.",
      annotations = @McpTool.McpAnnotations(destructiveHint = false, openWorldHint = false))
  public OrderItemsDTO createOrder(
      @McpToolParam(description = "Items of the order, from 1 to 100") List<NewItemDTO> items) {
    log.info("Called MCP tool to upload items");
    OrderItemsDTO order = new OrderItemsDTO();
    order.setItems(items.stream().map(ItemsMcpTools::toItem).toList());
    this.validate(order);
    return this.itemsService.upload(order, Channel.MCP);
  }

  @PreAuthorize(value = "hasAuthority('SCOPE_items:delete')")
  @McpTool(name = "delete_order_items", title = "Delete order items",
      description = "Deletes items of an order. The items are deleted later, after the request "
          + "is sent.",
      annotations = @McpTool.McpAnnotations(idempotentHint = true, openWorldHint = false))
  public String deleteOrderItems(
      @McpToolParam(description = "Id of the order, a UUID") String orderId, @McpToolParam(
          description = "Ids of the items to delete, UUIDs, from 1 to 100") List<String> itemIds) {
    log.info("Called MCP tool to delete items");
    OrderItemsDTO order = new OrderItemsDTO();
    order.setId(orderId);
    order.setItems(itemIds.stream().map(ItemsMcpTools::toItem).toList());
    this.validate(order, OnDelete.class);
    this.itemsService.delete(order, Channel.MCP);
    return String.format("Request to delete %d items of order '%s' sent", itemIds.size(), orderId);
  }

  private void validate(OrderItemsDTO order, Class<?>... groups) {
    Set<ConstraintViolation<OrderItemsDTO>> violations = this.validator.validate(order, groups);
    if (!violations.isEmpty()) {
      throw new ConstraintViolationException(violations);
    }
  }

  private static ItemDTO toItem(NewItemDTO newItem) {
    ItemDTO item = new ItemDTO();
    item.setName(newItem.name());
    item.setPrice(newItem.price());
    item.setBarcode(newItem.barcode());
    return item;
  }

  private static ItemDTO toItem(String id) {
    ItemDTO item = new ItemDTO();
    item.setId(id);
    return item;
  }
}
