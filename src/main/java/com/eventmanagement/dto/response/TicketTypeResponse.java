package com.eventmanagement.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;

@Getter
@Builder
public class TicketTypeResponse {
    private Long id;
    private String name;
    @Schema(nullable = true)
    private String description;
    private BigDecimal price;
    private Integer quantity;
    private Integer available;
}
