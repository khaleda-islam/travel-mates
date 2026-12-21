import { useId, type InputHTMLAttributes, type ReactNode } from 'react'
import { Icon, type IconName } from './Icon'

type Props = InputHTMLAttributes<HTMLInputElement> & {
  label: string
  error?: string
  hint?: string
  // Small icon before the label text.
  icon?: IconName
  // A control drawn inside the right end of the box, such as a show-password button.
  trailing?: ReactNode
}

export const fieldClass =
  'min-h-11 w-full rounded-xl border bg-surface px-3.5 text-base text-foreground shadow-xs outline-none transition-colors placeholder:text-muted-foreground focus:border-primary focus:ring-3 focus:ring-primary/20 disabled:cursor-not-allowed disabled:bg-muted disabled:opacity-70'

export function TextField({ label, error, hint, icon, trailing, id, className = '', ...props }: Props) {
  const generatedId = useId()
  const inputId = id ?? generatedId
  const describedBy = error ? `${inputId}-error` : hint ? `${inputId}-hint` : undefined

  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={inputId} className="flex items-center gap-1.5 text-sm font-medium">
        {icon && <Icon name={icon} className="size-4 text-muted-foreground" />}
        <span>
          {label}
          {!props.required && <span className="font-normal text-muted-foreground"> (optional)</span>}
        </span>
      </label>
      <div className="relative">
        <input
          id={inputId}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          className={`${fieldClass} ${trailing ? 'pr-36' : ''} ${error ? 'border-danger' : 'border-input'} ${className}`}
          {...props}
        />
        {trailing && <div className="absolute inset-y-0 right-1 flex items-center">{trailing}</div>}
      </div>
      {error ? (
        <p id={`${inputId}-error`} className="flex items-start gap-1.5 text-sm text-danger">
          <Icon name="alert" className="mt-0.5 size-4" />
          <span>{error}</span>
        </p>
      ) : hint ? (
        <p id={`${inputId}-hint`} className="text-sm text-muted-foreground">{hint}</p>
      ) : null}
    </div>
  )
}
