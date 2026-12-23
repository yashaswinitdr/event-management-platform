import { Form, Link, useLoaderData, useSearchParams, useSubmit, type LoaderFunctionArgs } from 'react-router'
import { api, type EventInfo } from '../api/client'
import { CATEGORIES, paperFor } from '../categories'
import { Pages } from '../components/Pages'
import { Ticket } from '../components/Ticket'
import { priceLabel, stockLabel, totalAvailable } from '../format'
import { hasFilters, searchProblem, toQuery } from '../search'

export async function eventsLoader({ request }: LoaderFunctionArgs) {
  const query = toQuery(new URL(request.url).searchParams)
  const { data, error, response } = await api.GET('/api/events', { params: { query }, signal: request.signal })
  if (data) return { events: data, problem: null }
  if (response.status === 400) return { events: null, problem: searchProblem(error?.fieldErrors) }
  throw new Response(null, { status: response.status })
}

export function EventsPage() {
  const { events, problem } = useLoaderData<typeof eventsLoader>()
  const [params] = useSearchParams()
  return (
    <>
      <title>Events | Box Office</title>
      <h1 className="type-wide mt-4 text-4xl text-balance sm:text-6xl">What do you want to see?</h1>
      <SearchForm key={params.toString()} params={params} />
      {events === null && <p role="alert" className="mt-10 font-semibold">{problem}</p>}
      {events && (
        <section aria-label="Events" className="mt-10">
          <p role="status">{countLabel(events.totalItems)}</p>
          {events.totalItems === 0 && <NoEvents filtered={hasFilters(params)} />}
          <ul className="mt-4 grid gap-4">
            {events.items.map((event) => <li key={event.id}><EventTicket event={event} /></li>)}
          </ul>
          <Pages params={params} last={events.totalPages} />
        </section>
      )}
    </>
  )
}

function countLabel(count: number) {
  if (count < 2) return count === 1 ? '1 event' : 'No events'
  return `${count.toLocaleString('en-US')} events, soonest first`
}

function SearchForm({ params }: { params: URLSearchParams }) {
  const submit = useSubmit()
  const field = 'mt-1 block h-12 w-full rounded-lg border border-ink-soft bg-white px-3'
  const chosen = params.get('category')?.toLowerCase() ?? ''
  return (
    <Form role="search" className="mt-8">
      <div className="grid grid-cols-2 items-end gap-4 sm:grid-cols-[2fr_1fr_1fr_auto]">
        <label className="col-span-2 sm:col-span-1">Event name<input name="q" type="search" maxLength={100} defaultValue={params.get('q') ?? ''} className={field} /></label>
        <label>City<input name="location" type="search" maxLength={100} defaultValue={params.get('location') ?? ''} className={field} /></label>
        <label>From date<input name="from" type="date" defaultValue={params.get('from') ?? ''} className={field} /></label>
        <button type="submit" className="col-span-2 h-12 cursor-pointer rounded-lg bg-ink px-6 font-semibold text-white sm:col-span-1">Search</button>
      </div>
      <fieldset className="mt-5 flex flex-wrap gap-2">
        <legend className="sr-only">Category</legend>
        {['', ...CATEGORIES].map((category) => (
          <label
            key={category}
            className={`${category ? paperFor(category) : 'bg-plain'} cursor-pointer rounded-full border-2 border-transparent px-4 py-2 has-checked:border-ink has-checked:font-semibold has-focus-visible:outline-3 has-focus-visible:outline-offset-2 has-focus-visible:outline-ink`}
          >
            <input
              type="radio" name="category" value={category} className="sr-only"
              defaultChecked={category.toLowerCase() === chosen}
              onChange={(change) => submit(change.currentTarget.form)}
            />
            {category || 'All'}
          </label>
        ))}
      </fieldset>
    </Form>
  )
}

function EventTicket({ event }: { event: EventInfo }) {
  const available = totalAvailable(event.ticketTypes)
  return (
    <Link to={`/events/${event.id}`} className="group block rounded-lg">
      <Ticket category={event.category} startDate={event.startDate}>
        <div className="flex h-full flex-col justify-between gap-4 sm:flex-row sm:items-center">
          <div className="min-w-0">
            <h2 className="type-wide text-xl break-words group-hover:underline sm:text-2xl">{event.title}</h2>
            <p className="mt-1 break-words">{event.venueName ? `${event.venueName}, ${event.location}` : event.location}</p>
          </div>
          <p className="shrink-0 sm:text-right">
            <strong className="text-lg">{priceLabel(event.ticketTypes)}</strong>
            {event.ticketTypes.length > 0 && <span className="ml-3 sm:ml-0 sm:block">{stockLabel(available)}</span>}
          </p>
        </div>
      </Ticket>
    </Link>
  )
}

function NoEvents({ filtered }: { filtered: boolean }) {
  return (
    <div className="mt-4 rounded-lg border-2 border-dashed border-line p-8">
      <h2 className="type-wide text-xl">{filtered ? 'No events match your search' : 'No events are on sale right now'}</h2>
      <p className="mt-2">
        {filtered ? <>Try fewer filters, or <Link to="/" className="font-semibold underline underline-offset-4">see all events</Link>.</> : 'New events appear here as soon as an organizer publishes them.'}
      </p>
    </div>
  )
}
