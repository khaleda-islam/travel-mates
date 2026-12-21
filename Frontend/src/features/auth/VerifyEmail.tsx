'use client'

import { useRef, useSyncExternalStore } from 'react'
import Link from 'next/link'
import { useSearchParams } from 'next/navigation'
import { useMutation } from '@tanstack/react-query'
import { isAxiosError } from 'axios'
import { api } from '@/lib/api'
import { Button, buttonClass } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { card, kicker, noticeClass } from '@/components/ui/styles'
import { subscribeSession } from '@/lib/auth-token'
import { authLink, readAuthContext, savedAuthContext } from './auth-context'
import { AuthShell } from './AuthShell'

export function VerifyEmail() {
  const params = useSearchParams()
  const token = params.get('token')
  const valid = !!token && /^[A-Za-z0-9_-]{43}$/.test(token)
  const persisted = useSyncExternalStore(subscribeSession, savedAuthContext, () => null)
  const context = readAuthContext(params, persisted)
  const submitting = useRef(false)
  const verification = useMutation({
    mutationFn: async () => { await api.get('/auth/verify', { params: { token } }) },
    retry: false,
    gcTime: 0,
  })

  async function confirm() {
    if (!valid || submitting.current) return
    submitting.current = true
    try { await verification.mutateAsync() }
    catch { /* Render a safe message below; do not expose the token or transport error. */ }
    finally { submitting.current = false }
  }

  const rejected = isAxiosError(verification.error) && verification.error.response?.status === 400
  return (
    <AuthShell>
      <main className="flex flex-col gap-6">
        <p className={kicker}>Travel Mates / Verify</p>
        <h1 className="-mt-2 font-display text-4xl font-bold tracking-tight">{verification.isSuccess ? 'Email verified' : 'Verify your email'}</h1>
        {verification.isSuccess ? (
          <p role="status" className={`${card} flex items-start gap-3 p-5`}>
            <Icon name="check" className="mt-0.5 size-5 text-success" />
            <span>Your email is verified. Log in with your email and password to open your trips.</span>
          </p>
        ) : !valid ? (
          <p role="alert" className={noticeClass('danger')}>This verification link is missing or invalid. Open the complete link from your registration email.</p>
        ) : (
          <div className={`${card} flex flex-col gap-5 p-5 sm:p-6`}>
            <p className="text-muted-foreground">Confirm your email address to finish creating your account.</p>
            {verification.isError && <p role="alert" className={noticeClass('danger')}>
              {rejected ? 'This link is invalid, expired, or already used. If you already verified your email, log in. Otherwise, contact your project administrator for help.'
                : 'We could not verify your email. Check your connection and try again.'}
            </p>}
            <Button onClick={confirm} disabled={verification.isPending || rejected} className="min-h-12 text-base">
              {verification.isPending ? 'Verifying…' : 'Verify my email'}
            </Button>
          </div>
        )}
        <Link href={authLink('/login', context)} className={buttonClass(verification.isSuccess ? 'primary' : 'secondary', 'min-h-12 text-base')}>Go to login</Link>
      </main>
    </AuthShell>
  )
}
