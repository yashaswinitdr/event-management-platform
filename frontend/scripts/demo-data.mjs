// Fills the app with example events, through the same API that everyone uses. Safe to run twice.
// Usage: npm run demo-data   (needs DEMO_PASSWORD in ../.env)
const base = process.env.API_URL ?? 'http://localhost:8091'
const password = process.env.DEMO_PASSWORD
if (!password) throw new Error('Set DEMO_PASSWORD in the .env file first')

async function call(method, path, body, token) {
  const response = await fetch(base + path, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: `Bearer ${token}` }) },
    body: body && JSON.stringify(body),
  })
  return { ok: response.ok, status: response.status, data: await response.json().catch(() => null) }
}
async function must(...request) {
  const result = await call(...request)
  if (!result.ok) throw new Error(`${request[0]} ${request[1]} failed with ${result.status}: ${result.data?.message}`)
  return result.data
}
async function account(role, firstName) {
  const email = `demo-${role.toLowerCase()}@example.com`
  const existing = await call('POST', '/api/auth/login', { email, password })
  if (existing.ok) return { token: existing.data.token, isNew: false }
  await must('POST', '/api/auth/register', { email, password, firstName, lastName: 'Demo', role })
  return { token: (await must('POST', '/api/auth/login', { email, password })).token, isNew: true }
}
/** Dates are counted from today, so the events never lie in the past. */
function at(days, time) {
  const date = new Date()
  date.setDate(date.getDate() + days)
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}T${time}:00`
}
const ZONES = { Chicago: 'America/Chicago', Austin: 'America/Chicago', 'San Francisco': 'America/Los_Angeles', Seattle: 'America/Los_Angeles' }
const event = (days, start, end, category, title, venueName, location, description, ticketTypes) => ({
  title, description, location, venueName, category, startDate: at(days, start), endDate: at(days, end), status: 'PUBLISHED',
  timeZone: ZONES[location] ?? 'America/New_York',
  ticketTypes: ticketTypes.map(([name, price, quantity, about]) => ({ name, price, quantity, description: about })),
})

const events = [
  event(9, '20:00', '23:00', 'Music', 'Low Tide Quartet', 'The Cellar', 'New York', 'Four players, one microphone and a small room. The quartet plays its new record from start to finish, then takes requests.', [['Standing', 25, 120], ['Table seat', 48.5, 24, 'Includes a reserved chair near the stage']]),
  event(12, '19:30', '21:45', 'Theatre', 'The Last Lighthouse Keeper', 'Harbor Playhouse', 'Boston', 'A keeper gets a letter saying the light will be switched off in the morning. One actor, one night, one storm.', [['Balcony', 32, 80], ['Stalls', 58, 140]]),
  event(15, '21:00', '22:30', 'Comedy', 'New Jokes Only', 'Back Room', 'Chicago', 'Six comedians test material nobody has heard before. Some of it will work.', [['Entry', 15, 6]]),
  event(21, '15:00', '17:00', 'Sports', 'Riverside Rovers against Northgate', 'Riverside Ground', 'Philadelphia', 'The last home match of the season. Gates open one hour before kick-off.', [['Adult', 18, 900], ['Under 16', 7, 400]]),
  event(26, '18:30', '20:00', 'Talks', 'How Bridges Fail', 'City Library', 'New York', 'A structural engineer explains three famous collapses and what each one changed. No maths needed.', [['Seat', 10, 60]]),
  event(33, '12:00', '18:00', 'Food', 'Dumpling Day', 'Canal Market Hall', 'San Francisco', 'Twenty kitchens and one ingredient list. Your ticket includes five tastings.', [['Tasting pass', 35, 300], ['Family pass', 90, 50, 'Two adults and two children']]),
  event(40, '19:00', '23:30', 'Music', 'Strings After Dark', 'Old Post Office', 'Washington', 'A chamber orchestra plays film music by candlelight.', [['General', 40, 200]]),
  event(47, '20:00', '22:00', 'Theatre', 'Twelve Chairs', 'Studio 4', 'Chicago', 'The audience sits on stage, and the play happens around you. Only a few people fit in.', [['Chair', 65, 4]]),
  event(55, '10:00', '16:00', 'Sports', 'Harbor 10K', 'Pier 7', 'Boston', 'A flat route along the water. Your entry includes a number, a time and a banana.', [['Runner', 28, 1500]]),
  event(63, '18:00', '21:00', 'Talks', 'Night of Short Talks', 'Assembly Room', 'Seattle', 'Ten speakers have five minutes each. Topics range from beekeeping to train timetables.', [['Seat', 12, 180]]),
  event(70, '20:30', '23:00', 'Music', 'Paper Lanterns', 'Greenhouse Stage', 'Austin', 'Dream pop from a band that brings its own lights.', [['Standing', 22, 350], ['Balcony', 36, 60]]),
  event(84, '19:00', '21:00', 'Comedy', 'The Improvised Wedding', 'Back Room', 'Chicago', 'You suggest the couple. The cast plays the wedding, including the speeches nobody asked for.', [['Seat', 20, 90]]),
]

const organizer = await account('ORGANIZER', 'Olivia')
const attendee = await account('ATTENDEE', 'Adam')
if (!organizer.isNew) {
  console.log('The demo data is already there.')
} else {
  for (const item of events) {
    const created = await must('POST', '/api/events', item, organizer.token)
    if (item.title === 'Twelve Chairs') await must('POST', '/api/orders/purchase', { ticketTypeId: created.ticketTypes[0].id, quantity: 4 }, attendee.token)
  }
  console.log(`Created ${events.length} events. Log in as demo-organizer@example.com or demo-attendee@example.com.`)
}
