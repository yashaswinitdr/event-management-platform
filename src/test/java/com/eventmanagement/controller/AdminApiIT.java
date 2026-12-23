package com.eventmanagement.controller;

import com.eventmanagement.entity.TicketType;
import com.eventmanagement.entity.User;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminApiIT extends ApiIntegrationTest {

    private User admin;

    @BeforeEach
    void createAdminAndMakeTheEventFirstInTheReport() {
        admin = createUser(User.Role.ADMIN);
        jdbc.update("update events set start_date = '2999-01-01', end_date = '2999-01-02' where id = ?", eventId);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/admin/reports/events", "/api/admin/users"})
    void onlyAdminsGetIn(String path) throws Exception {
        mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
        mockMvc.perform(as(attendee, get(path))).andExpect(status().isForbidden());
        mockMvc.perform(as(organizer, get(path))).andExpect(status().isForbidden());
        mockMvc.perform(as(admin, get(path))).andExpect(status().isOk());
    }

    @Test
    void reportCountsEverySaleOnceAndIgnoresCancelledOrders() throws Exception {
        Long general = ticketTypeId;
        Long vip = ticketTypeRepository.save(TicketType.builder()
                .event(eventRepository.getReferenceById(eventId))
                .name("VIP")
                .price(new BigDecimal("100.00"))
                .quantity(5)
                .available(5)
                .build()).getId();
        buy(2).andExpect(status().isOk());
        buy(1).andExpect(status().isOk());
        ticketTypeId = vip;
        buy(3).andExpect(status().isOk());
        ticketTypeId = general;
        String cancelled = buy(4).andReturn().getResponse().getContentAsString();
        mockMvc.perform(as(attendee, post("/api/orders/" + JsonPath.read(cancelled, "$.orderId") + "/cancel")))
                .andExpect(status().isOk());
        // A later price change must not rewrite past revenue.
        jdbc.update("update ticket_types set price = 999 where event_id = ?", eventId);

        mockMvc.perform(as(admin, get("/api/admin/reports/events")))
                .andExpect(jsonPath("$.items[0].eventId").value(eventId))
                .andExpect(jsonPath("$.items[0].capacity").value(15))
                .andExpect(jsonPath("$.items[0].ticketsSold").value(6))
                .andExpect(jsonPath("$.items[0].orders").value(3))
                .andExpect(jsonPath("$.items[0].revenue").value(375.0));
    }

    @Test
    void reportShowsZeroForAnEventWithoutSales() throws Exception {
        jdbc.update("delete from ticket_types where event_id = ?", eventId);

        mockMvc.perform(as(admin, get("/api/admin/reports/events")))
                .andExpect(jsonPath("$.items[0].eventId").value(eventId))
                .andExpect(jsonPath("$.items[0].capacity").value(0))
                .andExpect(jsonPath("$.items[0].ticketsSold").value(0))
                .andExpect(jsonPath("$.items[0].orders").value(0))
                .andExpect(jsonPath("$.items[0].revenue").value(0));
    }

    @Test
    void userListIsFilteredByRoleAndNeverContainsThePasswordHash() throws Exception {
        mockMvc.perform(as(admin, get("/api/admin/users?role=ORGANIZER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].email").value(organizer.getEmail()))
                .andExpect(jsonPath("$.items[*].role", everyItem(is("ORGANIZER"))))
                .andExpect(content().string(not(containsString("not-a-real-hash"))));
        mockMvc.perform(as(admin, get("/api/admin/users")))
                .andExpect(jsonPath("$.items[0].email").value(admin.getEmail()));
        mockMvc.perform(as(admin, get("/api/admin/users?role=KING"))).andExpect(status().isBadRequest());
    }
}
