import type { InputHTMLAttributes } from 'react'

export const button = 'cursor-pointer rounded-lg bg-ink px-6 py-3 font-semibold text-white disabled:cursor-default disabled:opacity-60'
export const link = 'font-semibold underline underline-offset-4'

type Props = InputHTMLAttributes<HTMLInputElement> & { name: string; label: string; error?: string }

export function Field({ label, error, ...input }: Props) {
  const errorId = `${input.name}-error`
  return (
    <div>
      <label>
        {label}
        <input
          required
          aria-invalid={Boolean(error)}
          aria-describedby={error ? errorId : undefined}
          className="mt-1 block h-12 w-full rounded-lg border border-ink-soft bg-white px-3 aria-invalid:border-2 aria-invalid:border-danger"
          {...input}
        />
      </label>
      {error && <p id={errorId} className="mt-1 text-danger">{error}</p>}
    </div>
  )
}

export function Problem({ text }: { text?: string }) {
  return text ? <p role="alert" className="border-l-4 border-danger pl-3 font-semibold text-danger">{text}</p> : null
}
