'use client'

import { useRouter } from 'next/navigation'
import { Button } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { clearToken } from '@/lib/auth-token'
import { clearAuthContext } from './auth-context'

// US-002 / FR-003: end the session on this device. JWTs are stateless, so there is no server call:
// clearing the token makes SessionManager drop cached private data, and the next login starts fresh.
export function LogoutButton({ className = '' }: { className?: string }) {
  const router = useRouter()

  function logout() {
    clearAuthContext()
    clearToken()
    router.replace('/login')
  }

  return (
    <Button type="button" onClick={logout} className={className}>
      <Icon name="logout" />
      Log out
    </Button>
  )
}
