import type { components } from './api/schema'

type EventRequest = components['schemas']['EventRequest']
type ApiError = components['schemas']['ErrorResponse']

/** Builds the API request from the event form. Every ticket type is one row, so the first name belongs to the first price. */
export function toEventRequest(form: FormData): EventRequest {
  const text = (name: string) => String(form.get(name) ?? '').trim()
  const column = (name: string) => form.getAll(name).map((value) => String(value).trim())
  const [ids, prices, quantities, descriptions] = ['ticketId', 'ticketPrice', 'ticketQuantity', 'ticketDescription'].map(column) as [string[], string[], string[], string[]]
  return {
    title: text('title'),
    description: text('description') || undefined,
    category: text('category') || undefined,
    venueName: text('venueName') || undefined,
    location: text('location'),
    startDate: text('startDate'),
    endDate: text('endDate'),
    timeZone: text('timeZone'),
    // Not on the form. An update replaces the whole event, so without this line saving would delete the value.
    maxAttendees: Number(text('maxAttendees')) || undefined,
    status: text('intent') === 'publish' ? 'PUBLISHED' : text('intent') === 'cancel' ? 'CANCELLED' : undefined,
    ticketTypes: column('ticketName').map((name, row) => ({
      id: Number(ids[row]) || undefined,
      name,
      price: Number(prices[row]),
      quantity: Number(quantities[row]),
      description: descriptions[row] || undefined,
    })),
  }
}

const FIELD_NAMES: Record<string, string> = {
  title: 'Event name', category: 'Category', venueName: 'Venue', location: 'City', startDate: 'Start', endDate: 'End',
  name: 'Ticket name', price: 'Price', quantity: 'Number of tickets',
}

/** Turns an API error into one sentence with the field names people see. Ticket fields arrive as "ticketTypes[0].price". */
export function eventProblem(status: number, error?: ApiError) {
  if (status >= 500) return 'We do not know if your changes were saved. Check My events before you try again.'
  const [field, message] = Object.entries(error?.fieldErrors ?? {})[0] ?? []
  const name = field && FIELD_NAMES[field.replace(/^.*\./, '')]
  return name ? `${name} ${message}.` : `${error?.message ?? 'The event could not be saved'}.`
}

/** Every time zone the browser knows. The event's own zone and UTC are added, because browsers leave some names out. */
export function timeZones(current: string) {
  return [...new Set(['UTC', current, ...Intl.supportedValuesOf('timeZone')])].sort()
}
