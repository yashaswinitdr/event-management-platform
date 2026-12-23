## Event Ticketing Platform

A Ticketmaster/Eventbrite‑style platform where organizers create events and attendees buy tickets. Spring Boot backend, React and TypeScript website.

### Features
- **User authentication**: Register/login with JWT, roles: `ATTENDEE`, `ORGANIZER`, `ADMIN`.
- **Event management**: Organizers can create, update, delete events with multiple ticket types; public can browse published events.
- **Ticketing & orders**: Attendees purchase tickets; orders and individual tickets are stored with unique codes.
- **Inventory safety**: Uses transactional logic to prevent overselling under concurrent purchases.
- **Error handling**: Centralized exception handling with clear HTTP responses.

### Tech Stack
- **Language**: Java 17
- **Framework**: Spring Boot 3.2.x
- **Database**: PostgreSQL 15+
- **Security**: Spring Security + JWT (JJWT)
- **Migrations**: Flyway
- **API docs**: OpenAPI / Swagger UI
- **Health checks**: Spring Boot Actuator
- **Build and run**: Maven, Docker, Docker Compose
- **Website**: React, TypeScript, Vite, Tailwind CSS, nginx
- **Tests**: JUnit 5, Mockito, Spring MockMvc, REST Assured, OpenAPI contract tests, Postman + Newman, Vitest, Playwright
- **CI**: GitHub Actions

### Project Structure (high level)
- `src/main/java/com/eventmanagement`
  - `EventManagementApplication.java` – main Spring Boot entrypoint
  - `entity` – JPA entities (`User`, `Event`, `TicketType`, `Order`, `Ticket`)
  - `repository` – Spring Data JPA repositories
  - `security` – JWT provider, filter, security configuration
  - `service` – business logic for auth, events, orders, current user
  - `controller` – REST controllers for auth, events, and orders
  - `exception` – custom exceptions and global exception handler
- `src/main/resources/application.properties` – DB + JWT configuration
- `src/main/resources/db/migration` – Flyway database migrations

### Quick Start
You need Docker.
1. Copy `.env.example` to `.env` and fill in `DB_PASSWORD` and `JWT_SECRET` (at least 32 characters). `.env` is git-ignored, and neither value has a default.
   To generate a random value in PowerShell (run it once for each):
   ```powershell
   -join ((1..2) | ForEach-Object { [guid]::NewGuid().ToString('N') })
   ```
2. Start the website, the app and the database:
   ```bash
   docker compose up -d --build --wait
   ```
3. Open the website at `http://localhost:3000`, or the API documentation at `http://localhost:8080/swagger-ui.html`. To use protected endpoints, log in, copy the token, click **Authorize** and paste it.

`docker compose down` stops everything and keeps the data. Adding `-v` deletes the data too.

### Running Without Docker for the App
For development you can run only the database in Docker. You need Java 17. Maven is not needed, the repo includes the wrapper.
```bash
docker compose up -d --wait postgres
./mvnw spring-boot:run
```

### Configuration
| Variable | Required | Default |
|---|---|---|
| `DB_PASSWORD` | yes | none |
| `JWT_SECRET` | yes | none |
| `DB_URL` | no | `jdbc:postgresql://localhost:5432/event_platform` (`.env.example` uses port 5443, the Docker port) |
| `DB_USERNAME` | no | `postgres` |
| `PORT` | no | `8080` |
| `APP_PORT` | no | `8080`, the port on your computer when the app runs in Docker |
| `WEB_PORT` | no | `3000`, the port of the website on your computer when it runs in Docker |

Environment variables override `.env`.

### Database Migrations
Flyway creates and changes the tables when the app starts, using the files in `src/main/resources/db/migration`. To change the database, add a new file such as `V4__add_something.sql`. Never edit a file that has already run, because Flyway compares checksums and the app will refuse to start.

If you already have a database made with the old `schema.sql`, start the app once with `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true`. Flyway then treats the existing tables as version 1.

### Health Checks
| Endpoint | Fails when |
|---|---|
| `/actuator/health/liveness` | The app itself is broken and needs a restart |
| `/actuator/health/readiness` | The app cannot serve requests, for example because the database is down |

### Running the Tests
```bash
./mvnw test      # unit tests, no database needed
./mvnw verify    # unit tests plus integration tests (*IT), needs the PostgreSQL container
```

### Preventing Oversold Tickets
A purchase locks the ticket type row (`SELECT ... FOR UPDATE` style, through `PESSIMISTIC_WRITE`) before it checks stock, so buyers of the same ticket type take turns.

`OrderPurchaseConcurrencyIT` checks this with 50 buyers purchasing one ticket each at the same moment. Measured on 2026-12-21 on one laptop with PostgreSQL 16, 10 rounds (500 attempts) per cell:

| Setup | 10 tickets in stock | 50 tickets in stock |
|---|---|---|
| Row lock + `SERIALIZABLE` (before) | 10 sold, 490 serialization errors | 10 sold, 490 serialization errors |
| Row lock only (current) | 100 sold, 400 told "sold out" | 500 sold |
| No lock (temporary experiment) | 500 sold, 400 of them oversold | 500 sold, but the stock counter was wrong |

This is a worst case, because every buyer arrives at once.

### Error Responses
Errors are JSON: `{ "message", "timestamp" }`. Validation errors also include `fieldErrors`, for example `{ "quantity": "must be greater than 0" }`.

| Status | When |
|---|---|
| 400 | Invalid field, malformed JSON, or not enough tickets left |
| 401 | Missing or invalid token, or wrong password |
| 403 | Logged in, but wrong role or not the owner of the event |
| 404 | Not found |
| 405 | HTTP method not supported |
| 409 | The current state does not allow it, for example the event has orders or is not on sale |
| 500 | Unexpected error. Details go to the server log, never to the client |

### Core API Endpoints

#### Auth
- **POST** `/api/auth/register`
  - Body: `{ "email", "password", "firstName", "lastName", "role" }`
  - Roles: `ATTENDEE` or `ORGANIZER`. `ADMIN` is rejected, because anyone can call this endpoint.
    To make an existing user an admin, run `UPDATE users SET role = 'ADMIN' WHERE email = '...';` in the database.
  - Response: `{ "message", "userId" }`

- **POST** `/api/auth/login`
  - Body: `{ "email", "password" }`
  - Response: `{ "token", "email", "role" }`
  - Use `Authorization: Bearer <token>` for protected endpoints.

#### Events
- **POST** `/api/events` – create event (organizer only)
  - Auth: `ROLE_ORGANIZER`
  - Body (example):
    ```json
    {
      "title": "Music Festival",
      "description": "Annual festival",
      "location": "City Park",
      "venueName": "Main Stage",
      "startDate": "2026-06-01T18:00:00",
      "endDate": "2026-06-01T23:00:00",
      "timeZone": "America/New_York",
      "status": "PUBLISHED",
      "category": "MUSIC",
      "maxAttendees": 5000,
      "ticketTypes": [
        { "name": "General", "description": "GA", "price": 50.0, "quantity": 1000 },
        { "name": "VIP", "description": "Front row", "price": 150.0, "quantity": 100 }
      ]
    }
    ```

  - `startDate` and `endDate` are local times in `timeZone`, the zone of the venue. Without `timeZone` a new event uses UTC. Ticket sales end when the event starts in its own zone.

- **GET** `/api/events` – search published events, soonest first (public)
  - Optional filters: `q` (title or description), `category`, `location`, `from` and `to` (start day, `YYYY-MM-DD`, both included)
  - Paging: `page` (from 0) and `size` (1 to 100, default 20)
  - Example: `/api/events?q=jazz&category=music&from=2027-06-01&size=10`
  - Response: `{ "items": [ ... ], "page", "size", "totalItems", "totalPages" }`
- **GET** `/api/events/{id}` – get single published event (public)
- **PUT** `/api/events/{id}` – update event (organizer + owner)
  - `ticketTypes` replaces the whole list. Send the `id` of each ticket type you want to keep, and leave `id` out to add a new one.
  - Sold tickets are kept. Removing a ticket type that has orders, or setting its quantity below the number sold, returns 409.
- **DELETE** `/api/events/{id}` – delete event (organizer + owner). Returns 409 if the event has orders.
- **GET** `/api/organizer/events?page=0&size=20` – my own events in every status, latest start first (organizer)
- **GET** `/api/organizer/events/{id}` – one of my own events, also a draft. Another organizer's event returns 404.

#### Orders / Tickets
- **POST** `/api/orders/purchase`
  - Auth: `ROLE_ATTENDEE`
  - Body: `{ "ticketTypeId": 1, "quantity": 2 }`
  - Response: `{ "orderId", "status", "eventId", "eventTitle", "eventStatus", "createdAt", "totalAmount", "tickets": [ { "id", "ticketCode", "status", "ticketTypeId", "ticketTypeName" } ] }`
  - Returns 409 if the event is not published or has already started.
- **GET** `/api/orders?page=0&size=20` – my orders, newest first (`size` up to 100)
  - Response: `{ "items": [ ... ], "page", "size", "totalItems", "totalPages" }`
- **GET** `/api/orders/{id}` – one of my orders. Someone else's order returns 404.
- **POST** `/api/orders/{id}/cancel` – cancel my order and put its tickets back in stock
  - Returns 409 if it is already cancelled or the event has started. There is no real payment, so no money is refunded.
- All order endpoints need `ROLE_ATTENDEE`.

#### Admin
Both need `ROLE_ADMIN` and support `page` and `size`.
- **GET** `/api/admin/reports/events` – capacity, tickets sold, orders and revenue per event. Cancelled orders are not counted.
- **GET** `/api/admin/users?role=ORGANIZER` – users, newest first. `role` is optional.

### Website
`frontend/` contains the website, built with React and TypeScript. In Docker, nginx serves the built files and passes `/api` on to the app. See [frontend/README.md](frontend/README.md).

### QA Documents
- [Test plan](docs/qa/test-plan.md): scope, risks and requirements
- [Test cases](docs/qa/test-cases.md): each linked to a requirement and an automated test
- [Bug reports](docs/qa/bug-reports.md): real bugs found in this project

### Test Coverage
JaCoCo measures how much of the code the unit and integration tests run together. Code generated by Lombok is not counted.
```bash
./mvnw clean verify
```
Then open `target/site/jacoco/index.html`. Measured on 2026-12-22: **98.4% of lines (502 of 510) and 89.7% of branches (113 of 126)**. Coverage shows which code ran, not that every result was checked. GitHub Actions keeps the report of each run.

### API Contract Tests with REST Assured
`docs/openapi.json` is the contract: the description of every endpoint, field and status code. `ApiContractIT` sends real HTTP requests with REST Assured and checks that:
- the file is the same as what the code generates, so no API change goes unnoticed
- real responses match it, including the error responses
- every endpoint it marks as protected rejects calls without a token, also endpoints added later

After an intended API change, update the file and review its diff:
```bash
./mvnw verify -Dit.test=ApiContractIT -Dcontract.update=true
```

### API Tests with Postman and Newman
`postman/event-ticketing.postman_collection.json` tests the running app from the outside: accounts, events, buying, cancelling, admin rights and the error cases. Every run creates its own accounts and event, so it can be repeated.

- **In Postman:** import the file, set the `baseUrl` variable if the app is not on port 8080, and run the whole collection from top to bottom.
- **From the command line** (needs Node.js):
  ```bash
  npx newman run postman/event-ticketing.postman_collection.json --env-var baseUrl=http://localhost:8080
  ```

The three requests that need an admin are skipped unless `adminEmail` and `adminPassword` are set. `bash postman/run.sh` creates an admin in the Docker database and runs everything. Use it only with a test database, because the created accounts and orders stay there.

### Browser Tests with Playwright
`frontend/e2e/` tests the whole project like a user: a real browser, the website, the app and the database. The tests cover buying and cancelling (desktop and phone), a sold out surprise, login, the life of an event, and the admin pages. See [frontend/README.md](frontend/README.md#browser-tests).

### Continuous Integration
`.github/workflows/ci.yml` runs on every pull request and every push to `main`:
1. **Unit and integration tests** with a real PostgreSQL.
2. **Docker image and Postman API tests**: builds the image, starts the whole stack and runs the collection with Newman.
3. **Website**: checks that its API types match the contract, runs the unit tests, starts the whole project and runs the Playwright tests.
4. **Terraform check**: format, validation and tests with a fake AWS provider.

Passwords for these runs are generated each time and thrown away, so no secrets are stored in GitHub.

### AWS Demo
`infra/` contains Terraform for a short demo on AWS (EC2, RDS, ECR). It runs the API without the website, and costs about 1.15 USD per day until it is destroyed. See [infra/README.md](infra/README.md).

### Notes & Next Steps
- You can extend it with:
  - Real payment integration (Stripe, Razorpay, etc.).

