# Test Plan: Event Ticketing Platform

## Goal
Show that people can buy and cancel tickets safely, and that users only reach what their role allows.

## Scope
**Tested:** accounts and login, event management and search, buying and cancelling, admin reports, error responses, API documentation, database migrations, health checks.

**Not tested:**
| Gap | Reason |
|---|---|
| Load and response times | The concurrency tests check correct results, not speed |
| Browsers other than Chrome | The browser tests run in Chrome only |
| Real payments | Not part of the application |
| Repeated wrong passwords | The application has no login attempt limit yet |
| The AWS setup on real AWS | Checked with a fake AWS provider only |

## Requirements
There was no written specification. These requirements describe the intended behaviour and were written down while testing.

| ID | Requirement |
|---|---|
| R1 | Visitors can register as attendee or organizer and log in. Nobody can make themselves an admin. |
| R2 | Only organizers create events, and only the owner changes them. |
| R3 | Everyone can search published events. Other events are visible only to their organizer. |
| R4 | Tickets are sold only for published events that have not started in their own time zone, and never more than exist. |
| R5 | Buyers see and cancel only their own orders. Cancelled tickets go back in stock exactly once. |
| R6 | Only admins see reports and users. Cancelled orders are not counted as revenue. |
| R7 | Wrong requests get a clear 4xx error, never a 500, and errors do not reveal internal details. |

## Risks, highest first
| Risk | How it is tested |
|---|---|
| Overselling when many people buy at once | 50 simultaneous buyers, 10 rounds, real PostgreSQL |
| Someone gets rights they should not have | Every protected endpoint is called without a token, wrong roles are tried |
| Stock becomes wrong after cancelling or editing | Buying, cancelling and editing at the same moment |
| An API change breaks clients | Responses are compared with `docs/openapi.json` |

## Test levels
| Level | Tools | Needs |
|---|---|---|
| Unit | JUnit 5, Mockito | Nothing |
| Integration | Spring MockMvc, JUnit 5 | PostgreSQL in Docker |
| API contract | REST Assured, OpenAPI | PostgreSQL in Docker |
| End to end, API | Postman, Newman | The whole app in Docker |
| End to end, browser | Playwright | The whole project in Docker, Chrome |

## Test data
Each test creates its own users and events with unique names. The Java tests delete them afterwards. Postman data stays, so run it only against a test database.

## When testing is done
- All automated tests pass.
- Every requirement has at least one test case that passes.
- No open bug with severity critical or high.
