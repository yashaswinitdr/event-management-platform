import type { ReactNode } from 'react'
import { Link, useLoaderData, useSearchParams, type LoaderFunctionArgs } from 'react-router'
import { api } from '../api/client'
import { Pages } from '../components/Pages'
import { formatCount, formatDay, formatPrice, STATUS_LABELS } from '../format'
import { pageNumber } from '../search'
import { getSession, loadError, toLogin } from '../session'

export const ROLES = { ATTENDEE: 'Attendees', ORGANIZER: 'Organizers', ADMIN: 'Admins' }
type Role = keyof typeof ROLES

/** Anything else in the address is ignored, so a mistyped link shows everyone instead of an error. */
export const toRole = (value: string | null) => (value && Object.hasOwn(ROLES, value) ? (value as Role) : undefined)

export async function salesLoader({ request }: LoaderFunctionArgs) {
  if (!getSession()) return toLogin(request)
  const page = pageNumber(new URL(request.url).searchParams) - 1
  const { data, response } = await api.GET('/api/admin/reports/events', { params: { query: { page, size: 20 } }, signal: request.signal })
  return data ?? loadError(response, request)
}

export async function usersLoader({ request }: LoaderFunctionArgs) {
  if (!getSession()) return toLogin(request)
  const params = new URL(request.url).searchParams
  const query = { role: toRole(params.get('role')), page: pageNumber(params) - 1, size: 20 }
  const { data, response } = await api.GET('/api/admin/users', { params: { query }, signal: request.signal })
  return data ?? loadError(response, request)
}

export function SalesPage() {
  const sales = useLoaderData<typeof salesLoader>()
  const [params] = useSearchParams()
  return (
    <>
      <title>Sales | Box Office</title>
      <h1 className="type-wide mt-4 text-4xl">Sales</h1>
      <p className="mt-3">Cancelled orders are not counted.</p>
      {sales.totalItems === 0 && <p className="mt-6">There are no events yet.</p>}
      {sales.items.length > 0 && (
        <Table label="Sales per event" columns={['Event', 'Starts', 'Status']} numbers={['Sold', 'Orders', 'Revenue']}>
          {sales.items.map((event) => (
            <tr key={event.eventId}>
              <th scope="row" className="min-w-48 py-3 pr-6 text-left font-semibold break-words">{event.title}</th>
              <td className="py-3 pr-6 whitespace-nowrap">{formatDay(event.startDate)}</td>
              <td className="py-3 pr-6 whitespace-nowrap">{STATUS_LABELS[event.status]}</td>
              <td className="py-3 pr-6 text-right whitespace-nowrap">{formatCount(event.ticketsSold)} of {formatCount(event.capacity)}</td>
              <td className="py-3 pr-6 text-right">{formatCount(event.orders)}</td>
              <td className="py-3 text-right font-semibold">{formatPrice(event.revenue)}</td>
            </tr>
          ))}
        </Table>
      )}
      <Pages params={params} last={sales.totalPages} />
    </>
  )
}

export function UsersPage() {
  const users = useLoaderData<typeof usersLoader>()
  const [params] = useSearchParams()
  const chosen = toRole(params.get('role'))
  return (
    <>
      <title>Users | Box Office</title>
      <h1 className="type-wide mt-4 text-4xl">Users</h1>
      <nav aria-label="Filter by role" className="mt-6 flex flex-wrap gap-2">
        {[undefined, ...(Object.keys(ROLES) as Role[])].map((role) => (
          <Link
            key={role ?? 'all'} to={role ? `?role=${role}` : '?'} aria-current={role === chosen ? 'true' : undefined}
            className="rounded-full border-2 border-transparent bg-plain px-4 py-2 aria-[current]:border-ink aria-[current]:font-semibold"
          >
            {role ? ROLES[role] : 'All'}
          </Link>
        ))}
      </nav>
      <p role="status" className="mt-6">{users.totalItems === 1 ? '1 user' : `${formatCount(users.totalItems)} users, newest first`}</p>
      {users.items.length > 0 && (
        <Table label="Users" columns={['Name', 'Email', 'Role', 'Joined']}>
          {users.items.map((user) => (
            <tr key={user.id}>
              <th scope="row" className="min-w-32 py-3 pr-6 text-left font-semibold break-words">{user.firstName} {user.lastName}</th>
              <td className="py-3 pr-6">{user.email}</td>
              <td className="py-3 pr-6">{ROLES[user.role].slice(0, -1)}</td>
              {/* The server saves this time in UTC. The Z turns it into the day where the reader is. */}
              <td className="py-3 whitespace-nowrap">{user.createdAt && formatDay(`${user.createdAt}Z`)}</td>
            </tr>
          ))}
        </Table>
      )}
      <Pages params={params} last={users.totalPages} />
    </>
  )
}

type TableProps = { label: string; columns: string[]; numbers?: string[]; children: ReactNode }

/** On a narrow screen the table scrolls sideways by itself. It can get the focus, so that also works with a keyboard. */
function Table({ label, columns, numbers = [], children }: TableProps) {
  return (
    <div role="region" aria-label={label} tabIndex={0} className="mt-6 overflow-x-auto">
      <table className="w-full tabular-nums">
        <thead>
          <tr className="border-b-2 border-ink">
            {columns.map((name) => <th key={name} scope="col" className="py-2 pr-6 text-left font-normal">{name}</th>)}
            {numbers.map((name) => <th key={name} scope="col" className="py-2 pr-6 text-right font-normal last:pr-0">{name}</th>)}
          </tr>
        </thead>
        <tbody className="divide-y divide-line border-b border-line">{children}</tbody>
      </table>
    </div>
  )
}
