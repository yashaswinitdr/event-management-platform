package com.eventmanagement.service;

import com.eventmanagement.dto.request.PurchaseRequest;
import com.eventmanagement.dto.response.OrderResponse;
import com.eventmanagement.dto.response.PageResponse;
import com.eventmanagement.dto.response.TicketResponse;
import com.eventmanagement.entity.Event;
import com.eventmanagement.entity.Order;
import com.eventmanagement.entity.Ticket;
import com.eventmanagement.entity.TicketType;
import com.eventmanagement.entity.User;
import com.eventmanagement.exception.ConflictException;
import com.eventmanagement.exception.InsufficientTicketsException;
import com.eventmanagement.exception.ResourceNotFoundException;
import com.eventmanagement.repository.OrderRepository;
import com.eventmanagement.repository.TicketTypeRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private static final String CANCELLED = "CANCELLED";

    private final OrderRepository orderRepository;
    private final TicketTypeRepository ticketTypeRepository;

    public OrderService(OrderRepository orderRepository, TicketTypeRepository ticketTypeRepository) {
        this.orderRepository = orderRepository;
        this.ticketTypeRepository = ticketTypeRepository;
    }

    // READ_COMMITTED (the PostgreSQL default) is enough: findByIdForUpdate locks the ticket type row, so buyers
    // of the same type take turns and each one reads the latest committed stock.
    // Do not load the TicketType without the lock earlier in this transaction, its stock value could be stale.
    @Transactional
    public OrderResponse purchaseTickets(PurchaseRequest request, User user) {
        TicketType ticketType = ticketTypeRepository.findByIdForUpdate(request.getTicketTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("Ticket type not found"));

        Event event = ticketType.getEvent();
        if (event.getStatus() != Event.EventStatus.PUBLISHED || event.hasStarted()) {
            throw new ConflictException("Tickets for this event are not on sale");
        }
        if (ticketType.getAvailable() < request.getQuantity()) {
            throw new InsufficientTicketsException("Not enough tickets available");
        }

        ticketType.setAvailable(ticketType.getAvailable() - request.getQuantity());

        Order order = new Order();
        order.setUser(user);
        order.setEvent(event);
        order.setTotalAmount(ticketType.getPrice().multiply(java.math.BigDecimal.valueOf(request.getQuantity())));
        order.setPaymentStatus("COMPLETED");
        order.setCreatedAt(LocalDateTime.now());

        for (int i = 0; i < request.getQuantity(); i++) {
            Ticket ticket = new Ticket();
            ticket.setOrder(order);
            ticket.setTicketType(ticketType);
            ticket.setTicketCode(UUID.randomUUID().toString());
            ticket.setStatus("ACTIVE");
            ticket.setCreatedAt(LocalDateTime.now());
            order.getTickets().add(ticket);
        }

        Order saved = orderRepository.save(order);

        return toOrderResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> getOrders(User user, int page, int size) {
        PageRequest newestFirst = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        return PageResponse.of(orderRepository.findByUserId(user.getId(), newestFirst).map(this::toOrderResponse));
    }

    /** Someone else's order gives the same "not found" as a missing one, so order ids cannot be probed. */
    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long orderId, User user) {
        return orderRepository.findByIdAndUserId(orderId, user.getId())
                .map(this::toOrderResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    @Transactional
    public OrderResponse cancelOrder(Long orderId, User user) {
        // The lock makes a second cancel request wait and then see CANCELLED, so stock is only returned once.
        Order order = orderRepository.findByIdAndUserIdForUpdate(orderId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        if (CANCELLED.equals(order.getPaymentStatus())) {
            throw new ConflictException("Order is already cancelled");
        }
        if (order.getEvent().hasStarted()) {
            throw new ConflictException("Orders cannot be cancelled after the event has started");
        }

        order.setPaymentStatus(CANCELLED);
        // Sorted by ticket type id, so transactions always lock stock rows in the same order.
        Map<Long, Integer> returned = new TreeMap<>();
        for (Ticket ticket : order.getTickets()) {
            ticket.setStatus(CANCELLED);
            returned.merge(ticket.getTicketType().getId(), 1, Integer::sum);
        }
        returned.forEach(ticketTypeRepository::returnToStock);
        return toOrderResponse(order);
    }

    private OrderResponse toOrderResponse(Order order) {
        List<TicketResponse> tickets = order.getTickets().stream()
                .map(ticket -> TicketResponse.builder()
                        .id(ticket.getId())
                        .ticketCode(ticket.getTicketCode())
                        .status(ticket.getStatus())
                        .ticketTypeId(ticket.getTicketType().getId())
                        .ticketTypeName(ticket.getTicketType().getName())
                        .build())
                .collect(Collectors.toList());

        return OrderResponse.builder()
                .orderId(order.getId())
                .status(order.getPaymentStatus())
                .eventId(order.getEvent().getId())
                .eventTitle(order.getEvent().getTitle())
                .eventStatus(order.getEvent().getStatus())
                .createdAt(order.getCreatedAt())
                .totalAmount(order.getTotalAmount())
                .tickets(tickets)
                .build();
    }
}
