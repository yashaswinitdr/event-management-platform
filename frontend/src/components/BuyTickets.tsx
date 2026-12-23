import { useState } from 'react'
import { Form, Link, useLocation, useNavigation } from 'react-router'
import type { TicketType } from '../api/client'
import { formatPrice, stockLabel } from '../format'
import type { Session } from '../session'
import { button, Problem } from './Form'

type Props = { ticketTypes: TicketType[]; session: Session | null; problem?: string }

export function BuyTickets({ ticketTypes, session, problem }: Props) {
  const [chosenId, setChosenId] = useState<number>()
  const [quantity, setQuantity] = useState('1')
  const busy = useNavigation().formMethod === 'POST'
  const { pathname } = useLocation()

  const onSale = ticketTypes.filter((type) => type.available > 0)
  const chosen = onSale.find((type) => type.id === chosenId) ?? onSale[0]
  const canBuy = session?.role === 'ATTENDEE'
  const count = Number(quantity)

  if (ticketTypes.length === 0) return <p className="mt-3">Tickets are not on sale yet.</p>
  return (
    <Form method="post" className="mt-3">
      <fieldset disabled={busy} className="divide-y divide-line border-y border-line">
        <legend className="sr-only">Ticket type</legend>
        {ticketTypes.map((type) => (
          <label key={type.id} className={`flex gap-3 py-4 ${type.available === 0 ? 'text-ink-soft' : canBuy ? 'cursor-pointer' : ''}`}>
            {canBuy && (
              <input
                type="radio" name="ticketTypeId" value={type.id} disabled={type.available === 0}
                checked={type.id === chosen?.id} onChange={() => setChosenId(type.id)}
                className="mt-0.5 size-5 shrink-0 accent-ink"
              />
            )}
            <span className="min-w-0 grow">
              <span className="block font-semibold break-words">{type.name}</span>
              {type.description && <span className="block text-ink-soft">{type.description}</span>}
            </span>
            <span className="shrink-0 text-right"><strong>{formatPrice(type.price)}</strong><span className="block text-ink-soft">{stockLabel(type.available)}</span></span>
          </label>
        ))}
      </fieldset>
      <div className="mt-5 grid gap-4">
        <Problem text={problem} />
        {!chosen && <p className="font-semibold">This event is sold out.</p>}
        {chosen && !session && <Link to={`/login?${new URLSearchParams({ next: pathname })}`} className={`${button} text-center`}>Log in to buy tickets</Link>}
        {session && !canBuy && <p>Only attendee accounts can buy tickets.</p>}
        {chosen && canBuy && (
          <>
            <label className="flex items-center justify-between gap-4">
              How many?
              <input
                name="quantity" type="number" inputMode="numeric" required min={1} max={chosen.available} disabled={busy}
                value={quantity} onChange={(change) => setQuantity(change.target.value)}
                className="h-12 w-24 rounded-lg border border-ink-soft bg-white px-3"
              />
            </label>
            <button type="submit" disabled={busy} className={button}>
              {busy ? 'Buying…' : count > 0 ? `Buy for ${formatPrice(chosen.price * count)}` : 'Buy'}
            </button>
          </>
        )}
      </div>
    </Form>
  )
}
