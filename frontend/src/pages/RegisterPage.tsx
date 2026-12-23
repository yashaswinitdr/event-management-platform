import { Form, Link, redirect, useActionData, useLocation, useNavigation, type ActionFunctionArgs } from 'react-router'
import { api } from '../api/client'
import { button, Field, link, Problem } from '../components/Form'
import { nextPath, saveSession } from '../session'

type Problems = { form?: string; fields?: Record<string, string> }

const FIELD_HELP: Record<string, string> = {
  firstName: 'Enter your first name.',
  lastName: 'Enter your last name.',
  email: 'Enter an email address like name@example.com.',
  password: 'Use at least 6 characters, not only spaces.',
}

/** The API says which fields are wrong. The words come from here, because the API's own are written for developers. */
export function registerProblems(status: number, error?: { message: string; fieldErrors?: Record<string, string> }): Problems {
  if (status >= 500) return { form: 'Your account could not be created right now. Try again in a moment.' }
  const wrong = Object.entries(FIELD_HELP).filter(([name]) => error?.fieldErrors?.[name])
  if (wrong.length > 0) return { fields: Object.fromEntries(wrong) }
  return { form: error?.message ?? 'Check your details and try again.' }
}

export async function registerAction({ request }: ActionFunctionArgs) {
  const form = await request.formData()
  const text = (name: string) => String(form.get(name)).trim()
  const account = { email: text('email'), password: String(form.get('password')) }
  const created = await api.POST('/api/auth/register', {
    body: { ...account, firstName: text('firstName'), lastName: text('lastName'), role: form.get('role') === 'ORGANIZER' ? 'ORGANIZER' : 'ATTENDEE' },
  })
  if (!created.data) return registerProblems(created.response.status, created.error)

  const login = await api.POST('/api/auth/login', { body: account })
  if (!login.data) return redirect(`/login${new URL(request.url).search}`)
  saveSession(login.data)
  return redirect(nextPath(request))
}

export function RegisterPage() {
  const problems = useActionData<Problems>()
  const busy = useNavigation().state !== 'idle'
  const { search } = useLocation()
  const errors = problems?.fields ?? {}
  return (
    <div className="mt-4 max-w-md">
      <title>Create an account | Box Office</title>
      <h1 className="type-wide text-4xl text-balance">Create an account</h1>
      <p className="mt-3">You need one to buy or sell tickets.</p>
      <Form method="post" className="mt-8 grid gap-5">
        <Problem text={problems?.form} />
        <fieldset>
          <legend>What do you want to do?</legend>
          <div className="mt-1 flex flex-wrap gap-6">
            <label className="flex cursor-pointer items-center gap-2 py-2"><input type="radio" name="role" value="ATTENDEE" defaultChecked className="size-5 accent-ink" />Buy tickets</label>
            <label className="flex cursor-pointer items-center gap-2 py-2"><input type="radio" name="role" value="ORGANIZER" className="size-5 accent-ink" />Sell tickets for my events</label>
          </div>
        </fieldset>
        <div className="grid gap-5 sm:grid-cols-2">
          <Field label="First name" name="firstName" autoComplete="given-name" maxLength={100} error={errors.firstName} />
          <Field label="Last name" name="lastName" autoComplete="family-name" maxLength={100} error={errors.lastName} />
        </div>
        <Field label="Email" name="email" type="email" autoComplete="email" error={errors.email} />
        <Field label="Password (at least 6 characters)" name="password" type="password" autoComplete="new-password" minLength={6} error={errors.password} />
        <button type="submit" disabled={busy} className={button}>{busy ? 'Creating account…' : 'Create account'}</button>
      </Form>
      <p className="mt-6">Already have an account? <Link to={`/login${search}`} className={link}>Log in</Link></p>
    </div>
  )
}
