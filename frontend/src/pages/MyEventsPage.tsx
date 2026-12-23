import { Link, useLoaderData, useSearchParams, type LoaderFunctionArgs } from 'react-router'
import { api } from '../api/client'
import { button } from '../components/Form'
import { Pages } from '../components/Pages'
import { Ticket } from '../components/Ticket'
import { soldLabel, STATUS_LABELS } from '../format'
import { pageNumber } from '../search'
import { getSession, loadError, toLogin } from '../session'

export async function myEventsLoader({ request }: LoaderFunctionArgs) {
  if (!getSession()) return toLogin(request)
  const page = pageNumber(new URL(request.url).searchParams) - 1
  const { data, response } = await api.GET('/api/organizer/events', { params: { query: { page, size: 10 } }, signal: request.signal })
  if (data) return data
  return loadError(response, request)
}

export function MyEventsPage() {
  const events = useLoaderData<typeof myEventsLoader>()
  const [params] = useSearchParams()
  return (
    <>
      <title>My events | Box Office</title>
      <div className="mt-4 flex flex-wrap items-center justify-between gap-4">
        <h1 className="type-wide text-4xl">My events</h1>
        <Link to="/my-events/new" className={button}>Create event</Link>
      </div>
      {events.totalItems === 0 && <p className="mt-6">You have no events yet. Create one and save it as a draft, or publish it to start selling.</p>}
      <ul className="mt-6 grid gap-4">
        {events.items.map((event) => (
          <li key={event.id}>
            <Link to={`/my-events/${event.id}`} className="group block rounded-lg">
              <Ticket category={event.status === 'PUBLISHED' ? event.category : null} startDate={event.startDate}>
                <div className="flex h-full flex-col justify-between gap-4 sm:flex-row sm:items-center">
                  <div className="min-w-0">
                    <h2 className="type-wide text-xl break-words group-hover:underline sm:text-2xl">{event.title}</h2>
                    <p className="mt-1 break-words">{event.location}</p>
                  </div>
                  <p className="shrink-0 sm:text-right"><strong className="text-lg">{STATUS_LABELS[event.status]}</strong><span className="ml-3 sm:ml-0 sm:block">{soldLabel(event.ticketTypes)}</span></p>
                </div>
              </Ticket>
            </Link>
          </li>
        ))}
      </ul>
      <Pages params={params} last={events.totalPages} />
    </>
  )
}
