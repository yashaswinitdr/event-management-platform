import { Link, redirect, useActionData, useLoaderData, type ActionFunctionArgs, type LoaderFunctionArgs } from 'react-router'
import { api } from '../api/client'
import { Confirm } from '../components/Confirm'
import { EventForm } from '../components/EventForm'
import { link, Problem } from '../components/Form'
import { eventProblem, toEventRequest } from '../eventForm'
import { soldLabel, STATUS_LABELS } from '../format'
import { toId } from '../search'
import { getSession, loadError, toLogin } from '../session'

/** Used for a new event (no id in the address, so there is nothing to load) and for an existing one. */
export async function myEventLoader({ params, request }: LoaderFunctionArgs) {
  const session = getSession()
  if (!session) return toLogin(request)
  if (session.role !== 'ORGANIZER') throw new Response(null, { status: 403 })
  if (params.id === undefined) return null
  const { data, response } = await api.GET('/api/organizer/events/{id}', { params: { path: { id: toId(params.id) } }, signal: request.signal })
  if (data) return data
  return loadError(response, request)
}

export async function saveEventAction({ params, request }: ActionFunctionArgs) {
  if (!getSession()) return toLogin(request)
  const form = await request.formData()
  const { error, response } = await send(params.id, form)
  if (response.ok) return redirect('/my-events')
  if (response.status === 401) return toLogin(request)
  const intent = String(form.get('intent'))
  const hasOrders = intent === 'delete' && response.status === 409
  return { intent, text: hasOrders ? 'This event has orders, so it cannot be deleted.' : eventProblem(response.status, error) }
}

async function send(eventId: string | undefined, form: FormData) {
  if (eventId === undefined) return api.POST('/api/events', { body: toEventRequest(form) })
  const params = { path: { id: toId(eventId) } }
  if (form.get('intent') === 'delete') return api.DELETE('/api/events/{id}', { params })
  if (form.get('intent') !== 'cancel') return api.PUT('/api/events/{id}', { params, body: toEventRequest(form) })
  // An update needs the whole event. Cancelling uses the saved one, so unsaved typing in the form changes nothing.
  const saved = await api.GET('/api/organizer/events/{id}', { params })
  if (!saved.data) return saved
  const { id, organizerId, category, description, venueName, maxAttendees, ticketTypes, ...event } = saved.data
  return api.PUT('/api/events/{id}', {
    params,
    body: {
      ...event,
      category: category ?? undefined,
      description: description ?? undefined,
      venueName: venueName ?? undefined,
      maxAttendees: maxAttendees ?? undefined,
      ticketTypes: ticketTypes.map(({ available, ...type }) => ({ ...type, description: type.description ?? undefined })),
      status: 'CANCELLED',
    },
  })
}

export function MyEventPage() {
  const event = useLoaderData<typeof myEventLoader>()
  const problem = useActionData<{ intent: string; text: string }>()
  const isFormProblem = problem?.intent === 'save' || problem?.intent === 'publish'
  const heading = event ? event.title : 'Create an event'
  const isOver = event?.status === 'CANCELLED' || event?.status === 'COMPLETED'
  return (
    <article>
      <title>{`${heading} | Box Office`}</title>
      <Link to="/my-events" className={link}>My events</Link>
      <h1 className="type-wide mt-4 text-3xl text-balance break-words sm:text-4xl">{heading}</h1>
      {event && (
        <p className="mt-2">
          {STATUS_LABELS[event.status]}, {soldLabel(event.ticketTypes)}.{' '}
          {event.status === 'PUBLISHED' && <Link to={`/events/${event.id}`} className={link}>See the public page</Link>}
        </p>
      )}
      {isOver
        ? <p className="mt-6">Tickets are no longer on sale, and this event cannot be changed here.</p>
        : <EventForm key={event?.id ?? 'new'} event={event} problem={isFormProblem ? problem.text : undefined} />}
      {event && (
        <section className="mt-12 grid justify-items-start gap-5 border-t border-line pt-6">
          <Problem text={isFormProblem ? undefined : problem?.text} />
          {event.status === 'PUBLISHED' && (
            <Confirm action="Cancel event" question="Cancel this event?" confirm="Yes, cancel event" keep="Keep event" intent="cancel">
              Tickets go off sale at once, and buyers see in their orders that the event is cancelled.
            </Confirm>
          )}
          <Confirm action="Delete event" question="Delete this event?" confirm="Yes, delete event" keep="Keep event" intent="delete">
            The event is removed for good. Events that have orders cannot be deleted, only cancelled.
          </Confirm>
        </section>
      )}
    </article>
  )
}
