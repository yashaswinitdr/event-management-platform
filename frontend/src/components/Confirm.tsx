import { useState, type ReactNode } from 'react'
import { Form, useNavigation } from 'react-router'
import { button, link } from './Form'

type Props = { action: string; question: string; confirm: string; keep: string; intent: string; children: ReactNode }

/** A link that asks again before it does something that cannot be undone. The safe answer has the keyboard focus. */
export function Confirm({ action, question, confirm, keep, intent, children }: Props) {
  const [asking, setAsking] = useState(false)
  const busy = useNavigation().formMethod === 'POST'
  if (!asking) return <button type="button" onClick={() => setAsking(true)} className={`${link} cursor-pointer`}>{action}</button>
  return (
    <Form method="post" className="max-w-2xl rounded-lg border-2 border-ink p-5">
      <p className="font-semibold">{question}</p>
      <p className="mt-1">{children}</p>
      <div className="mt-4 flex flex-wrap items-center gap-6">
        <button type="submit" name="intent" value={intent} disabled={busy} className={button}>{confirm}</button>
        <button type="button" autoFocus disabled={busy} onClick={() => setAsking(false)} className={`${link} cursor-pointer`}>{keep}</button>
      </div>
    </Form>
  )
}
