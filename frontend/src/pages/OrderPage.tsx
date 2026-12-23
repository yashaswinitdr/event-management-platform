import { Link, useActionData, useLoaderData, useSearchParams, type ActionFunctionArgs, type LoaderFunctionArgs } from 'react-router'
import { api } from '../api/client'
import { Confirm } from '../components/Confirm'
import { link, Problem } from '../components/Form'
import { Ticket } from '../components/Ticket'
import { formatPrice, formatWhen, isCancelled, orderSummary } from '../format'
import { toId } from '../search'
import { getSession, toLogin } from '../session'

export async function orderLoader({ params, request }: LoaderFunctionArgs) {
  const id = toId(params.id)
  if (!getSession()) return toLogin(request)
  const { data: order, response } = await api.GET('/api/orders/{id}', { params: { path: { id } }, signal: request.signal })
  if (response.status === 401) return toLogin(request)
  if (!order) throw new Response(null, { status: response.status })
  // The order must stay readable when its event is no longer public, so a failure here is not an error.
  const { data: event } = await api.GET('/api/events/{id}', { params: { path: { id: order.eventId } }, signal: request.signal })
  return { order, event }
}

export async function cancelAction({ params, request }: ActionFunctionArgs) {
  if (!getSession()) return toLogin(request)
  const { data, error, response } = await api.POST('/api/orders/{id}/cancel', { params: { path: { id: toId(params.id) } } })
  if (data) return null
  if (response.status === 401) return toLogin(request)
  if (response.status >= 500) return 'We do not know if your order was cancelled. Reload this page to check.'
  return `${error?.message ?? 'This order could not be cancelled'}.`
}

export function OrderPage() {
  const { order, event } = useLoaderData<typeof orderLoader>()
  const problem = useActionData<string | null>()
  const [params] = useSearchParams()
  const cancelled = isCancelled(order)
  return (
    <article>
      <title>{`Order ${order.orderId} | Box Office`}</title>
      <Link to="/orders" className={link}>My orders</Link>
      <h1 className="type-wide mt-4 text-3xl text-balance sm:text-4xl">
        {cancelled ? 'This order is cancelled' : params.has('new') ? 'You have your tickets' : `Order ${order.orderId}`}
      </h1>
      <div className="mt-6">
        {event ? (
          <Ticket category={cancelled ? null : event.category} startDate={event.startDate}>
            <h2 className="type-wide text-xl break-words sm:text-3xl"><Link to={`/events/${event.id}`} className="hover:underline">{event.title}</Link></h2>
            <p className="mt-2 break-words">{event.venueName ? `${event.venueName}, ${event.location}` : event.location}</p>
            <p>{formatWhen(event)}</p>
          </Ticket>
        ) : (
          <div className="rounded-lg bg-plain p-5">
            <h2 className="type-wide text-xl break-words">{order.eventTitle}</h2>
            <p className="mt-2">{order.eventStatus === 'CANCELLED' ? 'The organizer cancelled this event.' : 'The details of this event are not available right now.'}</p>
          </div>
        )}
      </div>
      <section className="mt-10 max-w-2xl">
        <div className="flex justify-between gap-4">
          <h2 className="type-wide text-xl break-words">{orderSummary(order)}</h2>
          <strong className={cancelled ? 'text-ink-soft line-through' : ''}>{formatPrice(order.totalAmount)}</strong>
        </div>
        <p className="mt-1">{cancelled || order.eventStatus === 'CANCELLED' ? 'These ticket codes no longer work.' : 'Show one code per person at the entrance.'}</p>
        <ul className="mt-4 divide-y divide-line border-y border-line">
          {order.tickets.toSorted((a, b) => a.id - b.id).map((ticket) => (
            <li key={ticket.id} className={`py-3 break-all tabular-nums ${cancelled ? 'text-ink-soft line-through' : ''}`}>{ticket.ticketCode}</li>
          ))}
        </ul>
        <div className="mt-6"><Problem text={problem ?? undefined} /></div>
        {!cancelled && (
          <div className="mt-4">
            <Confirm action="Cancel order" question="Cancel this order?" confirm="Yes, cancel order" keep="Keep order" intent="cancel">
              {order.tickets.length === 1 ? 'Your ticket stops' : `All ${order.tickets.length} tickets stop`} working. You cannot undo this.
            </Confirm>
          </div>
        )}
      </section>
    </article>
  )
}
