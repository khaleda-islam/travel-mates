'use client'

import Link from 'next/link'
import { usePathname } from 'next/navigation'
import type { ReactNode } from 'react'
import { Icon } from '@/components/ui/Icon'
import { LogoutButton } from '@/features/auth/LogoutButton'

// Frame for every signed-in page: a sidebar on wide screens, a slim top bar on phones.
export function AppShell({ children }: { children: ReactNode }) {
  const pathname = usePathname()
  const onTrips = pathname === '/trips' || pathname.startsWith('/trips/')

  return (
    <div className="flex min-h-dvh flex-1 flex-col lg:flex-row">
      <header className="sticky top-0 z-20 flex items-center justify-between border-b border-border bg-surface/95 px-4 pt-[env(safe-area-inset-top)] backdrop-blur-sm lg:hidden">
        <Brand />
        <LogoutButton />
      </header>

      <aside className="sticky top-0 hidden h-dvh w-60 shrink-0 flex-col border-r border-border bg-surface px-4 py-6 lg:flex">
        <Brand />
        <nav aria-label="Main" className="mt-6 border-t border-border pt-4">
          <ul className="flex flex-col gap-1">
            <li>
              <Link
                href="/trips"
                aria-current={pathname === '/trips' ? 'page' : undefined}
                className={`flex min-h-11 items-center gap-3 rounded-xl px-3 text-sm font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary ${
                  onTrips ? 'bg-muted text-foreground' : 'text-muted-foreground hover:bg-muted hover:text-foreground'
                }`}
              >
                <span aria-hidden="true" className={`size-2 rounded-full ${onTrips ? 'bg-primary' : 'bg-input'}`} />
                Trips
              </Link>
            </li>
          </ul>
        </nav>
        <div className="mt-auto border-t border-border pt-4">
          <LogoutButton className="w-full" />
        </div>
      </aside>

      <div className="flex min-w-0 flex-1 flex-col">{children}</div>
    </div>
  )
}

function Brand() {
  return (
    <Link
      href="/trips"
      className="inline-flex min-h-11 items-center gap-2 rounded-lg px-1 font-display text-lg font-extrabold tracking-tight focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
    >
      <span className="flex size-7 items-center justify-center rounded-lg bg-primary text-primary-foreground">
        <Icon name="send" className="size-4" />
      </span>
      TRAVEL MATES
    </Link>
  )
}
