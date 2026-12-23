import { execFileSync } from 'node:child_process'
import { randomUUID } from 'node:crypto'
import { test as base, expect, type APIRequestContext, type Page } from '@playwright/test'

export { expect }

type Role = 'ATTENDEE' | 'ORGANIZER' | 'ADMIN'
export type User = { email: string; password: string; token: string }
type TicketType = { name: string; price: number; quantity: number }

/** Talks to the database in Docker. Only for what the API does not allow: making an admin and deleting test data. */
function sql(statement: string) {
  const psql = ['psql', '-U', 'postgres', '-d', 'event_platform', '-v', 'ON_ERROR_STOP=1', '-q', '-1', '-c', statement]
  execFileSync('docker', ['compose', 'exec', '-T', 'postgres', ...psql], { cwd: '..', stdio: 'pipe' })
}

/** Creates test data through the API, which is faster than clicking and keeps each test about one thing. */
export class Data {
  readonly run = randomUUID().slice(0, 8)
  readonly password = randomUUID()
  private readonly api: APIRequestContext

  constructor(api: APIRequestContext) {
    this.api = api
  }

  email(name: string) {
    return `${name}-${this.run}@e2e.example.com`
  }

  async user(name: string, role: Role): Promise<User> {
    const account = { email: this.email(name), password: this.password }
    // Nobody can register as admin, so an admin starts as attendee.
    await this.post('/api/auth/register', { ...account, firstName: 'Test', lastName: name, role: role === 'ADMIN' ? 'ATTENDEE' : role })
    if (role === 'ADMIN') sql(`update users set role = 'ADMIN' where email = '${account.email}'`)
    const { token } = await this.post('/api/auth/login', account)
    return { ...account, token }
  }

  event(organizer: User, title: string, ticketTypes: TicketType[]) {
    const event = {
      title: `${title} ${this.run}`, location: 'Boston', category: 'Music', status: 'PUBLISHED', timeZone: 'America/New_York',
      startDate: '2035-06-01T20:00:00', endDate: '2035-06-01T23:00:00', ticketTypes,
    }
    return this.post('/api/events', event, organizer)
  }

  buy(buyer: User, ticketTypeId: number, quantity: number) {
    return this.post('/api/orders/purchase', { ticketTypeId, quantity }, buyer)
  }

  private async post(path: string, data: object, user?: User) {
    const response = await this.api.post(path, { data, headers: user && { Authorization: `Bearer ${user.token}` } })
    expect(response.ok(), `POST ${path} answered ${response.status()}`).toBe(true)
    return response.json()
  }

  deleteAll() {
    const mine = `(select id from users where email like '%-${this.run}@e2e.example.com')`
    const orders = `(select id from orders where user_id in ${mine})`
    sql(`delete from tickets where order_id in ${orders}; delete from orders where user_id in ${mine}; delete from events where organizer_id in ${mine}; delete from users where id in ${mine}`)
  }
}

export const test = base.extend<{ data: Data }>({
  data: async ({ request }, use) => {
    const data = new Data(request)
    await use(data)
    data.deleteAll()
  },
})

export async function logIn(page: Page, user: User) {
  await page.goto('/login')
  await fillLogin(page, user)
  await expect(page.getByRole('button', { name: 'Log out' })).toBeVisible()
}

export async function fillLogin(page: Page, { email, password }: Pick<User, 'email' | 'password'>) {
  await page.getByLabel('Email').fill(email)
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Log in' }).click()
}
