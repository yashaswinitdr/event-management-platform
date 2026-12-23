import { Form, Link, NavLink, Outlet, redirect, ScrollRestoration, useLoaderData, useNavigation } from 'react-router'
import { clearSession, getSession } from '../session'

export const sessionLoader = () => getSession()

export function logoutAction() {
  clearSession()
  return redirect('/')
}

export function Layout() {
  const session = useLoaderData<typeof sessionLoader>()
  const loading = useNavigation().state !== 'idle'
  const item = 'cursor-pointer py-2 font-semibold underline-offset-4 hover:underline aria-[current=page]:underline'
  return (
    <div className="mx-auto flex min-h-dvh max-w-5xl flex-col px-4 sm:px-8">
      <header className="flex flex-wrap items-center justify-between gap-x-6 gap-y-1 py-4">
        <Link to="/" className="type-wide py-2 text-xl">Box Office</Link>
        <nav aria-label="Account" className="flex items-center gap-5">
          {session?.role === 'ATTENDEE' && <NavLink to="/orders" className={item}>My orders</NavLink>}
          {session?.role === 'ORGANIZER' && <NavLink to="/my-events" className={item}>My events</NavLink>}
          {session?.role === 'ADMIN' && <NavLink to="/admin/sales" className={item}>Sales</NavLink>}
          {session?.role === 'ADMIN' && <NavLink to="/admin/users" className={item}>Users</NavLink>}
          {session && (
            <Form method="post" action="/logout">
              <button type="submit" title={`Logged in as ${session.email}`} className={item}>Log out</button>
            </Form>
          )}
          {!session && <NavLink to="/login" className={item}>Log in</NavLink>}
          {!session && <NavLink to="/register" className={item}>Create account</NavLink>}
        </nav>
      </header>
      <main aria-busy={loading} className={`grow transition-opacity ${loading ? 'opacity-60' : ''}`}>
        <Outlet />
      </main>
      <footer className="mt-20 border-t border-line py-6 text-sm text-ink-soft">
        This is a demo project. The events are not real and no money is charged.
      </footer>
      <ScrollRestoration />
    </div>
  )
}
