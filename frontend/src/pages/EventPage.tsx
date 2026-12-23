import { Link, redirect, useActionData, useLoaderData, useRouteLoaderData, type ActionFunctionArgs, type LoaderFunctionArgs } from 'react-router'
import { api } from '../api/client'
import { BuyTickets } from '../components/BuyTickets'
import { link } from '../components/Form'
import { Ticket } from '../components/Ticket'
import { formatWhen } from '../format'
import { toId } from '../search'
import { getSession, toLogin, type Session } from '../session'

export async function eventLoader({ params, request }: LoaderFunctionArgs) {
  const { data, response } = await api.GET('/api/events/{id}', { params: { path: { id: toId(params.id) } }, signal: request.signal })
  if (!data) throw new Response(null, { status: response.status })
  return data
}

/** Returns a message when buying failed. The router then loads the event again, so the stock on screen is up to date. */
export async function buyAction({ request }: ActionFunctionArgs) {
  if (!getSession()) return toLogin(request)
  const form = await request.formData()
  const { data, error, response } = await api.POST('/api/orders/purchase', {
    body: { ticketTypeId: Number(form.get('ticketTypeId')), quantity: Number(form.get('quantity')) },
  })
  if (data) return redirect(`/orders/${data.orderId}?new`)
  if (response.status === 401) return toLogin(request)
  // Without a clear answer the order may still exist, so "try again" could make people buy twice.
  if (response.status >= 500) return 'We do not know if your order went through. Check My orders before you try again.'
  return `${error?.message ?? 'These tickets could not be bought'}.`
}

export function EventPage() {
  const event = useLoaderData<typeof eventLoader>()
  const session = useRouteLoaderData<Session | null>('session') ?? null
  const problem = useActionData<string>()
  return (
    <article>
      <title>{`${event.title} | Box Office`}</title>
      <Link to="/" className={link}>All events</Link>
      <div className="mt-4">
        <Ticket category={event.category} startDate={event.startDate}>
          <h1 className="type-wide text-2xl text-balance break-words sm:text-5xl">{event.title}</h1>
          <p className="mt-3 break-words sm:text-lg">{event.venueName ? `${event.venueName}, ${event.location}` : event.location}</p>
          <p className="sm:text-lg">{formatWhen(event)}</p>
        </Ticket>
      </div>
      <div className="mt-10 grid gap-10 sm:grid-cols-[3fr_2fr]">
        <section>
          <h2 className="type-wide text-xl">About this event</h2>
          <p className="mt-3 max-w-prose leading-relaxed whitespace-pre-line">{event.description || 'The organizer has not added a description yet.'}</p>
        </section>
        <section>
          <h2 className="type-wide text-xl">Tickets</h2>
          <BuyTickets key={event.id} ticketTypes={event.ticketTypes} session={session} problem={problem} />
        </section>
      </div>
    </article>
  )
}
