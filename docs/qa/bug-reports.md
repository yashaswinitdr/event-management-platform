# Bug Reports

Real bugs found while testing this project in December 2026. All were present in commit `d53a2cb` and are fixed now.

Severity is how much damage a bug does. Priority is how soon it should be fixed.

## BUG-01: Anyone can register as an administrator
| | |
|---|---|
| Severity / priority | Critical / high |
| Found | 2026-12-21, by calling the running app |
| Requirement | R1 |

**Steps**
1. Without logging in, send `POST /api/auth/register` with valid data and `"role": "ADMIN"`.

**Expected:** 400, no account is created.
**Actual:** 201, an account with the role `ADMIN` is created.

**Impact:** No admin endpoint existed yet, so nothing could be misused at that moment. Every admin feature added later would have been open to everyone.
**Cause:** The registration used the role from the request without checking it.
**Fix:** `AuthService` rejects the role `ADMIN`.
**Regression test:** `AuthServiceTest.registerUser_rejectsAdminRole`, and Postman: Registering as admin is rejected

## BUG-02: Tickets can be bought for cancelled events
| | |
|---|---|
| Severity / priority | High / high |
| Found | 2026-12-22, by reading the purchase code, then confirmed with a failing test |
| Requirement | R4 |

**Steps**
1. Create an event with tickets and set its status to `CANCELLED`.
2. As attendee, send `POST /api/orders/purchase` for one ticket.

**Expected:** 409, stock unchanged.
**Actual:** 200, the ticket is sold. The same happened for draft, completed and already started events.

**Impact:** People buy tickets for an event that will not take place.
**Cause:** The purchase checked the stock, but not the status or start date of the event.
**Fix:** `OrderService` sells only for published events that have not started.
**Regression tests:** `OrderLifecycleIT.ticketsAreOnlySoldForPublishedEvents`, `OrderLifecycleIT.ticketsAreNotSoldAfterTheEventStarted`

## BUG-03: Wrong input and missing rights return 500
| | |
|---|---|
| Severity / priority | Medium / high |
| Found | 2026-12-21, by calling the running app |
| Requirement | R7 |

**Steps**
1. As attendee, send `POST /api/orders/purchase` with `"quantity": 0`.
2. As organizer, send the same request with `"quantity": 1`.

**Expected:** 400 for step 1, 403 for step 2.
**Actual:** 500 "Unexpected error" for both.

**Impact:** Clients cannot tell the user what is wrong, and monitoring would report server failures that are not real.
**Cause:** One handler for all exceptions also caught the validation and access errors of Spring.
**Fix:** `GlobalExceptionHandler` handles these errors separately, and real 500 errors are now written to the log.
**Regression tests:** `ApiErrorResponseTest.invalidField_returns400AndNamesTheField`, `ApiErrorResponseTest.organizerBuyingTickets_returns403`

## BUG-04: Ticket sales end at the wrong time
| | |
|---|---|
| Severity / priority | High / high |
| Found | 2026-12-22, by reading the code while building the website, then confirmed with a failing test |
| Requirement | R4 |

**Steps**
1. Create an event in Honolulu that starts in one hour, local time.
2. As attendee, buy one ticket.

**Expected:** 200, the event has not started.
**Actual:** 409. For an event in Tokyo it was the other way round: tickets were still sold an hour after the start.

**Impact:** Organizers lose sales, or people buy tickets for an event that has already started.
**Cause:** The start is a local time at the venue, but the code compared it with the clock of the server. The event did not store its time zone.
**Fix:** Events have a time zone (migration `V3`), and `Event.hasStarted` compares in that zone. Events that existed before keep UTC.
**Regression test:** `OrganizerEventsIT.salesEndWhenTheEventStartsInItsOwnTimeZone`

## BUG-05: Text that is too long returns 500
| | |
|---|---|
| Severity / priority | Medium / medium |
| Found | 2026-12-22, by comparing the request rules with the database columns, then confirmed with a failing test |
| Requirement | R7 |

**Steps**
1. As organizer, create an event with a title of 256 characters.

**Expected:** 400, the error names `title`.
**Actual:** 500 "Unexpected error". The same happened for location, venue, category and very high prices. A price with three decimals was accepted.

**Impact:** People do not learn what to change, and the server log fills with errors that are not server failures.
**Cause:** The database limited the length, but the request validation did not.
**Fix:** The request fields have the same limits as the columns, also for registration and ticket types.
**Regression tests:** `OrganizerEventsIT.textMustFitInTheDatabase`, `OrganizerEventsIT.priceMustFitInTheDatabase`, `ApiContractIT.accounts`

## BUG-06: An event can end before it starts
| | |
|---|---|
| Severity / priority | Low / medium |
| Found | 2026-12-22, by reading the code while building the event form, then confirmed with a failing test |
| Requirement | R7 |

**Steps**
1. As organizer, create an event whose end is one minute before its start.

**Expected:** 400.
**Actual:** 201, the event is saved.

**Impact:** The event page shows an impossible time.
**Cause:** Each date was checked alone, never both together.
**Fix:** `EventService` rejects an end that is not after the start, when creating and when updating.
**Regression test:** `OrganizerEventsIT.endMustBeAfterTheStart`

## BUG-07: Ticket types change places after a sale
| | |
|---|---|
| Severity / priority | Low / medium |
| Found | 2026-12-22, by using the website, then confirmed with a failing test |
| Requirement | none, found by exploring |

**Steps**
1. Publish an event with two ticket types.
2. Buy one ticket of the first type and open the event again.

**Expected:** The ticket types keep their order.
**Actual:** The first type is now last.

**Impact:** The list moves while people are buying, so they can pick the wrong ticket.
**Cause:** The query had no order, and PostgreSQL then returns updated rows last.
**Fix:** `Event.ticketTypes` is always ordered by id.
**Regression test:** `OrganizerEventsIT.ticketTypesKeepTheirOrderAfterASale`
