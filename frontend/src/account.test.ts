import { beforeEach, expect, test, vi } from 'vitest'

// The tests run in Node, so the few browser parts the code needs are replaced. The API client reads them on import.
const saved = new Map<string, string>()
const server = vi.fn<(request: Request) => Promise<Response>>()
vi.stubGlobal('window', { location: { origin: 'http://site.test' } })
vi.stubGlobal('sessionStorage', {
  getItem: (key: string) => saved.get(key) ?? null,
  setItem: (key: string, value: string) => saved.set(key, value),
  removeItem: (key: string) => saved.delete(key),
})
vi.stubGlobal('fetch', server)

const { getSession, nextPath, saveSession } = await import('./session')
const { loginAction } = await import('./pages/LoginPage')
const { registerAction } = await import('./pages/RegisterPage')
const { buyAction } = await import('./pages/EventPage')
const { cancelAction } = await import('./pages/OrderPage')
const { saveEventAction, myEventLoader } = await import('./pages/MyEventPage')
const { salesLoader, usersLoader } = await import('./pages/AdminPages')
const { ordersLoader } = await import('./pages/OrdersPage')

const session = { token: 'abc', email: 'a@example.com', role: 'ATTENDEE' }
const answer = (status: number, body: unknown) => server.mockResolvedValueOnce(Response.json(body, { status }))
const call = (path: string, fields?: Record<string, string>, id = '7') =>
  ({
    request: new Request(`http://site.test${path}`, fields && { method: 'POST', body: new URLSearchParams(fields) }),
    params: { id },
  }) as unknown as Parameters<typeof buyAction>[0]
const buy = () => buyAction(call('/events/7', { ticketTypeId: '3', quantity: '2' }))
const goesTo = (result: unknown) => (result as Response).headers.get('Location')

beforeEach(() => {
  saved.clear()
  server.mockReset()
})

test('login saves the session and returns to the page people came from', async () => {
  answer(200, session)
  const result = await loginAction(call('/login?next=%2Fevents%2F7', { email: ' a@example.com ', password: 'secret1' }))
  expect(goesTo(result)).toBe('/events/7')
  expect(getSession()).toEqual(session)
  expect(await server.mock.calls[0]![0].json()).toEqual({ email: 'a@example.com', password: 'secret1' })
})

test('a wrong password shows a message and saves nothing', async () => {
  answer(401, { message: 'Bad credentials' })
  expect(await loginAction(call('/login', { email: 'a@example.com', password: 'wrong' }))).toBe('The email or password is wrong.')
  expect(getSession()).toBeNull()
})

test.each(['https://evil.test', '//evil.test', '/\\evil.test', '/\t/evil.test', 'javascript:alert(1)'])(
  'login never leads to another site: %j',
  (next) => expect(nextPath(new Request(`http://site.test/login?${new URLSearchParams({ next })}`))).toBe('/'),
)

test('register creates an attendee and logs in', async () => {
  answer(201, { message: 'User registered', userId: 1 })
  answer(200, session)
  const result = await registerAction(call('/register', { firstName: 'Ada', lastName: 'L', email: 'a@example.com', password: 'secret1' }))
  expect(goesTo(result)).toBe('/')
  expect((await server.mock.calls[0]![0].json()).role).toBe('ATTENDEE')
  expect(getSession()).toEqual(session)
})

test('register can create an organizer, who starts at their own events', async () => {
  answer(201, { message: 'User registered', userId: 1 })
  answer(200, { ...session, role: 'ORGANIZER' })
  const fields = { role: 'ORGANIZER', firstName: 'Ada', lastName: 'L', email: 'a@example.com', password: 'secret1' }
  expect(goesTo(await registerAction(call('/register', fields)))).toBe('/my-events')
  expect((await server.mock.calls[0]![0].json()).role).toBe('ORGANIZER')
})

test('register shows field errors next to their fields', async () => {
  answer(400, { message: 'Validation failed', fieldErrors: { password: 'size must be between 6 and 2147483647' } })
  const result = await registerAction(call('/register', { firstName: 'Ada', lastName: 'L', email: 'a@example.com', password: 'x' }))
  expect(result).toEqual({ fields: { password: 'Use at least 6 characters, not only spaces.' } })
})

test('buying sends the token and opens the new order', async () => {
  saveSession(session)
  answer(200, { orderId: 42 })
  expect(goesTo(await buy())).toBe('/orders/42?new')
  const request = server.mock.calls[0]![0]
  expect(request.headers.get('Authorization')).toBe('Bearer abc')
  expect(await request.json()).toEqual({ ticketTypeId: 3, quantity: 2 })
})

test('buying shows why the API refused', async () => {
  saveSession(session)
  answer(400, { message: 'Not enough tickets available' })
  expect(await buy()).toBe('Not enough tickets available.')
})

test('when the connection breaks, people are told to check before buying again', async () => {
  saveSession(session)
  server.mockRejectedValueOnce(new TypeError('Failed to fetch'))
  expect(await buy()).toContain('Check My orders')
})

test('an expired login is removed and leads to the login page', async () => {
  saveSession(session)
  answer(401, { message: 'Authentication required' })
  expect(goesTo(await buy())).toBe('/login?next=%2Fevents%2F7')
  expect(getSession()).toBeNull()
})

test('orders need a login, and the API is not even asked', async () => {
  expect(goesTo(await ordersLoader(call('/orders?page=2')))).toBe('/login?next=%2Forders%3Fpage%3D2')
  expect(server).not.toHaveBeenCalled()
})

test('a refused cancel shows the reason', async () => {
  saveSession(session)
  answer(409, { message: 'Order is already cancelled' })
  expect(await cancelAction(call('/orders/7', {}))).toBe('Order is already cancelled.')
})

test('cancelling an event sends the saved event with only the status changed', async () => {
  saveSession({ ...session, role: 'ORGANIZER' })
  const type = { id: 3, name: 'General', description: null, price: 25, quantity: 10, available: 4 }
  const event = {
    id: 7, organizerId: 1, title: 'Saved title', description: null, location: 'Boston', venueName: null, category: 'Music', maxAttendees: 50,
    startDate: '2030-06-01T18:00:00', endDate: '2030-06-01T20:00:00', timeZone: 'America/New_York', status: 'PUBLISHED', ticketTypes: [type],
  }
  answer(200, event)
  answer(200, event)
  expect(goesTo(await saveEventAction(call('/my-events/7', { intent: 'cancel', title: 'Not saved' })))).toBe('/my-events')
  expect(await server.mock.calls[1]![0].json()).toEqual({
    title: 'Saved title', location: 'Boston', category: 'Music', maxAttendees: 50, startDate: '2030-06-01T18:00:00',
    endDate: '2030-06-01T20:00:00', timeZone: 'America/New_York', status: 'CANCELLED',
    ticketTypes: [{ id: 3, name: 'General', price: 25, quantity: 10 }],
  })
})

test('an event with orders is not deleted, and the reason is shown', async () => {
  saveSession({ ...session, role: 'ORGANIZER' })
  answer(409, { message: 'Event has orders' })
  expect(await saveEventAction(call('/my-events/7', { intent: 'delete' }))).toEqual({ intent: 'delete', text: 'This event has orders, so it cannot be deleted.' })
  expect(server.mock.calls[0]![0].method).toBe('DELETE')
})

test('attendees cannot open the event form', async () => {
  saveSession(session)
  await expect(myEventLoader(call('/my-events/new'))).rejects.toMatchObject({ status: 403 })
})

test('admins start at the sales report', () => {
  saveSession({ ...session, role: 'ADMIN' })
  expect(nextPath(new Request('http://site.test/login'))).toBe('/admin/sales')
})

test('the user list sends the role filter and ignores a role that does not exist', async () => {
  saveSession({ ...session, role: 'ADMIN' })
  answer(200, { items: [] })
  answer(200, { items: [] })
  await usersLoader(call('/admin/users?role=ORGANIZER&page=2'))
  await usersLoader(call('/admin/users?role=toString'))
  expect(server.mock.calls.map(([request]) => new URL(request.url).search)).toEqual(['?role=ORGANIZER&page=1&size=20', '?page=0&size=20'])
})

test('the sales report is refused when the API says so', async () => {
  saveSession(session)
  answer(403, { message: 'Access denied' })
  await expect(salesLoader(call('/admin/sales'))).rejects.toMatchObject({ status: 403 })
})
