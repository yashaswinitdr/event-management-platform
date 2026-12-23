package com.eventmanagement.controller;

import com.eventmanagement.dto.request.PurchaseRequest;
import com.eventmanagement.dto.response.ErrorResponse;
import com.eventmanagement.dto.response.OrderResponse;
import com.eventmanagement.dto.response.PageResponse;
import com.eventmanagement.entity.User;
import com.eventmanagement.service.CurrentUserService;
import com.eventmanagement.service.OrderService;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final CurrentUserService currentUserService;

    public OrderController(OrderService orderService, CurrentUserService currentUserService) {
        this.orderService = orderService;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/purchase")
    @ApiResponse(responseCode = "200", description = "Bought")
    @ApiResponse(responseCode = "404", description = "Ticket type not found",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "The event is not on sale",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PreAuthorize("hasRole('ATTENDEE')")
    public ResponseEntity<OrderResponse> purchase(@Valid @RequestBody PurchaseRequest request) {
        User user = currentUserService.getCurrentUser();
        return ResponseEntity.ok(orderService.purchaseTickets(request, user));
    }

    @GetMapping
    @PreAuthorize("hasRole('ATTENDEE')")
    public ResponseEntity<PageResponse<OrderResponse>> listMyOrders(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ResponseEntity.ok(orderService.getOrders(currentUserService.getCurrentUser(), page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ATTENDEE')")
    public ResponseEntity<OrderResponse> getMyOrder(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrder(id, currentUserService.getCurrentUser()));
    }

    @PostMapping("/{id}/cancel")
    @ApiResponse(responseCode = "200", description = "Cancelled")
    @ApiResponse(responseCode = "409", description = "Already cancelled, or the event has started",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PreAuthorize("hasRole('ATTENDEE')")
    public ResponseEntity<OrderResponse> cancelMyOrder(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.cancelOrder(id, currentUserService.getCurrentUser()));
    }
}
