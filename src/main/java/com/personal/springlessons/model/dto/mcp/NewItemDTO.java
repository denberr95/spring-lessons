package com.personal.springlessons.model.dto.mcp;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An item that the {@code create_order} MCP tool adds to a new order. The tool copies it into an
 * {@link com.personal.springlessons.model.dto.ItemDTO}, which holds the validation rules.
 *
 * @param name the name of the item
 * @param price the price of the item
 * @param barcode the barcode of the item
 */
public record NewItemDTO(@Schema(description="Name of the item, from 1 to 100 characters")String name,@Schema(description="Price of the item, from 0.01 to 9999.99")BigDecimal price,@Schema(description="Barcode of the item: 8, 12, 13 or 14 digits")String barcode){}
