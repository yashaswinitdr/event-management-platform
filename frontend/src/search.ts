const FILTERS = ['q', 'location', 'category', 'from'] as const

/** Turns the address of the page into API parameters. Empty fields are left out. */
export function toQuery(params: URLSearchParams) {
  const query: Partial<Record<(typeof FILTERS)[number], string>> = {}
  for (const name of FILTERS) {
    const value = params.get(name)?.trim()
    if (value) query[name] = value
  }
  return { ...query, page: pageNumber(params) - 1, size: 10 }
}

/** People count pages from 1, the API counts from 0. */
export function pageNumber(params: URLSearchParams) {
  const page = Number(params.get('page') ?? 1)
  return Number.isInteger(page) && page > 0 ? page : 1
}

export function pageLink(params: URLSearchParams, page: number) {
  const next = new URLSearchParams(params)
  next.set('page', String(page))
  return `?${next}`
}

export const hasFilters = (params: URLSearchParams) => FILTERS.some((name) => Boolean(params.get(name)?.trim()))

const FIELD_NAMES: Record<string, string> = { q: 'Event name', location: 'City', category: 'Category', from: 'From date' }

/** Turns the first field error of the API into a sentence, using the field names people see. */
export function searchProblem(fieldErrors: Record<string, string> = {}) {
  const [field, message] = Object.entries(fieldErrors)[0] ?? []
  const name = field && FIELD_NAMES[field]
  return name ? `${name} ${message}` : 'This search does not work. Change it and try again.'
}

/** Reads an id from the page address. Anything that is not a whole number is a page that does not exist. */
export function toId(value: string | undefined) {
  if (!value || !/^\d{1,15}$/.test(value)) throw new Response(null, { status: 404 })
  return Number(value)
}
