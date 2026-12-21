'use client'

import { useEffect, useRef, useSyncExternalStore, type ReactNode } from 'react'
import { useRouter } from 'next/navigation'
import { useQueryClient } from '@tanstack/react-query'
import { clearToken, getToken, subscribeSession } from '@/lib/auth-token'
import { safeReturnTo } from './auth-context'

// Mounted once in Providers; clear cached private data when the identity changes.
export function SessionManager() {
  const client = useQueryClient()
  const previous = useRef<string | null>(getToken())
  useEffect(() => subscribeSession(() => {
    const current = getToken()
    if (previous.current !== current) {
      previous.current = current
      client.clear()
    }
  }), [client])
  return null
}

export function RequireSession({ children }: { children: ReactNode }) {
  const token = useSyncExternalStore(subscribeSession, getToken, () => null)
  const router = useRouter()
  useEffect(() => {
    // Hydration initially uses the empty server snapshot. Re-read storage before
    // redirecting so a valid returning browser session is not sent to login.
    if (!getToken()) {
      clearToken()
      const returnTo = safeReturnTo(window.location.pathname + window.location.search)
      router.replace('/login?' + new URLSearchParams({ returnTo }))
    }
  }, [token, router])
  return token ? children : <p role="status" className="p-5">Checking your session…</p>
}
