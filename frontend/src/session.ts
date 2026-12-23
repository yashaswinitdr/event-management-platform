import { redirect } from 'react-router'
import type { components } from './api/schema'

export type Session = components['schemas']['AuthResponse']

const KEY = 'session'

/**
 * sessionStorage survives a page reload and is cleared when the tab closes. JavaScript can read it, so a script
 * injected into the page could steal the token. An HttpOnly cookie would prevent that, but needs CSRF protection.
 */
export function getSession(): Session | null {
  const saved = sessionStorage.getItem(KEY)
  return saved ? JSON.parse(saved) : null
}
export const saveSession = (session: Session) => sessionStorage.setItem(KEY, JSON.stringify(session))
export const clearSession = () => sessionStorage.removeItem(KEY)

/** Sends people to the login page, and back to where they were afterwards. */
export function toLogin(request: Request) {
  clearSession()
  const { pathname, search } = new URL(request.url)
  return redirect(`/login?${new URLSearchParams({ next: pathname + search })}`)
}

/** What a loader does with a failed answer: an expired login leads to the login page, the rest to the error page. */
export function loadError(response: Response, request: Request) {
  if (response.status === 401) return toLogin(request)
  throw new Response(null, { status: response.status })
}

const START_PAGES: Record<string, string> = { ORGANIZER: '/my-events', ADMIN: '/admin/sales' }

/**
 * Where to go after login: back to the page people came from, or the start page of their role.
 * Only follows paths on this website, so nobody can build a login link that ends on a fake site.
 */
export function nextPath(request: Request) {
  const { origin, searchParams } = new URL(request.url)
  const next = searchParams.get('next') ?? START_PAGES[getSession()?.role ?? ''] ?? '/'
  if (!next.startsWith('/') || !URL.canParse(next, origin)) return '/'
  const target = new URL(next, origin)
  return target.origin === origin ? target.pathname + target.search : '/'
}
