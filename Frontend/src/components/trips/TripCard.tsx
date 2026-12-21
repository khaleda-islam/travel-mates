import Link from 'next/link'
import { Icon } from '@/components/ui/Icon'
import { coverPhoto, useTripMedia } from '@/features/media/useTripMedia'
import type { Trip } from './useTrips'

const DAY_MS = 24 * 60 * 60 * 1000
const monthDay = new Intl.DateTimeFormat('en-US', { month: 'short', day: 'numeric' })

// Trip dates are plain calendar dates; parse them as local dates so they never shift a day across time zones.
function parseDate(iso: string) {
  const [y, m, d] = iso.split('-').map(Number)
  return new Date(y, m - 1, d)
}

function startOfToday(now: Date) {
  return new Date(now.getFullYear(), now.getMonth(), now.getDate())
}

export function formatTripDates(trip: Pick<Trip, 'startDate' | 'endDate'>): string | null {
  if (!trip.startDate) return null
  const start = parseDate(trip.startDate)
  if (!trip.endDate || trip.endDate === trip.startDate) return monthDay.format(start)
  const end = parseDate(trip.endDate)
  const endLabel = start.getMonth() === end.getMonth() ? String(end.getDate()) : monthDay.format(end)
  return `${monthDay.format(start)} – ${endLabel}`
}

export function tripTiming(trip: Pick<Trip, 'startDate' | 'endDate'>, now = new Date()): string {
  if (!trip.startDate) return 'Planning'
  const today = startOfToday(now)
  const start = parseDate(trip.startDate)
  const end = parseDate(trip.endDate ?? trip.startDate)
  const daysUntil = Math.round((start.getTime() - today.getTime()) / DAY_MS)
  if (daysUntil > 1) return `In ${daysUntil} days`
  if (daysUntil === 1) return 'Tomorrow'
  if (today <= end) return 'Happening now'
  return 'Past trip'
}

const timingTone: Record<string, string> = {
  Planning: 'bg-warning-soft text-foreground',
  'Happening now': 'bg-success-soft text-success',
  'Past trip': 'bg-muted text-muted-foreground',
}

// The trip's newest photo, or contour lines on slate when nobody has shared one yet.
export function TripCover({ url, className = '', showIcon = true }: { url?: string | null; className?: string; showIcon?: boolean }) {
  if (url) {
    // eslint-disable-next-line @next/next/no-img-element
    return <img src={url} alt="" className={`object-cover ${className}`} />
  }
  return (
    <div aria-hidden="true" className={`bg-topo flex items-center justify-center bg-ink text-ink-foreground/70 ${className}`}>
      {showIcon && <Icon name="pin" className="size-7" />}
    </div>
  )
}

export function TripCard({ trip, index, coverUrl }: { trip: Trip; index: number; coverUrl?: string | null }) {
  const dates = formatTripDates(trip)
  const timing = tripTiming(trip)

  return (
    <li>
      <Link
        href={`/trips/${trip.id}`}
        className="group flex gap-4 rounded-bubble border border-border bg-surface p-3 shadow-card transition-all hover:-translate-y-0.5 hover:border-primary/30 hover:shadow-lg focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary sm:gap-5 sm:p-4"
      >
        <TripCover url={coverUrl} className="size-24 shrink-0 rounded-xl sm:size-32" />
        <span className="flex min-w-0 flex-1 flex-col gap-2 py-0.5">
          <span
            className={`w-fit rounded-md px-2 py-0.5 font-mono text-[11px] uppercase tracking-wider ${timingTone[timing] ?? 'bg-primary-soft text-primary'}`}
          >
            {String(index + 1).padStart(2, '0')} · {timing}
          </span>
          <span className="font-display text-xl leading-tight font-bold tracking-tight break-words sm:text-2xl">
            {trip.name}
          </span>
          <span className="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm text-muted-foreground">
            <span className="inline-flex items-center gap-1.5">
              <Icon name="calendar" />
              {dates ?? 'Dates not set yet'}
            </span>
            {trip.destination && (
              <span className="inline-flex min-w-0 items-center gap-1.5 break-words">
                <Icon name="pin" />
                {trip.destination}
              </span>
            )}
          </span>
          <span
            aria-hidden="true"
            className="mt-auto inline-flex items-center gap-1.5 self-end rounded-full bg-primary px-3.5 py-1.5 text-sm font-semibold text-primary-foreground shadow-sm transition-colors group-hover:bg-primary-hover"
          >
            Open trip
            <Icon name="arrowRight" className="size-3.5 transition-transform group-hover:translate-x-0.5" />
          </span>
        </span>
      </Link>
    </li>
  )
}

// A trip card that loads the trip's newest photo for its cover.
export function TripCardWithCover({ trip, index }: { trip: Trip; index: number }) {
  const media = useTripMedia(trip.id)
  return <TripCard trip={trip} index={index} coverUrl={coverPhoto(media.data)?.viewUrl} />
}