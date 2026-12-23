package com.eventmanagement.controller;

import com.eventmanagement.entity.Event;
import com.eventmanagement.entity.TicketType;
import com.eventmanagement.entity.User;
import com.eventmanagement.repository.EventRepository;
import com.eventmanagement.repository.TicketTypeRepository;
import com.eventmanagement.repository.UserRepository;
import com.eventmanagement.security.JwtTokenProvider;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base for tests that send HTTP requests through the whole application to a real PostgreSQL.
 * Each test gets its own published event with one ticket type, and removes only its own rows afterwards.
 */
@SpringBootTest(properties = {
        "spring.jpa.show-sql=false",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=off"
})
@AutoConfigureMockMvc
abstract class ApiIntegrationTest {

    static final int STOCK = 10;

    @Autowired
    MockMvc mockMvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    EventRepository eventRepository;
    @Autowired
    TicketTypeRepository ticketTypeRepository;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JwtTokenProvider tokenProvider;

    User organizer;
    User attendee;
    Long eventId;
    Long ticketTypeId;
    private final List<User> users = new ArrayList<>();

    @BeforeEach
    void createEventWithOneTicketType() {
        organizer = createUser(User.Role.ORGANIZER);
        attendee = createUser(User.Role.ATTENDEE);
        Event event = eventRepository.save(Event.builder()
                .organizer(organizer)
                .title("Original title")
                .location("Test")
                .startDate(LocalDateTime.now().plusDays(1))
                .endDate(LocalDateTime.now().plusDays(2))
                .status(Event.EventStatus.PUBLISHED)
                .build());
        eventId = event.getId();
        ticketTypeId = ticketTypeRepository.save(TicketType.builder()
                .event(event)
                .name("General")
                .price(new BigDecimal("25.00"))
                .quantity(STOCK)
                .available(STOCK)
                .build()).getId();
    }

    @AfterEach
    void deleteOnlyTheRowsThisTestCreated() {
        String myEvents = "(select id from events where organizer_id = ?)";
        jdbc.update("delete from tickets where order_id in (select id from orders where event_id in " + myEvents + ")", organizer.getId());
        jdbc.update("delete from orders where event_id in " + myEvents, organizer.getId());
        jdbc.update("delete from events where organizer_id = ?", organizer.getId());
        users.forEach(user -> jdbc.update("delete from users where id = ?", user.getId()));
    }

    User createUser(User.Role role) {
        User user = userRepository.save(User.builder()
                .email("api-test-" + UUID.randomUUID() + "@example.com")
                .passwordHash("not-a-real-hash")
                .firstName("Test")
                .lastName("User")
                .role(role)
                .build());
        users.add(user);
        return user;
    }

    MockHttpServletRequestBuilder as(User user, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + tokenProvider.generateToken(user));
    }

    ResultActions buy(int quantity) throws Exception {
        return buy(attendee, quantity);
    }

    ResultActions buy(User buyer, int quantity) throws Exception {
        return mockMvc.perform(as(buyer, post("/api/orders/purchase"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ticketTypeId\": %d, \"quantity\": %d}".formatted(ticketTypeId, quantity)));
    }

    int available() {
        return jdbc.queryForObject("select available from ticket_types where id = ?", Integer.class, ticketTypeId);
    }

    long countQueries(Callable<ResultActions> request) throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        request.call().andExpect(status().isOk());
        return statistics.getPrepareStatementCount();
    }

    /** Releases all requests at the same moment and returns their status codes. */
    static List<Integer> sendAtOnce(List<Callable<ResultActions>> requests) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(requests.size());
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Integer>> responses = new ArrayList<>();
            for (Callable<ResultActions> request : requests) {
                responses.add(pool.submit(() -> {
                    start.await();
                    return request.call().andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> response : responses) {
                statuses.add(response.get(60, TimeUnit.SECONDS));
            }
            return statuses;
        } finally {
            pool.shutdownNow();
        }
    }
}
