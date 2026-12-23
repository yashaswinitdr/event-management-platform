import createClient from 'openapi-fetch'
import { getSession } from '../session'
import type { components, paths } from './schema'

export type EventInfo = components['schemas']['EventResponse']
export type TicketType = components['schemas']['TicketTypeResponse']
export type Order = components['schemas']['OrderResponse']

/** Paths, parameters and answers are typed from docs/openapi.json. If the API changes, this code stops compiling. */
export const api = createClient<paths>({ baseUrl: window.location.origin })

api.use({
  onRequest({ request }) {
    const session = getSession()
    if (session) request.headers.set('Authorization', `Bearer ${session.token}`)
  },
  /** No connection is handled like any other failed answer. Requests cancelled by the router stay cancelled. */
  onError({ request }) {
    if (!request.signal.aborted) return new Response(null, { status: 503 })
  },
})
