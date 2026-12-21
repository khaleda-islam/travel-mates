import { AppShell } from '@/components/layout/AppShell'
import { RequireSession } from '@/features/auth/SessionManager'
import type { ReactNode } from 'react'

export default function TripsLayout({ children }: { children: ReactNode }) {
  return (
    <RequireSession>
      <AppShell>{children}</AppShell>
    </RequireSession>
  )
}
