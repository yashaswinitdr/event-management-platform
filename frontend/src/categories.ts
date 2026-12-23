/** Each category has its own paper colour, so the colour of a ticket tells you what kind of event it is. */
const PAPER: Record<string, string> = {
  music: 'bg-pink',
  theatre: 'bg-marigold',
  comedy: 'bg-mint',
  sports: 'bg-sky',
  talks: 'bg-lilac',
  food: 'bg-tangerine',
}

export const CATEGORIES = ['Music', 'Theatre', 'Comedy', 'Sports', 'Talks', 'Food']

export const paperFor = (category: string | null) => PAPER[category?.toLowerCase() ?? ''] ?? 'bg-plain'
