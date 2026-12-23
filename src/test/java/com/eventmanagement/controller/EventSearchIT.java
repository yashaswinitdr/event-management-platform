package com.eventmanagement.controller;

import com.eventmanagement.entity.Event;
import com.eventmanagement.entity.TicketType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Searching published events. Every search also filters on a unique city, so other rows in the database do not matter. */
class EventSearchIT extends ApiIntegrationTest {

    private final String city = "City-" + UUID.randomUUID();

    @BeforeEach
    void createEvents() {
        createEvent("Jazz Night", "Live saxophone", "MUSIC", "2031-05-10T20:00:00", Event.EventStatus.PUBLISHED);
        createEvent("Rock Festival", "Loud guitars", "MUSIC", "2031-06-15T23:30:00", Event.EventStatus.PUBLISHED);
        createEvent("Java Meetup", "100% free jazz-free talks", "TECH", "2031-07-20T18:00:00", Event.EventStatus.PUBLISHED);
        createEvent("Secret Jazz", "Not announced yet", "MUSIC", "2031-05-01T18:00:00", Event.EventStatus.DRAFT);
    }

    @Test
    void withoutFiltersReturnsPublishedEventsBySoonestStart() throws Exception {
        search().andExpect(titles("Jazz Night", "Rock Festival", "Java Meetup"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "q=JAZZ                          | Jazz Night,Java Meetup",
            "q=saxophone                     | Jazz Night",
            "category=music                  | Jazz Night,Rock Festival",
            "category=MUSIC&q=guitars        | Rock Festival",
            "from=2031-06-15                 | Rock Festival,Java Meetup",
            "to=2031-06-15                   | Jazz Night,Rock Festival",
            "from=2031-06-15&to=2031-06-15   | Rock Festival",
            "q=&category=                    | Jazz Night,Rock Festival,Java Meetup",
    })
    void filters(String query, String expectedTitles) throws Exception {
        search(query.split("&")).andExpect(titles(expectedTitles.split(",")));
    }

    @Test
    void wildcardCharactersAreSearchedAsPlainText() throws Exception {
        search("q=%").andExpect(titles("Java Meetup"));
        search("q=_").andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void resultsComeInPages() throws Exception {
        search("page=1", "size=2")
                .andExpect(titles("Java Meetup"))
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @ParameterizedTest
    @CsvSource({"from=tomorrow,from", "size=101,size", "page=-1,page"})
    void invalidParameterReturns400AndNamesTheField(String query, String field) throws Exception {
        search(query)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors." + field).exists());
    }

    @Test
    void fromAfterToReturns400() throws Exception {
        search("from=2031-06-02", "to=2031-06-01").andExpect(status().isBadRequest());
    }

    @Test
    void moreResultsDoNotRunMoreQueries() throws Exception {
        long queriesForOneEvent = countQueries(() -> search("q=saxophone"));
        long queriesForThreeEvents = countQueries(this::search);

        assertThat(queriesForThreeEvents).isEqualTo(queriesForOneEvent);
    }

    private ResultActions search(String... parameters) throws Exception {
        var request = get("/api/events").param("location", city.toUpperCase());
        for (String parameter : parameters) {
            String[] nameAndValue = parameter.strip().split("=", 2);
            request.param(nameAndValue[0], nameAndValue[1]);
        }
        return mockMvc.perform(request);
    }

    private static org.springframework.test.web.servlet.ResultMatcher titles(String... titles) {
        return jsonPath("$.items[*].title", contains(titles));
    }

    private void createEvent(String title, String description, String category, String start, Event.EventStatus status) {
        LocalDateTime startDate = LocalDateTime.parse(start);
        Event event = eventRepository.save(Event.builder()
                .organizer(organizer)
                .title(title)
                .description(description)
                .category(category)
                .location("Hall 1, " + city)
                .startDate(startDate)
                .endDate(startDate.plusHours(3))
                .status(status)
                .build());
        ticketTypeRepository.save(TicketType.builder()
                .event(event)
                .name("General")
                .price(new BigDecimal("10.00"))
                .quantity(5)
                .available(5)
                .build());
    }
}
