import type { EventInfo, Order, TicketType } from './api/client'

const money = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', trailingZeroDisplay: 'stripIfInteger' })
const longDate = new Intl.DateTimeFormat('en-US', { weekday: 'long', month: 'long', day: 'numeric', year: 'numeric' })
const time = new Intl.DateTimeFormat('en-US', { hour: 'numeric', minute: '2-digit' })

const shortDate = new Intl.DateTimeFormat('en-US', { month: 'short', day: 'numeric', year: 'numeric' })

export const formatPrice = (price: number) => money.format(price)

/** The API sends local event time without a time zone, which JavaScript reads as local time too. */
export function dateParts(value: string) {
  const date = new Date(value)
  return {
    day: String(date.getDate()),
    month: date.toLocaleString('en-US', { month: 'short' }),
    weekday: date.toLocaleString('en-US', { weekday: 'short' }),
    year: String(date.getFullYear()),
  }
}

/** Short name such as "ET". Without it, people in another time zone would read the times as their own. */
function zoneLabel(start: string, timeZone: string) {
  if (timeZone === 'UTC') return 'UTC'
  const parts = new Intl.DateTimeFormat('en-US', { timeZone, timeZoneName: 'shortGeneric' }).formatToParts(new Date(`${start}Z`))
  return parts.find((part) => part.type === 'timeZoneName')?.value ?? timeZone
}

export function formatWhen({ startDate: start, endDate: end, timeZone }: Pick<EventInfo, 'startDate' | 'endDate' | 'timeZone'>) {
  const from = new Date(start)
  const to = new Date(end)
  const first = `${longDate.format(from)}, ${time.format(from)}`
  const last = from.toDateString() === to.toDateString() ? time.format(to) : `${longDate.format(to)}, ${time.format(to)}`
  return `${first} to ${last} ${zoneLabel(start, timeZone)}`
}

export function priceLabel(ticketTypes: TicketType[]) {
  if (ticketTypes.length === 0) return 'No tickets yet'
  const prices = ticketTypes.map((type) => type.price)
  const lowest = Math.min(...prices)
  return lowest === Math.max(...prices) ? formatPrice(lowest) : `From ${formatPrice(lowest)}`
}

export function stockLabel(available: number) {
  if (available === 0) return 'Sold out'
  return available <= 10 ? `Only ${available} left` : `${available.toLocaleString('en-US')} left`
}

export const totalAvailable = (ticketTypes: TicketType[]) => ticketTypes.reduce((sum, type) => sum + type.available, 0)

export const isCancelled = (order: Order) => order.status === 'CANCELLED'

/** One order always has one ticket type. */
export function orderSummary({ tickets }: Order) {
  return `${tickets.length} ${tickets.length === 1 ? 'ticket' : 'tickets'}, ${tickets[0]?.ticketTypeName ?? ''}`
}

export const STATUS_LABELS = { DRAFT: 'Draft', PUBLISHED: 'On sale', CANCELLED: 'Cancelled', COMPLETED: 'Finished' }

export function soldLabel(ticketTypes: TicketType[]) {
  const total = ticketTypes.reduce((sum, type) => sum + type.quantity, 0)
  return `${(total - totalAvailable(ticketTypes)).toLocaleString('en-US')} of ${total.toLocaleString('en-US')} sold`
}

export const formatDay = (value: string) => shortDate.format(new Date(value))

export const formatCount = (count: number) => count.toLocaleString('en-US')
