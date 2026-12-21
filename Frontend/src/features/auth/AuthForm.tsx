'use client'

import { useEffect, useRef, useState, useSyncExternalStore, type FormEvent } from 'react'
import Link from 'next/link'
import { useRouter, useSearchParams } from 'next/navigation'
import { useQueryClient } from '@tanstack/react-query'
import { Button, buttonClass } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { card, kicker, noticeClass } from '@/components/ui/styles'
import { TextField } from '@/components/ui/TextField'
import { setToken, tokenExpiresAt, subscribeSession } from '@/lib/auth-token'
import { authLink, clearAuthContext, readAuthContext, safeReturnTo, saveAuthContext, savedAuthContext } from './auth-context'
import { AuthShell } from './AuthShell'
import { describeAuthError, useLogin, useRegister } from './useAuth'
import { validateAuth, type FieldErrors } from './validation'

export function AuthForm({ mode }: { mode: 'login' | 'register' }) {
  const registering = mode === 'register'
  const router = useRouter()
  const params = useSearchParams()
  const queryClient = useQueryClient()
  const login = useLogin()
  const register = useRegister()
  const [form, setForm] = useState({ displayName: '', email: '', password: '' })
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({})
  const [error, setError] = useState<string | null>(null)
  const [registeredEmail, setRegisteredEmail] = useState<string | null>(null)
  const [showPassword, setShowPassword] = useState(false)
  const alertRef = useRef<HTMLParagraphElement>(null)
  const submitting = useRef(false)
  const pending = login.isPending || register.isPending
  // Read persisted context only on the client; query links remain the source during SSR.
  const persisted = useSyncExternalStore(subscribeSession, savedAuthContext, () => null)
  const context = readAuthContext(params, persisted)
  useEffect(() => { if (error) alertRef.current?.focus() }, [error])

  function update(field: keyof typeof form, value: string) {
    setForm(current => ({ ...current, [field]: value }))
    setFieldErrors(current => ({ ...current, [field]: undefined }))
    setError(null)
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (submitting.current) return
    const errors = validateAuth(form, registering)
    setFieldErrors(errors)
    setError(null)
    if (Object.keys(errors).length) {
      event.currentTarget.querySelector<HTMLInputElement>(`[name="${Object.keys(errors)[0]}"]`)?.focus()
      return
    }
    submitting.current = true
    saveAuthContext(context)
    const email = form.email.trim().toLowerCase()
    try {
      if (registering) {
        await register.mutateAsync({ displayName: form.displayName.trim(), email, password: form.password })
        setForm(current => ({ ...current, password: '' }))
        setRegisteredEmail(email)
      } else {
        const result = await login.mutateAsync({ email, password: form.password,
          ...(context.inviteToken ? { inviteToken: context.inviteToken } : {}) })
        if (!result.user.verified || result.tokenType !== 'Bearer'
          || tokenExpiresAt(result.accessToken) !== Date.parse(result.expiresAt)) throw new Error('Invalid session response')
        try { setToken(result.accessToken) }
        catch { setError('Your browser could not save this session. Allow site storage, then try logging in again.'); return }
        queryClient.clear()
        clearAuthContext()
        setForm(current => ({ ...current, password: '' }))
        const destination = result.pendingInviteToken
          ? '/join?' + new URLSearchParams({ token: result.pendingInviteToken }) : context.returnTo
        router.replace(safeReturnTo(destination))
      }
    } catch (failure) {
      setError(describeAuthError(failure, registering))
    } finally {
      submitting.current = false
      // Do not retain credentials in the mutation cache after either outcome.
      login.reset()
      register.reset()
    }
  }

  if (registeredEmail) return (
    <AuthShell>
      <main className="flex flex-col gap-6">
        <p className={kicker}>Travel Mates / Verify</p>
        <div role="status" className={`${card} flex flex-col gap-4 p-6`}>
          <span className="flex size-12 items-center justify-center rounded-full bg-primary-soft text-primary">
            <Icon name="mail" className="size-6" />
          </span>
          <h1 className="font-display text-3xl font-bold tracking-tight">Check your email</h1>
          <p className="break-words text-muted-foreground">We sent a verification link to <span className="font-semibold text-foreground">{registeredEmail}</span>. Check your inbox and spam folder. Verify your email before logging in.</p>
        </div>
        <Link className={buttonClass('primary', 'min-h-12 w-full text-base')} href={authLink('/login', context)}>Go to login</Link>
      </main>
    </AuthShell>
  )

  return (
    <AuthShell>
      <main className="flex flex-col gap-7">
        <Link href="/" className={`${kicker} inline-flex min-h-11 items-center self-start hover:text-primary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary`}>Travel Mates / Home</Link>
        <header className="-mt-3">
          <h1 className="font-display text-4xl leading-tight font-bold tracking-tight">{registering ? 'Create your account' : 'Welcome back'}</h1>
          <p className="mt-2 text-lg text-muted-foreground">{registering ? 'Start or join a trip with your group.' : 'Log in to see your trips.'}</p>
        </header>
        <form noValidate onSubmit={submit} aria-busy={pending} className="flex min-w-0 flex-col gap-5">
          {error && <p ref={alertRef} tabIndex={-1} role="alert" className={noticeClass('danger', 'font-semibold outline-offset-2')}>{error}</p>}
          {registering && <TextField name="displayName" label="Display name" icon="user" required autoComplete="nickname" maxLength={100}
            value={form.displayName} onChange={e => update('displayName', e.target.value)} error={fieldErrors.displayName} disabled={pending} />}
          <TextField name="email" label="Email" icon="mail" type="email" required autoComplete="email" autoCapitalize="none" spellCheck={false}
            value={form.email} onChange={e => update('email', e.target.value)} error={fieldErrors.email} disabled={pending} />
          <TextField name="password" label="Password" icon="lock" type={showPassword ? 'text' : 'password'} required autoComplete={registering ? 'new-password' : 'current-password'}
            hint={registering ? 'Use at least 8 characters.' : undefined} value={form.password}
            onChange={e => update('password', e.target.value)} error={fieldErrors.password} disabled={pending}
            trailing={
              <button type="button" aria-pressed={showPassword} onClick={() => setShowPassword(v => !v)}
                className="inline-flex h-11 items-center gap-1.5 rounded-lg px-3 text-sm font-medium text-muted-foreground hover:text-foreground focus-visible:outline-2 focus-visible:outline-primary">
                <Icon name={showPassword ? 'eyeOff' : 'eye'} />
                {showPassword ? 'Hide password' : 'Show password'}
              </button>
            } />
          {!registering && <p className="text-sm text-muted-foreground">Check your email address and password carefully. If your account is unverified, use the verification link in your inbox.</p>}
          <Button type="submit" disabled={pending} className="min-h-12 w-full text-base">
            {pending ? (registering ? 'Creating account…' : 'Logging in…') : (registering ? 'Create account' : 'Log in')}
            {!pending && <Icon name="arrowRight" />}
          </Button>
        </form>
        <p className="flex flex-wrap items-center gap-x-2 border-t border-border pt-5 text-sm text-muted-foreground">{registering ? 'Already have an account?' : 'New here?'}
          <Link onClick={() => saveAuthContext(context)} href={authLink(registering ? '/login' : '/register', context)} className="inline-flex min-h-11 items-center font-semibold text-primary hover:underline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary">{registering ? 'Log in instead' : 'Create an account'}</Link>
        </p>
      </main>
    </AuthShell>
  )
}
