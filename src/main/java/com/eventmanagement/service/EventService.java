package com.eventmanagement.service;

import com.eventmanagement.dto.request.EventRequest;
import com.eventmanagement.dto.request.EventSearchRequest;
import com.eventmanagement.dto.request.TicketTypeRequest;
import com.eventmanagement.dto.response.EventResponse;
import com.eventmanagement.dto.response.PageResponse;
import com.eventmanagement.dto.response.TicketTypeResponse;
import com.eventmanagement.entity.Event;
import com.eventmanagement.entity.TicketType;
import com.eventmanagement.entity.User;
import com.eventmanagement.exception.AccessDeniedException;
import com.eventmanagement.exception.BadRequestException;
import com.eventmanagement.exception.ConflictException;
import com.eventmanagement.exception.ResourceNotFoundException;
import com.eventmanagement.repository.EventRepository;
import com.eventmanagement.repository.OrderRepository;
import com.eventmanagement.repository.TicketRepository;
import com.eventmanagement.repository.TicketTypeRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class EventService {

    private final EventRepository eventRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final TicketRepository ticketRepository;
    private final OrderRepository orderRepository;

    public EventService(
            EventRepository eventRepository,
            TicketTypeRepository ticketTypeRepository,
            TicketRepository ticketRepository,
            OrderRepository orderRepository
    ) {
        this.eventRepository = eventRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.ticketRepository = ticketRepository;
        this.orderRepository = orderRepository;
    }

    public EventResponse createEvent(EventRequest request, User organizer) {
        Event event = new Event();
        event.setOrganizer(organizer);
        copyDetails(request, event);
        event.setStatus(request.getStatus() != null ? request.getStatus() : Event.EventStatus.DRAFT);
        event.setCreatedAt(LocalDateTime.now());
        event.setUpdatedAt(LocalDateTime.now());

        if (request.getTicketTypes() != null) {
            for (TicketTypeRequest ticketTypeRequest : request.getTicketTypes()) {
                event.getTicketTypes().add(newTicketType(event, ticketTypeRequest));
            }
        }

        Event saved = eventRepository.save(event);
        return toEventResponse(saved);
    }

    public List<EventResponse> getAllEvents() {
        return eventRepository.findByStatus(Event.EventStatus.PUBLISHED).stream()
                .map(this::toEventResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PageResponse<EventResponse> searchEvents(EventSearchRequest search) {
        if (search.getFrom() != null && search.getTo() != null && search.getFrom().isAfter(search.getTo())) {
            throw new BadRequestException("'from' must not be after 'to'");
        }
        PageRequest soonestFirst = PageRequest.of(search.getPage(), search.getSize(), Sort.by("startDate", "id"));
        return PageResponse.of(eventRepository.findAll(matching(search), soonestFirst).map(this::toEventResponse));
    }

    /** Builds the WHERE clause from the filters that were given. Values are always bound as SQL parameters. */
    private static Specification<Event> matching(EventSearchRequest search) {
        return (event, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            conditions.add(cb.equal(event.get("status"), Event.EventStatus.PUBLISHED));
            if (StringUtils.hasText(search.getQ())) {
                String text = containsPattern(search.getQ());
                conditions.add(cb.or(
                        cb.like(cb.lower(event.get("title")), text, '\\'),
                        cb.like(cb.lower(event.get("description")), text, '\\')));
            }
            if (StringUtils.hasText(search.getCategory())) {
                conditions.add(cb.equal(cb.lower(event.get("category")), search.getCategory().strip().toLowerCase(Locale.ROOT)));
            }
            if (StringUtils.hasText(search.getLocation())) {
                conditions.add(cb.like(cb.lower(event.get("location")), containsPattern(search.getLocation()), '\\'));
            }
            if (search.getFrom() != null) {
                conditions.add(cb.greaterThanOrEqualTo(event.get("startDate"), search.getFrom().atStartOfDay()));
            }
            if (search.getTo() != null) {
                conditions.add(cb.lessThan(event.get("startDate"), search.getTo().plusDays(1).atStartOfDay()));
            }
            return cb.and(conditions.toArray(new Predicate[0]));
        };
    }

    /** % and _ mean "anything" in SQL LIKE, so escape them to search for the characters themselves. */
    private static String containsPattern(String text) {
        String escaped = text.strip().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }

    public EventResponse getEventById(Long id) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
        if (event.getStatus() != Event.EventStatus.PUBLISHED) {
            throw new ResourceNotFoundException("Event not found");
        }
        return toEventResponse(event);
    }

    @Transactional(readOnly = true)
    public PageResponse<EventResponse> getEventsOf(User organizer, int page, int size) {
        PageRequest latestFirst = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "startDate", "id"));
        return PageResponse.of(eventRepository.findByOrganizerId(organizer.getId(), latestFirst).map(this::toEventResponse));
    }

    /** Another organizer's event gives the same "not found" as a missing one, so nobody can find out about drafts. */
    @Transactional(readOnly = true)
    public EventResponse getEventOf(User organizer, Long id) {
        return eventRepository.findByIdAndOrganizerId(id, organizer.getId())
                .map(this::toEventResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
    }

    @Transactional
    public EventResponse updateEvent(Long id, EventRequest request, User organizer) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
        if (!event.getOrganizer().getId().equals(organizer.getId())) {
            throw new AccessDeniedException("Not the event organizer");
        }

        copyDetails(request, event);
        event.setStatus(request.getStatus() != null ? request.getStatus() : event.getStatus());
        event.setUpdatedAt(LocalDateTime.now());

        updateTicketTypes(event, request.getTicketTypes() != null ? request.getTicketTypes() : List.of());

        Event saved = eventRepository.save(event);
        return toEventResponse(saved);
    }

    @Transactional
    public void deleteEvent(Long id, User organizer) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
        if (!event.getOrganizer().getId().equals(organizer.getId())) {
            throw new AccessDeniedException("Not the event organizer");
        }
        // The lock stops new purchases while we check. Cancelled orders count too, buyers still see them in their history.
        ticketTypeRepository.findByEventIdForUpdate(id);
        if (orderRepository.existsByEventId(id)) {
            throw new ConflictException("Event has orders and cannot be deleted. Set its status to CANCELLED instead");
        }
        eventRepository.delete(event);
    }

    /**
     * Makes the event's ticket types match the request: entries with an id update that ticket type, entries without
     * an id are added, and ticket types missing from the request are removed. Sold tickets are always kept.
     */
    private void updateTicketTypes(Event event, List<TicketTypeRequest> requests) {
        // Same row lock as a purchase takes. Otherwise a ticket sold between reading and saving the stock is lost.
        // It must run before event.getTicketTypes(), which would load the stock without the lock.
        Map<Long, TicketType> notInRequest = new LinkedHashMap<>();
        for (TicketType ticketType : ticketTypeRepository.findByEventIdForUpdate(event.getId())) {
            notInRequest.put(ticketType.getId(), ticketType);
        }

        List<TicketType> added = new ArrayList<>();
        for (TicketTypeRequest request : requests) {
            if (request.getId() == null) {
                added.add(newTicketType(event, request));
                continue;
            }
            TicketType existing = notInRequest.remove(request.getId());
            if (existing == null) {
                throw new BadRequestException("Ticket type " + request.getId() + " is repeated or does not belong to this event");
            }
            int sold = soldCount(existing);
            if (request.getQuantity() < sold) {
                throw new ConflictException("Quantity of '" + existing.getName() + "' cannot be below the " + sold + " already sold");
            }
            existing.setName(request.getName());
            existing.setDescription(request.getDescription());
            existing.setPrice(request.getPrice());
            existing.setQuantity(request.getQuantity());
            existing.setAvailable(request.getQuantity() - sold);
        }

        for (TicketType removed : notInRequest.values()) {
            if (ticketRepository.existsByTicketTypeId(removed.getId())) {
                throw new ConflictException("Ticket type '" + removed.getName() + "' has orders and cannot be removed");
            }
        }
        event.getTicketTypes().removeIf(ticketType -> notInRequest.containsKey(ticketType.getId()));
        event.getTicketTypes().addAll(added);
    }

    private static void copyDetails(EventRequest request, Event event) {
        if (!request.getEndDate().isAfter(request.getStartDate())) {
            throw new BadRequestException("The end must be after the start");
        }
        if (request.getTimeZone() != null) {
            if (!ZoneId.getAvailableZoneIds().contains(request.getTimeZone())) {
                throw new BadRequestException("Unknown time zone");
            }
            event.setTimeZone(request.getTimeZone());
        }
        event.setTitle(request.getTitle());
        event.setDescription(request.getDescription());
        event.setLocation(request.getLocation());
        event.setVenueName(request.getVenueName());
        event.setStartDate(request.getStartDate());
        event.setEndDate(request.getEndDate());
        event.setCategory(request.getCategory());
        event.setMaxAttendees(request.getMaxAttendees());
    }

    private static int soldCount(TicketType ticketType) {
        return ticketType.getQuantity() - ticketType.getAvailable();
    }

    private static TicketType newTicketType(Event event, TicketTypeRequest request) {
        TicketType ticketType = new TicketType();
        ticketType.setEvent(event);
        ticketType.setName(request.getName());
        ticketType.setDescription(request.getDescription());
        ticketType.setPrice(request.getPrice());
        ticketType.setQuantity(request.getQuantity());
        ticketType.setAvailable(request.getQuantity());
        ticketType.setCreatedAt(LocalDateTime.now());
        return ticketType;
    }

    private EventResponse toEventResponse(Event event) {
        List<TicketTypeResponse> ticketTypes = event.getTicketTypes().stream()
                .map(ticketType -> TicketTypeResponse.builder()
                        .id(ticketType.getId())
                        .name(ticketType.getName())
                        .description(ticketType.getDescription())
                        .price(ticketType.getPrice())
                        .quantity(ticketType.getQuantity())
                        .available(ticketType.getAvailable())
                        .build())
                .collect(Collectors.toList());

        return EventResponse.builder()
                .id(event.getId())
                .organizerId(event.getOrganizer().getId())
                .title(event.getTitle())
                .description(event.getDescription())
                .location(event.getLocation())
                .venueName(event.getVenueName())
                .startDate(event.getStartDate())
                .endDate(event.getEndDate())
                .timeZone(event.getTimeZone())
                .status(event.getStatus())
                .category(event.getCategory())
                .maxAttendees(event.getMaxAttendees())
                .ticketTypes(ticketTypes)
                .build();
    }
}
