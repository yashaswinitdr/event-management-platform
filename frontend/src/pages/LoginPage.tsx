import { Form, Link, redirect, useActionData, useLocation, useNavigation, type ActionFunctionArgs, type LoaderFunctionArgs } from 'react-router'
import { api } from '../api/client'
import { button, Field, link, Problem } from '../components/Form'
import { getSession, nextPath, saveSession } from '../session'

/** Used by the login and the register page: people who are logged in do not need them. */
export function guestLoader({ request }: LoaderFunctionArgs) {
  return getSession() ? redirect(nextPath(request)) : null
}

export async function loginAction({ request }: ActionFunctionArgs) {
  const form = await request.formData()
  const { data, response } = await api.POST('/api/auth/login', {
    body: { email: String(form.get('email')).trim(), password: String(form.get('password')) },
  })
  if (data) {
    saveSession(data)
    return redirect(nextPath(request))
  }
  // The answer is the same for an unknown email, so nobody can find out who has an account here.
  return response.status < 500 ? 'The email or password is wrong.' : 'You could not be logged in right now. Try again in a moment.'
}

export function LoginPage() {
  const problem = useActionData<string>()
  const busy = useNavigation().state !== 'idle'
  const { search } = useLocation()
  return (
    <div className="mt-4 max-w-md">
      <title>Log in | Box Office</title>
      <h1 className="type-wide text-4xl">Log in</h1>
      {search && <p className="mt-3">Log in to continue.</p>}
      <Form method="post" className="mt-8 grid gap-5">
        <Problem text={problem} />
        <Field label="Email" name="email" type="email" autoComplete="email" />
        <Field label="Password" name="password" type="password" autoComplete="current-password" />
        <button type="submit" disabled={busy} className={button}>{busy ? 'Logging in…' : 'Log in'}</button>
      </Form>
      <p className="mt-6">New here? <Link to={`/register${search}`} className={link}>Create an account</Link></p>
    </div>
  )
}
