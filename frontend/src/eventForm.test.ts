import { expect, test } from 'vitest'
import { eventProblem, timeZones, toEventRequest } from './eventForm'

function form(intent: string) {
  const data = new FormData()
  const fields: [string, string][] = [
    ['intent', intent], ['title', ' Jazz night '], ['description', ''], ['category', ''], ['venueName', ''], ['location', 'Boston'],
    ['startDate', '2030-06-01T18:00'], ['endDate', '2030-06-01T20:00'], ['timeZone', 'America/New_York'], ['maxAttendees', '50'],
    ['ticketId', '3'], ['ticketName', 'Standing'], ['ticketPrice', '25.50'], ['ticketQuantity', '10'], ['ticketDescription', ''],
    ['ticketId', ''], ['ticketName', 'Seat'], ['ticketPrice', '40'], ['ticketQuantity', '5'], ['ticketDescription', 'Near the stage'],
  ]
  fields.forEach(([name, value]) => data.append(name, value))
  return data
}

test('the form becomes an API request, with each ticket row kept together', () => {
  expect(toEventRequest(form('publish'))).toEqual({
    title: 'Jazz night', location: 'Boston', startDate: '2030-06-01T18:00', endDate: '2030-06-01T20:00', timeZone: 'America/New_York',
    maxAttendees: 50, status: 'PUBLISHED',
    ticketTypes: [
      { id: 3, name: 'Standing', price: 25.5, quantity: 10 },
      { name: 'Seat', price: 40, quantity: 5, description: 'Near the stage' },
    ],
  })
})

test('saving does not change the status', () => {
  expect(toEventRequest(form('save')).status).toBeUndefined()
})

test('errors name the field people see', () => {
  const error = (fieldErrors?: Record<string, string>) => ({ message: 'The end must be after the start', timestamp: '', fieldErrors })
  expect(eventProblem(400, error({ 'ticketTypes[1].price': 'must be greater than 0' }))).toBe('Price must be greater than 0.')
  expect(eventProblem(400, error())).toBe('The end must be after the start.')
  expect(eventProblem(503)).toContain('Check My events')
})

test('the time zone of the event can always be chosen', () => {
  expect(timeZones('Etc/GMT+3')).toContain('Etc/GMT+3')
  expect(timeZones('UTC').filter((zone) => zone === 'UTC')).toHaveLength(1)
})
