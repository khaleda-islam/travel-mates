export type FormValues = { displayName: string; email: string; password: string }
export type FieldErrors = Partial<Record<keyof FormValues, string>>

export function validateAuth(form: FormValues, registering: boolean): FieldErrors {
  const errors: FieldErrors = {}
  if (registering) {
    if (!form.displayName.trim()) errors.displayName = 'Enter your display name.'
    else if (form.displayName.length > 100) errors.displayName = 'Keep your display name to 100 characters or fewer.'
  }
  if (!form.email.trim()) errors.email = 'Enter your email address.'
  else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) errors.email = 'Enter an email address like name@example.com.'
  if (!form.password.trim()) errors.password = 'Enter your password.'
  else if (registering && form.password.length < 8) errors.password = 'Use at least 8 characters for your password.'
  return errors
}
