'use client'

import type { ReactNode } from 'react'
import Link from 'next/link'
import { useParams, usePathname } from 'next/navigation'
import { Breadcrumbs, type Crumb } from '@/components/ui/Breadcrumbs'
import { Button, buttonClass } from '@/components/ui/Button'
import { Icon, type IconName } from '@/components/ui/Icon'
import { card } from '@/components/ui/styles'
import { TripAccessDenied } from './TripAccessDenied'
import { tripLoadProblem, useTrip } from './useTrips'

const sections = [
  { label: 'Home', path: '', icon: 'home' },
  { label: 'Budget', path: '/budget', icon: 'dollar' },
  { label: 'Calendar', path: '/calendar', icon: 'calendar' },
  { label: 'Photos', path: '/photos', icon: 'image' },
] as const satisfies readonly { label: string; path: string; icon: IconName }[]

// Shared frame for every screen inside a trip (US-003 AC3): breadcrumbs, then the section tabs at the top.
// The tabs sit at the top, not the bottom: on phones a swipe near the bottom edge can leave the app.
// It loads the trip first, so non-members never see any trip screen (US-007 AC4).
export function TripLayout({ children }: { children: ReactNode }) {
  const { tripId } = useParams<{ tripId: string }>()
  const pathname = usePathname()
  const trip = useTrip(tripId)
  const base = `/trips/${tripId}`

  if (trip.isError) {
    const problem = tripLoadProblem(trip.error)
    if (problem === 'forbidden' || problem === 'notFound') return <TripAccessDenied reason={problem} />
    return (
      <main className="mx-auto flex w-full max-w-lg flex-1 flex-col justify-center gap-4 px-5 py-12">
        <div role="alert" className={`${card} flex flex-col items-start gap-3 p-6`}>
          <p className="font-semibold">We couldn&apos;t open this trip.</p>
          <p className="text-muted-foreground">Check your connection, then try again.</p>
          <Button variant="secondary" onClick={() => trip.refetch()}>
            <Icon name="refresh" />
            Try again
          </Button>
        </div>
        <Link href="/trips" className={buttonClass('ghost')}>
          Back to my trips
        </Link>
      </main>
    )
  }

  const tripName = trip.data?.name ?? 'Loading…'
  const currentSection = sections.find(({ path }) => path !== '' && pathname.startsWith(base + path))
  const crumbs: Crumb[] = currentSection
    ? [
        { label: 'Trips', href: '/trips' },
        { label: tripName, href: base },
        { label: currentSection.label },
      ]
    : [{ label: 'Trips', href: '/trips' }, { label: tripName }]

  return (
    <div className="mx-auto flex w-full max-w-6xl flex-1 flex-col">
      <header className="px-5 pt-3 sm:px-8 lg:pt-6">
        <Breadcrumbs items={crumbs} />
      </header>

      <nav
        aria-label="Trip sections"
        className="sticky top-0 z-10 bg-background/90 px-5 pt-2 pb-3 backdrop-blur-sm max-lg:top-[calc(2.8125rem+env(safe-area-inset-top))] sm:px-8"
      >
        <ul className="flex items-center gap-1 rounded-full border border-border bg-surface p-1.5 shadow-card">
          {sections.map(({ label, path, icon }) => {
            const href = base + path
            const current = path === '' ? pathname === base : pathname.startsWith(href)
            return (
              <li key={label} className="min-w-0 flex-1">
                <Link
                  href={href}
                  aria-current={current ? 'page' : undefined}
                  className={`flex min-h-11 items-center justify-center gap-2 rounded-full px-2 text-sm font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary ${
                    current ? 'bg-primary text-primary-foreground shadow-sm' : 'text-muted-foreground hover:bg-muted hover:text-foreground'
                  }`}
                >
                  <Icon name={icon} className="hidden size-4 min-[400px]:block" />
                  {label}
                </Link>
              </li>
            )
          })}
        </ul>
      </nav>

      <div className="flex flex-1 flex-col">{trip.isPending ? <TripSkeleton /> : children}</div>
    </div>
  )
}

function TripSkeleton() {
  return (
    <div aria-busy="true" aria-label="Loading trip" className="flex flex-col gap-4 px-5 pt-3 sm:px-8">
      <div className="h-44 animate-pulse rounded-bubble bg-muted sm:h-56" />
      <div className="h-32 animate-pulse rounded-bubble bg-muted" />
      <div className="grid gap-4 sm:grid-cols-2">
        <div className="h-40 animate-pulse rounded-bubble bg-muted" />
        <div className="h-40 animate-pulse rounded-bubble bg-muted" />
      </div>
    </div>
  )
}

// Rendered by the route layout while the trip id and path are resolved at request time.
export function TripLayoutFallback() {
  return (
    <div className="mx-auto flex w-full max-w-6xl flex-1 flex-col">
      <TripSkeleton />
    </div>
  )
}
