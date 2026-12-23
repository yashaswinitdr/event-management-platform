import { Link } from 'react-router'
import { pageLink, pageNumber } from '../search'
import { link } from './Form'

export function Pages({ params, last }: { params: URLSearchParams; last: number }) {
  const page = pageNumber(params)
  if (last < 2) return null
  return (
    <nav aria-label="Pages" className="mt-8 flex items-center gap-6">
      {page > 1 && <Link to={pageLink(params, Math.min(page - 1, last))} className={link}>Previous</Link>}
      <span>Page {page} of {last}</span>
      {page < last && <Link to={pageLink(params, page + 1)} className={link}>Next</Link>}
    </nav>
  )
}
