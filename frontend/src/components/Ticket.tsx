import type { ReactNode } from 'react'
import { paperFor } from '../categories'
import { dateParts } from '../format'

type Props = { category: string | null; startDate: string; children: ReactNode }

export function Ticket({ category, startDate, children }: Props) {
  const { day, month, weekday, year } = dateParts(startDate)
  const paper = paperFor(category)
  return (
    <div className="flex">
      <time
        dateTime={startDate}
        className={`${paper} paper-stub flex w-22 shrink-0 origin-bottom-right flex-col items-center justify-center rounded-l-lg border-r-2 border-dashed border-ink/40 py-5 transition-transform duration-200 group-hover:-translate-x-1 group-hover:-rotate-2 motion-reduce:transition-none sm:w-36`}
      >
        <span className="text-sm">{weekday}</span>
        <span className="type-narrow text-6xl leading-none sm:text-8xl">{day}</span>
        <span className="text-sm">{month} {year}</span>
      </time>
      <div className={`${paper} paper-body min-w-0 grow rounded-r-lg p-5 sm:p-7`}>{children}</div>
    </div>
  )
}
