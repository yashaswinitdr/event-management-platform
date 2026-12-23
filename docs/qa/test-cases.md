# Test Cases

Each case names the automated test that covers it. "Postman" means a request in `postman/event-ticketing.postman_collection.json`. Requirements R1 to R7 are in the [test plan](test-plan.md).

| ID | Req. | Steps | Expected result | Automated by |
|---|---|---|---|---|
| TC-01 | R1 | Register as attendee, then log in | 201, then 200 with a token | `ApiContractIT.accounts` |
| TC-02 | R1 | Register with an email that is already used | 400 | Postman: Same email again is rejected |
| TC-03 | R1 | Register with role `ADMIN` | 400, no account created | `AuthServiceTest.registerUser_rejectsAdminRole` |
| TC-04 | R1 | Log in with a wrong password | 401 | Postman: Wrong password is rejected |
| TC-05 | R2 | Create an event as attendee | 403 | Postman: Creating as attendee is rejected |
| TC-06 | R2 | Delete an event of another organizer | 403 | `ApiErrorResponseTest.organizerDeletingSomeoneElsesEvent_returns403` |
| TC-07 | R2 | Sell 3 of 10 tickets, then set the quantity to 20 | 17 available | `EventEditingIT.editingKeepsTheTicketTypeAndItsSoldCount` |
| TC-08 | R2 | Sell 3 tickets, then set the quantity to 2 | 409, nothing changed | `EventEditingIT.quantityCannotDropBelowTicketsSold` |
| TC-09 | R2 | Sell 3 tickets, then set the quantity to 3 (boundary) | 200, 0 available | `EventEditingIT.quantityCanDropToExactlyTicketsSold` |
| TC-10 | R3 | Search without filters while a draft exists | The draft is not listed | `EventSearchIT.withoutFiltersReturnsPublishedEventsBySoonestStart` |
| TC-11 | R3 | Search for `%` | Only events that contain the character `%` | `EventSearchIT.wildcardCharactersAreSearchedAsPlainText` |
| TC-12 | R4 | 50 people buy at once, 10 tickets exist | 10 succeed, 40 are told it is sold out | `OrderPurchaseConcurrencyIT.neverSellsMoreTicketsThanExist` |
| TC-13 | R4 | Buy for a draft, cancelled or completed event | 409, stock unchanged | `OrderLifecycleIT.ticketsAreOnlySoldForPublishedEvents` |
| TC-14 | R4 | Buy after the event started | 409, stock unchanged | `OrderLifecycleIT.ticketsAreNotSoldAfterTheEventStarted` |
| TC-15 | R5 | Buy 3 tickets, then cancel | Order and tickets cancelled, stock back to 10 | `OrderLifecycleIT.cancellingPutsTheTicketsBackInStock` |
| TC-16 | R5 | Send 10 cancel requests for one order at once | One 200, nine 409, stock returned once | `OrderLifecycleIT.cancellingTheSameOrderManyTimesAtOnceRestoresStockOnlyOnce` |
| TC-17 | R5 | Open or cancel an order of another user | 404, order unchanged | `OrderLifecycleIT.someoneElsesOrderLooksLikeItDoesNotExist` |
| TC-18 | R6 | Open admin endpoints without a token, as attendee and as organizer | 401, 403, 403 | `AdminApiIT.onlyAdminsGetIn` |
| TC-19 | R6 | Two ticket types, 3 orders and 1 cancelled order, then open the report | Each sale counted once, the cancelled order not counted | `AdminApiIT.reportCountsEverySaleOnceAndIgnoresCancelledOrders` |
| TC-20 | R7 | Buy 0 tickets | 400, the error names `quantity` | `ApiErrorResponseTest.invalidField_returns400AndNamesTheField` |
| TC-21 | R7 | Send broken JSON | 400 | `ApiErrorResponseTest.malformedJson_returns400` |
| TC-22 | R7 | Cause an unexpected error in the server | 500 without internal details | `ApiErrorResponseTest.unexpectedError_returns500WithoutLeakingDetails` |
| TC-23 | R2 | List my events while another organizer has a draft | Only my events, drafts included | `OrganizerEventsIT.listShowsMyEventsWithEveryStatusLatestFirst` |
| TC-24 | R3 | Open the draft of another organizer | 404 | `OrganizerEventsIT.ownerCanOpenADraftAndNobodyElseCan` |
| TC-25 | R4 | Buy one hour before and one hour after the start, for events in Honolulu and Tokyo | 200 before, 409 after | `OrganizerEventsIT.salesEndWhenTheEventStartsInItsOwnTimeZone` |
| TC-26 | R7 | Create an event with a text of exactly the maximum length, then one character more | 201, then 400 | `OrganizerEventsIT.textMustFitInTheDatabase` |
| TC-27 | R7 | Create an event that ends before or exactly when it starts | 400 | `OrganizerEventsIT.endMustBeAfterTheStart` |
| TC-28 | R1, R3, R4, R5 | In the browser, on desktop and phone: search, register, buy 2 tickets, cancel | Tickets shown, stock goes down by 2 and back up | Playwright: `buying.spec.ts` |
| TC-29 | R4 | Open an event with 5 tickets, someone else buys 4, then buy 3 | The reason and "Only 1 left" are shown | Playwright: `buying.spec.ts` |
| TC-30 | R2, R3 | In the browser: save a draft, publish it, cancel it | Visitors find the event only while it is published | Playwright: `managing.spec.ts` |
| TC-31 | R6 | Open the admin and organizer pages as attendee | "Your account cannot open this page" | Playwright: `managing.spec.ts` |

## Manual checks
| ID | Steps | Expected result | Result |
|---|---|---|---|
| MC-01 | Start the app in Docker, stop the database, call both health checks | Liveness 200, readiness 503 | Passed on 2026-12-22 |
| MC-02 | Start the database again, call both health checks | Both 200 | Passed on 2026-12-22 |
