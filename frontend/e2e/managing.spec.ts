import { expect, logIn, test } from './fixtures'

test('an organizer saves a draft, publishes it and cancels it', async ({ page, browser, data }) => {
  const title = `Harbor concert ${data.run}`
  const visitor = await (await browser.newContext()).newPage()
  const visitorSees = async (count: string) => {
    await visitor.goto(`/?q=${encodeURIComponent(title)}`)
    await expect(visitor.getByText(count, { exact: true })).toBeVisible()
  }
  await logIn(page, await data.user('organizer', 'ORGANIZER'))

  await page.getByRole('link', { name: 'Create event' }).click()
  await page.getByLabel('Event name').fill(title)
  await page.getByLabel('City', { exact: true }).fill('Seattle')
  await page.getByLabel('Start', { exact: true }).fill('2035-06-01T20:00')
  await page.getByLabel('End', { exact: true }).fill('2035-06-01T19:00')
  await page.getByLabel('Time zone of the venue').selectOption('America/Los_Angeles')
  await page.getByLabel('Ticket name').fill('Standing')
  await page.getByLabel('Price in USD').fill('19.99')
  await page.getByLabel('Number of tickets').fill('100')
  await page.getByRole('button', { name: 'Save draft' }).click()
  await expect(page.getByRole('alert')).toHaveText('The end must be after the start.')

  await page.getByLabel('End', { exact: true }).fill('2035-06-01T23:00')
  await page.getByRole('button', { name: 'Save draft' }).click()
  await expect(page.getByRole('link', { name: title })).toContainText('Draft')
  await visitorSees('No events')

  await page.getByRole('link', { name: title }).click()
  await page.getByRole('button', { name: 'Publish event' }).click()
  await expect(page.getByRole('link', { name: title })).toContainText('On sale')
  await visitorSees('1 event')

  await page.getByRole('link', { name: title }).click()
  await page.getByRole('button', { name: 'Cancel event' }).click()
  await page.getByRole('button', { name: 'Yes, cancel event' }).click()
  await expect(page.getByRole('link', { name: title })).toContainText('Cancelled')
  await visitorSees('No events')
})

test('an admin sees sales and finds users by role', async ({ page, data }) => {
  const organizer = await data.user('organizer', 'ORGANIZER')
  const event = await data.event(organizer, 'Report event', [{ name: 'Standing', price: 25, quantity: 1200 }])
  await data.buy(await data.user('buyer', 'ATTENDEE'), event.ticketTypes[0].id, 3)
  await logIn(page, await data.user('admin', 'ADMIN'))

  // Events far in the future come first, so this one is on page 1.
  const row = page.getByRole('row').filter({ hasText: event.title })
  await expect(row.getByRole('cell')).toHaveText(['Jun 1, 2035', 'On sale', '3 of 1,200', '1', '$75'])

  await page.getByRole('link', { name: 'Users' }).click()
  await expect(page.getByRole('cell', { name: data.email('buyer') })).toBeVisible()
  await page.getByRole('link', { name: 'Organizers' }).click()
  await expect(page.getByRole('cell', { name: organizer.email })).toBeVisible()
  await expect(page.getByRole('cell', { name: data.email('buyer') })).toHaveCount(0)
})

test('an attendee cannot open pages of other roles', async ({ page, data }) => {
  await logIn(page, await data.user('buyer', 'ATTENDEE'))
  for (const path of ['/admin/sales', '/admin/users', '/my-events', '/my-events/new']) {
    await page.goto(path)
    await expect(page.getByRole('heading', { name: 'Your account cannot open this page' })).toBeVisible()
  }
})
