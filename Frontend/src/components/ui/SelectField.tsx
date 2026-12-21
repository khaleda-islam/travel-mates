import { useId, type SelectHTMLAttributes } from 'react'
import { Icon } from './Icon'
import { fieldClass } from './TextField'

type Props = SelectHTMLAttributes<HTMLSelectElement> & {
  label: string
  error?: string
  hint?: string
}

// A labelled dropdown that looks and reads like TextField. Pass <option> elements as children.
export function SelectField({ label, error, hint, id, className = '', children, ...props }: Props) {
  const generatedId = useId()
  const selectId = id ?? generatedId
  const describedBy = error ? `${selectId}-error` : hint ? `${selectId}-hint` : undefined

  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={selectId} className="text-sm font-medium">
        {label}
        {!props.required && <span className="font-normal text-muted-foreground"> (optional)</span>}
      </label>
      <select
        id={selectId}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy}
        className={`${fieldClass} ${error ? 'border-danger' : 'border-input'} ${className}`}
        {...props}
      >
        {children}
      </select>
      {error ? (
        <p id={`${selectId}-error`} className="flex items-start gap-1.5 text-sm text-danger">
          <Icon name="alert" className="mt-0.5 size-4" />
          <span>{error}</span>
        </p>
      ) : hint ? (
        <p id={`${selectId}-hint`} className="text-sm text-muted-foreground">{hint}</p>
      ) : null}
    </div>
  )
}
