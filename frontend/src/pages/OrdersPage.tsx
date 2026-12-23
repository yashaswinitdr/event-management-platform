import { Link, useLoaderData, useSearchParams, type LoaderFunctionArgs } from 'react-router'
import { api } from '../api/client'
import { link } from '../components/Form'
import { Pages } from '../components/Pages'
import { formatPrice, isCancelled, orderSummary } from '../format'
import { pageNumber } from '../search'
import { getSession, loadError, toLogin } from '../session'

export async function ordersLoader({ request }: LoaderFunctionArgs) {
  if (!getSession()) return toLogin(request)
  const page = pageNumber(new URL(request.url).searchParams) - 1
  const { data, response } = await api.GET('/api/orders', { params: { query: { page, size: 10 } }, signal: request.signal })
  if (data) return data
  return loadError(response, request)
}

export function OrdersPage() {
  const orders = useLoaderData<typeof ordersLoader>()
  const [params] = useSearchParams()
  return (
    <>
      <title>My orders | Box Office</title>
      <h1 className="type-wide mt-4 text-4xl">My orders</h1>
      {orders.totalItems === 0 && <p className="mt-4">You have not bought any tickets yet. <Link to="/" className={link}>Find an event</Link></p>}
      <ul className="mt-6 divide-y divide-line border-y border-line empty:hidden">
        {orders.items.map((order) => (
          <li key={order.orderId}>
            <Link to={`/orders/${order.orderId}`} className="group flex justify-between gap-4 py-5">
              <span className="min-w-0">
                <span className={`type-wide block text-xl break-words group-hover:underline ${isCancelled(order) ? 'text-ink-soft' : ''}`}>{order.eventTitle}</span>
                <span className="mt-1 block break-words text-ink-soft">{orderSummary(order)}</span>
              </span>
              <span className="shrink-0 text-right">
                <strong className={isCancelled(order) ? 'text-ink-soft line-through' : ''}>{formatPrice(order.totalAmount)}</strong>
                {isCancelled(order) && <span className="block">Cancelled</span>}
                {!isCancelled(order) && order.eventStatus === 'CANCELLED' && <span className="block text-danger">Event cancelled</span>}
              </span>
            </Link>
          </li>
        ))}
      </ul>
      <Pages params={params} last={orders.totalPages} />
    </>
  )
}
