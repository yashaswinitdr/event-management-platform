import { expect, test } from 'vitest'
import type { TicketType } from './api/client'
import { dateParts, formatWhen, priceLabel, soldLabel, stockLabel, totalAvailable } from './format'

const ticket = (price: number, available = 5): TicketType => ({ id: 1, name: 'General', description: null, price, quantity: 10, available })

test('price shows the lowest one when ticket types differ', () => {
  expect(priceLabel([ticket(80), ticket(25.5)])).toBe('From $25.50')
  expect(priceLabel([ticket(25), ticket(25)])).toBe('$25')
  expect(priceLabel([])).toBe('No tickets yet')
})

test('stock warns when few tickets are left', () => {
  expect([0, 1, 10, 11, 1300].map(stockLabel)).toEqual(['Sold out', 'Only 1 left', 'Only 10 left', '11 left', '1,300 left'])
  expect(totalAvailable([ticket(1, 2), ticket(1, 3)])).toBe(5)
  expect(soldLabel([ticket(1, 2), ticket(1, 3)])).toBe('15 of 20 sold')
})

test('dates keep the local time the API sent', () => {
  expect(dateParts('2027-06-01T00:30:00')).toEqual({ day: '1', month: 'Jun', weekday: 'Tue', year: '2027' })
  const event = { startDate: '2027-06-01T18:00:00', endDate: '2027-06-01T23:00:00', timeZone: 'America/New_York' }
  expect(formatWhen(event)).toBe('Tuesday, June 1, 2027, 6:00 PM to 11:00 PM ET')
  expect(formatWhen({ ...event, endDate: '2027-06-02T02:00:00', timeZone: 'UTC' })).toContain('to Wednesday, June 2, 2027, 2:00 AM UTC')
})
