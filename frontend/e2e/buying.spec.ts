import { expect, fillLogin, logIn, test } from './fixtures'

test('a visitor finds an event, creates an account, buys tickets and cancels them', { tag: '@phone' }, async ({ page, data }) => {
  const organizer = await data.user('organizer', 'ORGANIZER')
  const event = await data.event(organizer, 'Jazz night', [{ name: 'Standing', price: 25, quantity: 50 }, { name: 'Table', price: 48.5, quantity: 8 }])

  await page.goto('/')
  await page.getByLabel('Event name').fill(event.title)
  await page.getByRole('button', { name: 'Search' }).click()
  await expect(page.getByText('1 event', { exact: true })).toBeVisible()
  await page.getByRole('link', { name: event.title }).click()
  await expect(page.getByText('Friday, June 1, 2035, 8:00 PM to 11:00 PM ET')).toBeVisible()

  await page.getByRole('link', { name: 'Log in to buy tickets' }).click()
  await page.getByRole('link', { name: 'Create an account' }).click()
  await page.getByLabel('First name').fill('Ada')
  await page.getByLabel('Last name').fill('Buyer')
  await page.getByLabel('Email').fill(data.email('buyer'))
  await page.getByLabel('Password').fill(data.password)
  await page.getByRole('main').getByRole('button', { name: 'Create account' }).click()

  await page.getByRole('radio', { name: 'Table' }).check()
  await page.getByLabel('How many?').fill('2')
  await page.getByRole('button', { name: 'Buy for $97' }).click()

  await expect(page.getByRole('heading', { name: 'You have your tickets' })).toBeVisible()
  await expect(page.getByRole('main').getByRole('listitem')).toHaveCount(2)
  await page.getByRole('link', { name: event.title }).click()
  await expect(page.getByText('Only 6 left')).toBeVisible()

  await page.getByRole('link', { name: 'My orders' }).click()
  await page.getByRole('link', { name: event.title }).click()
  await page.getByRole('button', { name: 'Cancel order' }).click()
  await page.getByRole('button', { name: 'Yes, cancel order' }).click()
  await expect(page.getByRole('heading', { name: 'This order is cancelled' })).toBeVisible()
  await page.getByRole('link', { name: event.title }).click()
  await expect(page.getByText('Only 8 left')).toBeVisible()
})

test('when someone else is faster, the buyer sees the reason and the new stock', async ({ page, data }) => {
  const organizer = await data.user('organizer', 'ORGANIZER')
  const event = await data.event(organizer, 'Small room', [{ name: 'Chair', price: 10, quantity: 5 }])
  await logIn(page, await data.user('slow', 'ATTENDEE'))
  await page.goto(`/events/${event.id}`)
  await page.getByLabel('How many?').fill('3')

  await data.buy(await data.user('fast', 'ATTENDEE'), event.ticketTypes[0].id, 4)
  await page.getByRole('button', { name: 'Buy for $30' }).click()

  await expect(page.getByRole('alert')).toHaveText('Not enough tickets available.')
  await expect(page.getByText('Only 1 left')).toBeVisible()
})

test('a wrong password is refused, and login returns to the page people wanted', async ({ page, data }) => {
  const buyer = await data.user('buyer', 'ATTENDEE')
  await page.goto('/orders')

  await fillLogin(page, { ...buyer, password: 'wrong' })
  await expect(page.getByRole('alert')).toHaveText('The email or password is wrong.')

  await fillLogin(page, buyer)
  await expect(page.getByRole('heading', { name: 'My orders' })).toBeVisible()
})
