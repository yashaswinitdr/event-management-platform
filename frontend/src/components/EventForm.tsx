import { useState } from 'react'
import { Form, useNavigation } from 'react-router'
import type { EventInfo, TicketType } from '../api/client'
import { CATEGORIES } from '../categories'
import { timeZones } from '../eventForm'
import { button, Field, link, Problem } from './Form'

const box = 'mt-1 block w-full rounded-lg border border-ink-soft bg-white px-3'

export function EventForm({ event, problem }: { event: EventInfo | null; problem?: string }) {
  const busy = useNavigation().formMethod === 'POST'
  const zone = event?.timeZone ?? Intl.DateTimeFormat().resolvedOptions().timeZone
  const category = event?.category ?? ''
  const isDraft = !event || event.status === 'DRAFT'
  return (
    <Form method="post" className="mt-8 grid max-w-3xl gap-5">
      <input type="hidden" name="maxAttendees" value={event?.maxAttendees ?? ''} />
      <Field label="Event name" name="title" maxLength={255} defaultValue={event?.title} />
      <label>Description (optional)<textarea name="description" rows={5} defaultValue={event?.description ?? ''} className={`${box} py-2`} /></label>
      <div className="grid gap-5 sm:grid-cols-3">
        <Field label="City" name="location" maxLength={255} defaultValue={event?.location} />
        <Field label="Venue (optional)" name="venueName" required={false} maxLength={255} defaultValue={event?.venueName ?? ''} />
        <label>
          Category
          <select name="category" defaultValue={category} className={`${box} h-12`}>
            <option value="">None</option>
            {[...new Set([...CATEGORIES, category])].filter(Boolean).map((name) => <option key={name}>{name}</option>)}
          </select>
        </label>
      </div>
      <div className="grid gap-5 sm:grid-cols-3">
        <Field label="Start" name="startDate" type="datetime-local" defaultValue={event?.startDate.slice(0, 16)} />
        <Field label="End" name="endDate" type="datetime-local" defaultValue={event?.endDate.slice(0, 16)} />
        <label>
          Time zone of the venue
          <select name="timeZone" defaultValue={zone} className={`${box} h-12`}>
            {timeZones(zone).map((name) => <option key={name} value={name}>{name.replaceAll('_', ' ')}</option>)}
          </select>
        </label>
      </div>
      <TicketRows saved={event?.ticketTypes ?? []} />
      <Problem text={problem} />
      <div className="flex flex-wrap items-center gap-4">
        <button type="submit" name="intent" value="save" disabled={busy} className={isDraft ? `${button} border-2 border-ink bg-white! text-ink!` : button}>
          {isDraft ? 'Save draft' : 'Save changes'}
        </button>
        {isDraft && <button type="submit" name="intent" value="publish" disabled={busy} className={`${button} border-2 border-ink`}>Publish event</button>}
      </div>
      {isDraft && <p className="text-ink-soft">Only you can see a draft. Publishing puts the tickets on sale.</p>}
    </Form>
  )
}

type Row = { key: number; type?: TicketType }

function TicketRows({ saved }: { saved: TicketType[] }) {
  const [rows, setRows] = useState<Row[]>(saved.length > 0 ? saved.map((type) => ({ key: type.id, type })) : [{ key: 0 }])
  // New rows count down from 0, so their keys never match the id of a saved ticket type.
  const add = () => setRows([...rows, { key: Math.min(0, ...rows.map((row) => row.key)) - 1 }])
  return (
    <fieldset>
      <legend className="type-wide text-xl">Tickets</legend>
      {rows.length === 0 && <p className="mt-3">Nobody can buy tickets until you add a ticket type.</p>}
      <ul className="mt-3 divide-y divide-line border-y border-line empty:hidden">
        {rows.map(({ key, type }) => {
          const sold = type ? type.quantity - type.available : 0
          return (
            <li key={key} className="grid grid-cols-2 items-start gap-4 py-5 sm:grid-cols-[2fr_1fr_1fr]">
              <input type="hidden" name="ticketId" value={type?.id ?? ''} />
              <div className="col-span-2 sm:col-span-1"><Field label="Ticket name" name="ticketName" maxLength={100} defaultValue={type?.name} /></div>
              <Field label="Price in USD" name="ticketPrice" type="number" inputMode="decimal" min={0.01} max={99999999.99} step={0.01} defaultValue={type?.price} />
              <Field label="Number of tickets" name="ticketQuantity" type="number" inputMode="numeric" min={Math.max(1, sold)} max={2147483647} defaultValue={type?.quantity} />
              <div className="col-span-2 sm:col-span-3"><Field label="Ticket description (optional)" name="ticketDescription" required={false} defaultValue={type?.description ?? ''} /></div>
              {sold > 0
                ? <p className="col-span-2 text-ink-soft">{sold.toLocaleString('en-US')} sold. You cannot remove this ticket type.</p>
                : <button type="button" onClick={() => setRows(rows.filter((row) => row.key !== key))} className={`${link} justify-self-start cursor-pointer`}>Remove ticket type</button>}
            </li>
          )
        })}
      </ul>
      <button type="button" onClick={add} className={`${link} mt-4 cursor-pointer`}>Add a ticket type</button>
    </fieldset>
  )
}
