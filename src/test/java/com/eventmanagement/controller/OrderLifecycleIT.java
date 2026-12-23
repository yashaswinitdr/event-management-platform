package com.eventmanagement.controller;

import com.eventmanagement.entity.User;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Buying, viewing and cancelling orders. */
class OrderLifecycleIT extends ApiIntegrationTest {

    @ParameterizedTest
    @ValueSource(strings = {"DRAFT", "CANCELLED", "COMPLETED"})
    void ticketsAreOnlySoldForPublishedEvents(String eventStatus) throws Exception {
        jdbc.update("update events set status = ? where id = ?", eventStatus, eventId);

        buy(1).andExpect(status().isConflict());

        assertThat(available()).isEqualTo(STOCK);
    }

    @Test
    void ticketsAreNotSoldAfterTheEventStarted() throws Exception {
        startEvent();

        buy(1).andExpect(status().isConflict());

        assertThat(available()).isEqualTo(STOCK);
    }

    @Test
    void historyShowsOnlyMyOrdersNewestFirstInPages() throws Exception {
        int first = buyAndGetOrderId(1);
        int second = buyAndGetOrderId(2);
        int third = buyAndGetOrderId(1);
        buy(createUser(User.Role.ATTENDEE), 1).andExpect(status().isOk());

        mockMvc.perform(as(attendee, get("/api/orders?page=0&size=2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].orderId").value(third))
                .andExpect(jsonPath("$.items[1].orderId").value(second))
                .andExpect(jsonPath("$.items[1].tickets", hasSize(2)));
        mockMvc.perform(as(attendee, get("/api/orders?page=1&size=2")))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].orderId").value(first));
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "size=0", "size=101"})
    void historyRejectsInvalidPaging(String query) throws Exception {
        mockMvc.perform(as(attendee, get("/api/orders?" + query))).andExpect(status().isBadRequest());
    }

    @Test
    void historyDoesNotRunMoreQueriesForMoreOrders() throws Exception {
        buy(1);
        long queriesForOneOrder = countQueries(() -> mockMvc.perform(as(attendee, get("/api/orders"))));
        for (int i = 0; i < 5; i++) {
            buy(1);
        }
        long queriesForSixOrders = countQueries(() -> mockMvc.perform(as(attendee, get("/api/orders"))));

        assertThat(queriesForSixOrders).isEqualTo(queriesForOneOrder);
    }

    @Test
    void detailsShowTheOrder() throws Exception {
        int orderId = buyAndGetOrderId(2);

        mockMvc.perform(as(attendee, get("/api/orders/" + orderId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(orderId))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.eventId").value(eventId))
                .andExpect(jsonPath("$.eventTitle").value("Original title"))
                .andExpect(jsonPath("$.eventStatus").value("PUBLISHED"))
                .andExpect(jsonPath("$.totalAmount").value(50.0))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.tickets", hasSize(2)))
                .andExpect(jsonPath("$.tickets[0].ticketTypeName").value("General"));
    }

    @Test
    void someoneElsesOrderLooksLikeItDoesNotExist() throws Exception {
        int orderId = buyAndGetOrderId(1);
        User stranger = createUser(User.Role.ATTENDEE);

        mockMvc.perform(as(stranger, get("/api/orders/" + orderId))).andExpect(status().isNotFound());
        cancel(stranger, orderId).andExpect(status().isNotFound());

        assertThat(available()).isEqualTo(STOCK - 1);
    }

    @Test
    void cancellingPutsTheTicketsBackInStock() throws Exception {
        int orderId = buyAndGetOrderId(3);
        assertThat(available()).isEqualTo(STOCK - 3);

        cancel(attendee, orderId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.tickets[*].status", everyItem(is("CANCELLED"))));

        assertThat(available()).isEqualTo(STOCK);
        assertThat(activeTickets()).isZero();
    }

    @Test
    void ordersCannotBeCancelledAfterTheEventStarted() throws Exception {
        int orderId = buyAndGetOrderId(1);
        startEvent();

        cancel(attendee, orderId).andExpect(status().isConflict());

        assertThat(available()).isEqualTo(STOCK - 1);
    }

    @Test
    void cancellingTheSameOrderManyTimesAtOnceRestoresStockOnlyOnce() throws Exception {
        int orderId = buyAndGetOrderId(1);
        buy(5).andExpect(status().isOk());

        List<Integer> statuses = sendAtOnce(Collections.nCopies(10, () -> cancel(attendee, orderId)));

        assertThat(statuses).containsOnly(200, 409).containsOnlyOnce(200);
        assertThat(available()).isEqualTo(STOCK - 5);
    }

    @Test
    void stockStaysCorrectWhenPeopleCancelAndBuyAtTheSameTime() throws Exception {
        List<Callable<ResultActions>> requests = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            int orderId = buyAndGetOrderId(1);
            requests.add(() -> cancel(attendee, orderId));
            requests.add(() -> buy(1));
        }

        assertThat(sendAtOnce(requests)).containsOnly(200);

        assertThat(activeTickets()).isEqualTo(5);
        assertThat(available()).isEqualTo(STOCK - 5);
    }

    @Test
    void eventWithOnlyCancelledOrdersIsKeptForTheOrderHistory() throws Exception {
        cancel(attendee, buyAndGetOrderId(1)).andExpect(status().isOk());

        mockMvc.perform(as(organizer, delete("/api/events/" + eventId))).andExpect(status().isConflict());
    }

    private int buyAndGetOrderId(int quantity) throws Exception {
        String body = buy(quantity).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.orderId");
    }

    private ResultActions cancel(User user, int orderId) throws Exception {
        return mockMvc.perform(as(user, post("/api/orders/" + orderId + "/cancel")));
    }

    private void startEvent() {
        jdbc.update("update events set start_date = ? where id = ?", LocalDateTime.now(ZoneOffset.UTC).minusHours(1), eventId);
    }

    private int activeTickets() {
        return jdbc.queryForObject("select count(*) from tickets where ticket_type_id = ? and status = 'ACTIVE'",
                Integer.class, ticketTypeId);
    }
}
