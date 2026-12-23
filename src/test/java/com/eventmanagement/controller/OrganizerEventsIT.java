package com.eventmanagement.controller;

import com.eventmanagement.entity.User;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** What organizers see of their own events, and which events they can save. */
class OrganizerEventsIT extends ApiIntegrationTest {

    @Autowired
    private ObjectMapper json;

    @Test
    void listShowsMyEventsWithEveryStatusLatestFirst() throws Exception {
        int draft = createAndGetId(organizer, Map.of("startDate", "2031-01-01T18:00:00", "endDate", "2031-01-01T20:00:00"));
        createAndGetId(createUser(User.Role.ORGANIZER), Map.of());

        mockMvc.perform(as(organizer, get("/api/organizer/events")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].id").value(draft))
                .andExpect(jsonPath("$.items[0].status").value("DRAFT"))
                .andExpect(jsonPath("$.items[1].id").value(eventId));
        mockMvc.perform(as(organizer, get("/api/organizer/events?page=1&size=1")))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(eventId));
    }

    @Test
    void ownerCanOpenADraftAndNobodyElseCan() throws Exception {
        int draft = createAndGetId(organizer, Map.of());

        mockMvc.perform(as(organizer, get("/api/organizer/events/" + draft)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"));
        mockMvc.perform(as(createUser(User.Role.ORGANIZER), get("/api/organizer/events/" + draft))).andExpect(status().isNotFound());
        mockMvc.perform(as(attendee, get("/api/organizer/events/" + draft))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/events/" + draft)).andExpect(status().isNotFound());
    }

    /** Honolulu is behind and Tokyo is ahead of most servers, so comparing with the server's clock gives the wrong answer. */
    @ParameterizedTest
    @CsvSource({"Pacific/Honolulu, 1, 200", "Pacific/Honolulu, -1, 409", "Asia/Tokyo, 1, 200", "Asia/Tokyo, -1, 409"})
    void salesEndWhenTheEventStartsInItsOwnTimeZone(String zone, int startsInHours, int expected) throws Exception {
        LocalDateTime start = LocalDateTime.now(ZoneId.of(zone)).plusHours(startsInHours).truncatedTo(ChronoUnit.SECONDS);
        String event = create(organizer, Map.of("status", "PUBLISHED", "timeZone", zone,
                "startDate", start.toString(), "endDate", start.plusHours(3).toString()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int type = JsonPath.read(event, "$.ticketTypes[0].id");

        mockMvc.perform(as(attendee, post("/api/orders/purchase")).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("ticketTypeId", type, "quantity", 1)))).andExpect(status().is(expected));
    }

    @Test
    void timeZoneIsKeptWhenAnUpdateLeavesItOut() throws Exception {
        int id = createAndGetId(organizer, Map.of("timeZone", "America/New_York"));

        mockMvc.perform(as(organizer, put("/api/events/" + id)).contentType(MediaType.APPLICATION_JSON).content(body(Map.of())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timeZone").value("America/New_York"));
    }

    @Test
    void ticketTypesKeepTheirOrderAfterASale() throws Exception {
        String event = create(organizer, Map.of("status", "PUBLISHED", "ticketTypes", List.of(
                Map.of("name", "First", "price", 25, "quantity", 10), Map.of("name", "Second", "price", 40, "quantity", 10))))
                .andReturn().getResponse().getContentAsString();
        mockMvc.perform(as(attendee, post("/api/orders/purchase")).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("ticketTypeId", JsonPath.read(event, "$.ticketTypes[0].id"), "quantity", 1))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/events/" + JsonPath.read(event, "$.id")))
                .andExpect(jsonPath("$.ticketTypes[0].name").value("First"))
                .andExpect(jsonPath("$.ticketTypes[1].name").value("Second"));
    }

    @Test
    void unknownTimeZoneIsRejected() throws Exception {
        create(organizer, Map.of("timeZone", "Mars/Olympus")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unknown time zone"));
    }

    @ParameterizedTest
    @CsvSource({"2030-06-01T17:59:00", "2030-06-01T18:00:00"})
    void endMustBeAfterTheStart(String end) throws Exception {
        create(organizer, Map.of("endDate", end)).andExpect(status().isBadRequest());
        mockMvc.perform(as(organizer, put("/api/events/" + eventId)).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("endDate", end)))).andExpect(status().isBadRequest());
    }

    /** The limits are the column sizes in the database. Without a check, longer text fails there and returns 500. */
    @ParameterizedTest
    @CsvSource({"title, 255", "location, 255", "venueName, 255", "category, 50"})
    void textMustFitInTheDatabase(String field, int limit) throws Exception {
        create(organizer, Map.of(field, "x".repeat(limit))).andExpect(status().isCreated());
        create(organizer, Map.of(field, "x".repeat(limit + 1))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors." + field).exists());
    }

    @ParameterizedTest
    @CsvSource({"General, 99999999.99, 201", "General, 100000000, 400", "General, 9.999, 400"})
    void priceMustFitInTheDatabase(String name, String price, int expected) throws Exception {
        create(organizer, Map.of("ticketTypes", List.of(Map.of("name", name, "price", new BigDecimal(price), "quantity", 1))))
                .andExpect(status().is(expected));
    }

    private ResultActions create(User user, Map<String, Object> changes) throws Exception {
        return mockMvc.perform(as(user, post("/api/events")).contentType(MediaType.APPLICATION_JSON).content(body(changes)));
    }

    private int createAndGetId(User user, Map<String, Object> changes) throws Exception {
        return JsonPath.read(create(user, changes).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    private String body(Map<String, Object> changes) throws Exception {
        Map<String, Object> event = new HashMap<>(Map.of("title", "Mine", "location", "Test",
                "startDate", "2030-06-01T18:00:00", "endDate", "2030-06-01T23:00:00",
                "ticketTypes", List.of(Map.of("name", "General", "price", 25, "quantity", 10))));
        event.putAll(changes);
        return json.writeValueAsString(event);
    }
}
