# Box Office: the website

The website of the event ticketing platform, built with React, TypeScript, Vite and Tailwind CSS.

People can search events, see event details, create an account, log in, buy tickets, see their orders and cancel them. Organizers create, edit, publish, cancel and delete events. Admins see the sales report and the users.

## Run it
You need Node.js 22.12 or newer, and the backend running on port 8091 (`APP_PORT=8091` in the `.env` file one folder up, then `docker compose up -d --build --wait`). For another address, set `API_URL`.
```bash
npm install
npm run dev
```
Open http://localhost:5173.

## Example events
Add `DEMO_PASSWORD=` with a password of at least 6 characters to `../.env`, then run:
```bash
npm run demo-data
```
This creates 12 events, an organizer and an attendee through the API. Running it again changes nothing. Do not use it on a real system.

## Commands
| Command | What it does |
|---|---|
| `npm test` | Runs the unit tests |
| `npm run e2e` | Runs the browser tests, see below |
| `npm run build` | Checks the types and builds the website into `dist` |
| `npm run api:types` | Creates `src/api/schema.ts` again after `docs/openapi.json` changed |

## Browser tests
The Playwright tests need the whole project in Docker (`docker compose up -d --build --wait` one folder up) and Google Chrome.
```bash
npm run e2e
```
Each test creates its own users and events and deletes them afterwards. To test the development server, set `BASE_URL=http://localhost:5173`. When a test fails, Playwright saves a trace with every step and prints the command to open it.

## How it works
- **Types from the API contract:** `src/api/schema.ts` is generated from `docs/openapi.json`. When a field changes in the backend and the types are generated again, `npm run build` shows every place that needs a change.
- **Loaders:** each page has a loader that gets its data before the page is shown. React Router cancels old requests when you click somewhere else.
- **Forms and actions:** a sent form runs the action of its page, for example "buy". After an action, React Router runs the loaders again, so stock and orders on screen are always fresh.
- **Production:** `nginx.conf` serves the built files, sends unknown addresses to the React app, and allows only scripts from this website (Content Security Policy).
- **Login:** the token is kept in `sessionStorage` until the tab closes and is sent with every API request. When it expires, people log in again and return to the page they were on. A script injected into the page could read the token. An HttpOnly cookie would be safer, but needs CSRF protection in the backend.
- **The API decides:** the website hides buttons people cannot use, but the backend checks every role, owner and stock count itself.
- **Unclear answers:** if the connection breaks while buying, the website asks people to check My orders first, so they do not buy twice.
- **Time zones:** an event stores the time zone of its venue. The website shows it next to the time, for example "8:00 PM to 11:00 PM ET".
- **Search in the address:** filters are part of the page address, so a search can be shared, and the back button works.
- **No CORS setup:** the browser only talks to Vite (or nginx in Docker), which passes `/api` on to Spring Boot.
