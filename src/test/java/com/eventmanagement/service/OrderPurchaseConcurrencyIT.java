package com.eventmanagement.service;

import com.eventmanagement.dto.request.PurchaseRequest;
import com.eventmanagement.entity.Event;
import com.eventmanagement.entity.TicketType;
import com.eventmanagement.entity.User;
import com.eventmanagement.exception.InsufficientTicketsException;
import com.eventmanagement.repository.EventRepository;
import com.eventmanagement.repository.TicketTypeRepository;
import com.eventmanagement.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Many buyers purchase from the same ticket type at the same moment, against a real PostgreSQL.
 * The connection pool is as large as the number of buyers, otherwise Hikari's default of 10
 * would queue most of them and hide the contention.
 */
@SpringBootTest(properties = {
        "spring.datasource.hikari.maximum-pool-size=" + OrderPurchaseConcurrencyIT.BUYERS,
        "spring.jpa.show-sql=false"
})
class OrderPurchaseConcurrencyIT {

    static final int BUYERS = 50;
    private static final int ROUNDS = 10;
    private static final String SERIALIZATION_FAILURE_SQL_STATE = "40001";

    private enum Outcome { BOUGHT, SOLD_OUT, SERIALIZATION_FAILURE, OTHER_ERROR }

    @Autowired
    private OrderService orderService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private EventRepository eventRepository;
    @Autowired
    private TicketTypeRepository ticketTypeRepository;
    @Autowired
    private JdbcTemplate jdbc;

    private User user;
    private Event event;

    @BeforeEach
    void createUserAndEvent() {
        user = userRepository.save(User.builder()
                .email("concurrency-" + UUID.randomUUID() + "@example.com")
                .passwordHash("not-a-real-hash")
                .firstName("Test")
                .lastName("User")
                .role(User.Role.ORGANIZER)
                .build());
        event = eventRepository.save(Event.builder()
                .organizer(user)
                .title("Concurrency test event")
                .location("Test")
                .startDate(LocalDateTime.now().plusDays(1))
                .endDate(LocalDateTime.now().plusDays(2))
                .status(Event.EventStatus.PUBLISHED)
                .build());
    }

    @AfterEach
    void deleteOnlyTheRowsThisTestCreated() {
        jdbc.update("delete from tickets where order_id in (select id from orders where event_id = ?)", event.getId());
        jdbc.update("delete from orders where event_id = ?", event.getId());
        jdbc.update("delete from ticket_types where event_id = ?", event.getId());
        jdbc.update("delete from events where id = ?", event.getId());
        jdbc.update("delete from users where id = ?", user.getId());
    }

    @RepeatedTest(ROUNDS)
    void neverSellsMoreTicketsThanExist() throws Exception {
        int stock = 10;
        TicketType ticketType = createTicketType(stock);

        Map<Outcome, Integer> outcomes = everyoneBuysOneTicketAtOnce(ticketType);
        report("limited stock", stock, outcomes, ticketType);

        assertThat(ticketsStored(ticketType)).isEqualTo(stock);
        assertThat(available(ticketType)).isZero();
        assertThat(outcomes).containsOnly(
                Map.entry(Outcome.BOUGHT, stock),
                Map.entry(Outcome.SOLD_OUT, BUYERS - stock));
    }

    @RepeatedTest(ROUNDS)
    void everyBuyerSucceedsWhenThereIsEnoughStock() throws Exception {
        TicketType ticketType = createTicketType(BUYERS);

        Map<Outcome, Integer> outcomes = everyoneBuysOneTicketAtOnce(ticketType);
        report("enough stock", BUYERS, outcomes, ticketType);

        assertThat(outcomes).containsOnly(Map.entry(Outcome.BOUGHT, BUYERS));
        assertThat(ticketsStored(ticketType)).isEqualTo(BUYERS);
        assertThat(available(ticketType)).isZero();
    }

    private Map<Outcome, Integer> everyoneBuysOneTicketAtOnce(TicketType ticketType) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(BUYERS);
        try {
            CountDownLatch ready = new CountDownLatch(BUYERS);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Outcome>> attempts = new ArrayList<>();
            for (int i = 0; i < BUYERS; i++) {
                attempts.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    return buyOne(ticketType);
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            Map<Outcome, Integer> outcomes = new EnumMap<>(Outcome.class);
            for (Future<Outcome> attempt : attempts) {
                outcomes.merge(attempt.get(30, TimeUnit.SECONDS), 1, Integer::sum);
            }
            return outcomes;
        } finally {
            pool.shutdownNow();
        }
    }

    private Outcome buyOne(TicketType ticketType) {
        PurchaseRequest request = new PurchaseRequest();
        request.setTicketTypeId(ticketType.getId());
        request.setQuantity(1);
        try {
            orderService.purchaseTickets(request, user);
            return Outcome.BOUGHT;
        } catch (InsufficientTicketsException e) {
            return Outcome.SOLD_OUT;
        } catch (RuntimeException e) {
            return isSerializationFailure(e) ? Outcome.SERIALIZATION_FAILURE : Outcome.OTHER_ERROR;
        }
    }

    private static boolean isSerializationFailure(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof SQLException sql && SERIALIZATION_FAILURE_SQL_STATE.equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }

    private TicketType createTicketType(int stock) {
        return ticketTypeRepository.save(TicketType.builder()
                .event(event)
                .name("General")
                .price(new BigDecimal("25.00"))
                .quantity(stock)
                .available(stock)
                .build());
    }

    private int ticketsStored(TicketType ticketType) {
        return jdbc.queryForObject("select count(*) from tickets where ticket_type_id = ?", Integer.class, ticketType.getId());
    }

    private int available(TicketType ticketType) {
        return jdbc.queryForObject("select available from ticket_types where id = ?", Integer.class, ticketType.getId());
    }

    private void report(String scenario, int stock, Map<Outcome, Integer> outcomes, TicketType ticketType) {
        System.out.printf("CONCURRENCY %s: buyers=%d stock=%d outcomes=%s ticketsStored=%d available=%d%n",
                scenario, BUYERS, stock, outcomes, ticketsStored(ticketType), available(ticketType));
    }
}
