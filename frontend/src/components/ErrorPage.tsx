import { isRouteErrorResponse, Link, useRevalidator, useRouteError } from 'react-router'

export function ErrorPage() {
  const error = useRouteError()
  const { revalidate, state } = useRevalidator()
  const status = isRouteErrorResponse(error) ? error.status : 500
  const notFound = status === 404
  if (status === 403) {
    return (
      <div className="py-16">
        <title>No access | Box Office</title>
        <h1 className="type-wide text-3xl">Your account cannot open this page</h1>
        <p className="mt-3 max-w-prose">Attendees buy tickets, organizers manage events, and admins see reports. Log out, then log in with the right one.</p>
      </div>
    )
  }
  return (
    <div className="py-16">
      <title>{notFound ? 'Not found | Box Office' : 'Something went wrong | Box Office'}</title>
      <h1 className="type-wide text-3xl">{notFound ? 'This page does not exist' : 'The page could not be loaded'}</h1>
      <p className="mt-3 max-w-prose">
        {notFound
          ? 'The address may be wrong, or the event is no longer on sale.'
          : 'The ticket service did not answer as expected. Wait a moment, then try again.'}
      </p>
      <div className="mt-6 flex gap-6">
        {!notFound && (
          <button type="button" onClick={() => revalidate()} className="cursor-pointer rounded-lg bg-ink px-5 py-3 font-semibold text-white">
            {state === 'loading' ? 'Trying again…' : 'Try again'}
          </button>
        )}
        <Link to="/" className="py-3 font-semibold underline underline-offset-4">See all events</Link>
      </div>
    </div>
  )
}
