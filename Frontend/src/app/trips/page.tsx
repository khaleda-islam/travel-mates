'use client'

import { useState } from 'react'
import { Button } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { card, kicker } from '@/components/ui/styles'
import { WhereToNext } from '@/components/ui/WhereToNext'
import { CreateTripModal } from '@/components/trips/CreateTripModal'
import { TripCardWithCover } from '@/components/trips/TripCard'
import { useTrips } from '@/components/trips/useTrips'

// US-003: trip list dashboard ("Where to next?") with the Create Workspace modal.
export default function TripsPage() {
  const trips = useTrips()
  const [creating, setCreating] = useState(false)
  const hasTrips = (trips.data?.length ?? 0) > 0

  return (
    <main className="mx-auto flex w-full max-w-3xl flex-1 flex-col gap-6 px-5 pt-6 pb-28 sm:px-8 lg:pt-10">
      <div className="space-y-2">
        <p className={kicker}>Trips / All</p>
        <WhereToNext className="text-[2.5rem] leading-tight sm:text-5xl" />
        <p className="text-muted-foreground">One place for your group&apos;s plans, costs and photos.</p>
      </div>

      {trips.isPending && (
        <ul aria-busy="true" aria-label="Loading your trips" className="flex flex-col gap-4">
          {[0, 1, 2].map((i) => (
            <li key={i} className={`${card} flex h-36 animate-pulse gap-4 p-4`}>
              <div className="size-28 rounded-xl bg-muted" />
              <div className="flex flex-1 flex-col gap-3 py-1">
                <div className="h-4 w-24 rounded bg-muted" />
                <div className="h-6 w-2/3 rounded bg-muted" />
                <div className="h-4 w-1/2 rounded bg-muted" />
              </div>
            </li>
          ))}
        </ul>
      )}

      {trips.isError && (
        <div role="alert" className={`${card} flex flex-col items-start gap-3 p-5`}>
          <p className="font-semibold">We couldn&apos;t load your trips.</p>
          <p className="text-sm text-muted-foreground">Check your connection, then try again.</p>
          <Button variant="secondary" onClick={() => trips.refetch()}>
            <Icon name="refresh" />
            Try again
          </Button>
        </div>
      )}

      {trips.isSuccess && !hasTrips && (
        <div className={`${card} flex flex-col items-start gap-3 border-dashed p-6 sm:p-8`}>
          <span className="flex size-12 items-center justify-center rounded-xl bg-primary-soft text-primary">
            <Icon name="pin" className="size-6" />
          </span>
          <p className="font-display text-2xl font-bold tracking-tight">Plan your first trip</p>
          <p className="text-muted-foreground">
            Create a trip, then invite your group to share plans, costs and photos.
          </p>
        </div>
      )}

      {hasTrips && (
        <ul aria-label="Your trips" className="flex flex-col gap-4">
          {trips.data!.map((trip, index) => (
            <TripCardWithCover key={trip.id} trip={trip} index={index} />
          ))}
        </ul>
      )}

      <Button
        onClick={() => setCreating(true)}
        className="fixed right-5 bottom-[max(1.25rem,env(safe-area-inset-bottom))] z-10 min-h-14 rounded-full! px-6 text-base shadow-lg shadow-primary/30 sm:right-8 lg:right-10"
      >
        <Icon name="plus" className="size-5" />
        New trip
      </Button>

      <CreateTripModal open={creating} onClose={() => setCreating(false)} />
    </main>
  )
}
