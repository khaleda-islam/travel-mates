'use client'

import Link from 'next/link'
import { useParams } from 'next/navigation'
import { useState, type ReactNode } from 'react'
import { Button } from '@/components/ui/Button'
import { Icon, type IconName } from '@/components/ui/Icon'
import { card, kicker } from '@/components/ui/styles'
import { useEvents } from '@/features/calendar/useCalendar'
import { formatMoney, useExpenseSummary } from '@/features/expenses/expenses'
import { coverPhoto, isVideo, useTripMedia } from '@/features/media/useTripMedia'
import { formatTripDates, TripCover } from './TripCard'
import { EditTripModal } from './EditTripModal'
import { InvitePanel } from './InvitePanel'
import { useTrip } from './useTrips'

// US-003 AC3: the workspace home with Budget, Calendar and Photos.
export function TripWorkspace() {
  const { tripId } = useParams<{ tripId: string }>()
  const { data: trip } = useTrip(tripId)
  const media = useTripMedia(tripId)
  const [editing, setEditing] = useState(false)
  if (!trip) return null

  const base = `/trips/${trip.id}`
  const dates = formatTripDates(trip)
  const cover = coverPhoto(media.data)

  return (
    <main className="flex flex-col gap-5 px-5 pt-2 pb-10 sm:px-8">
      <header className="relative isolate flex min-h-52 flex-col justify-end overflow-hidden rounded-bubble bg-ink text-primary-foreground shadow-card sm:min-h-64">
        <TripCover url={cover?.viewUrl} showIcon={false} className="absolute inset-0 -z-10 size-full" />
        <div aria-hidden="true" className="absolute inset-0 -z-10 bg-linear-to-t from-foreground/80 via-foreground/35 to-foreground/5" />
        <div className="flex flex-col gap-3 p-5 sm:p-7">
          <h1 className="font-display text-4xl leading-tight font-bold tracking-tight wrap-break-word drop-shadow-sm sm:text-5xl">
            {trip.name}
          </h1>

          <ul aria-label="Trip details" className="flex flex-wrap gap-2">
            <li className={heroChip}>
              <Icon name="calendar" className="size-3.5 text-primary" />
              {dates ?? 'Dates not set yet'}
            </li>
            {trip.destination && (
              <li className={`${heroChip} wrap-break-word`}>
                <Icon name="pin" className="size-3.5 text-danger" />
                {trip.destination}
              </li>
            )}
          </ul>

          {/* Only the organizer can change trip details; the backend refuses anyone else. */}
          {trip.role === 'ORGANIZER' && (
            <div>
              <Button variant="secondary" onClick={() => setEditing(true)} className="mt-1">
                <Icon name="edit" />
                Edit trip details
              </Button>
              <EditTripModal trip={trip} open={editing} onClose={() => setEditing(false)} />
            </div>
          )}
        </div>
      </header>

      <section aria-label="Trip sections" className="flex flex-col gap-5">
        <SectionCard href={`${base}/budget`} number="01" title="Budget" icon="dollar">
          <BudgetSummary tripId={trip.id} />
        </SectionCard>

        <div className="grid gap-5 md:grid-cols-2">
          <SectionCard href={`${base}/calendar`} number="02" title="Calendar" icon="calendar">
            <CalendarSummary tripId={trip.id} />
          </SectionCard>
          <SectionCard href={`${base}/photos`} number="03" title="Photos" icon="image">
            <PhotoSummary tripId={trip.id} />
          </SectionCard>
        </div>
      </section>

      <InvitePanel tripId={trip.id} />
    </main>
  )
}

const heroChip =
  'inline-flex items-center gap-1.5 rounded-full bg-surface/95 px-3 py-1.5 text-xs font-semibold text-foreground shadow-sm'

const actionPill =
  'inline-flex shrink-0 items-center gap-1.5 rounded-lg border border-border bg-surface px-3 py-1.5 text-sm font-semibold text-foreground shadow-xs transition-colors group-hover:border-primary/40 group-hover:text-primary'

const textAction = 'inline-flex items-center gap-1 text-sm font-semibold text-primary'

// Fixed: GET /expenses is paged and amounts are in cents, so the card reads every page and sums amountCents.
function BudgetSummary({ tripId }: { tripId: string }) {
  const summary = useExpenseSummary(tripId)

  let text: ReactNode
  if (summary.isPending) text = 'Checking costs…'
  else if (summary.isError) text = 'Open to see the budget.'
  else if (summary.data.count === 0) text = 'No expenses yet. Add the first shared cost.'
  else
    text = (
      <>
        {summary.data.count === 1 ? '1 expense logged' : `${summary.data.count} expenses logged`} ·{' '}
        <span className="font-semibold text-foreground">{formatMoney(summary.data.totalCents)} total</span>
      </>
    )

  const latest = summary.data?.latest
  return (
    <>
      <p className="text-sm text-muted-foreground">{text}</p>
      <span className="mt-auto flex items-center justify-between gap-3 rounded-xl border border-border bg-muted/60 p-3">
        {latest ? (
          <span className="flex min-w-0 items-center gap-3">
            <span aria-hidden="true" className="flex size-9 shrink-0 items-center justify-center rounded-full bg-surface text-primary">
              <Icon name="receipt" />
            </span>
            <span className="min-w-0 text-sm">
              <span className="block text-xs text-muted-foreground">Latest</span>
              <span className="block truncate font-semibold">
                {latest.description} · {formatMoney(latest.amountCents)}
              </span>
            </span>
          </span>
        ) : (
          <span aria-hidden="true" className="flex items-center gap-3">
            <span className="size-9 rounded-full bg-border/70" />
            <span className="h-2.5 w-24 rounded-full bg-border/70" />
          </span>
        )}
        <span aria-hidden="true" className={actionPill}>
          Go to Budget
          <Icon name="arrowRight" className="size-3.5" />
        </span>
      </span>
    </>
  )
}

function PhotoSummary({ tripId }: { tripId: string }) {
  const media = useTripMedia(tripId)
  const items = media.data ?? []
  const videos = items.filter(isVideo).length
  const photos = items.length - videos
  const thumbs = items.filter((item) => !isVideo(item) && item.viewUrl).slice(0, 6)

  let text: string
  if (media.isPending) text = 'Checking gallery…'
  else if (items.length === 0) text = 'No photos yet.'
  else if (videos === 0) text = photos === 1 ? '1 photo shared.' : `${photos} photos shared.`
  else if (photos === 0) text = videos === 1 ? '1 video shared.' : `${videos} videos shared.`
  else text = `${photos} ${photos === 1 ? 'photo' : 'photos'}, ${videos} ${videos === 1 ? 'video' : 'videos'}.`

  return (
    <span className="mt-auto flex items-end justify-between gap-4">
      <span className="flex flex-col gap-3">
        <span className="text-sm text-muted-foreground">{text}</span>
        <span aria-hidden="true" className={textAction}>
          {items.length === 0 ? 'Upload photos' : 'View photos'}
          <Icon name="arrowRight" className="size-3.5" />
        </span>
      </span>
      <span aria-hidden="true" className="grid w-32 shrink-0 grid-cols-3 gap-1 sm:w-36">
        {Array.from({ length: 6 }, (_, i) =>
          thumbs[i] ? (
            // eslint-disable-next-line @next/next/no-img-element
            <img key={thumbs[i].objectKey} src={thumbs[i].viewUrl} alt="" className="aspect-square w-full rounded-md object-cover" />
          ) : (
            <span key={i} className="aspect-square rounded-md bg-muted" />
          ),
        )}
      </span>
    </span>
  )
}

// Shares the events query with the Calendar tab, so adding an event there updates this card straight away.
function CalendarSummary({ tripId }: { tripId: string }) {
  const events = useEvents(tripId)
  const [now] = useState(() => Date.now())

  const action = (
    <span aria-hidden="true" className={`${textAction} mt-auto`}>
      View calendar
      <Icon name="arrowRight" className="size-3.5" />
    </span>
  )

  if (events.isPending) return <><span className="text-sm text-muted-foreground">Checking plans…</span>{action}</>
  if (events.isError) return <><span className="text-sm text-muted-foreground">Open to see your plans.</span>{action}</>

  const items = events.data?.content ?? []
  const count = events.data?.totalElements ?? items.length
  if (count === 0) return <><span className="text-sm text-muted-foreground">Nothing planned yet.</span>{action}</>

  const next = items.find((event) => Date.parse(event.endAt) >= now)
  return (
    <>
      <span className="text-sm text-muted-foreground">{count === 1 ? '1 event planned.' : `${count} events planned.`}</span>
      {next && (
        <span className="line-clamp-2 w-fit rounded-lg bg-primary-soft px-2.5 py-1 text-sm font-semibold wrap-break-word text-primary">
          Next: {next.title}
        </span>
      )}
      {action}
    </>
  )
}

function SectionCard({
  href,
  number,
  title,
  icon,
  children,
}: {
  href: string
  number: string
  title: string
  icon: IconName
  children: ReactNode
}) {
  return (
    <Link
      href={href}
      className={`${card} group flex min-h-44 flex-col gap-3 p-5 transition-all hover:-translate-y-0.5 hover:border-primary/30 hover:shadow-lg focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary sm:p-6`}
    >
      <span aria-hidden="true" className={kicker}>
        {number}
      </span>
      <span className="-mt-1 flex items-center gap-2.5">
        <Icon name={icon} className="size-6 text-foreground" />
        <span className="font-display text-2xl leading-tight font-bold tracking-tight">{title}</span>
      </span>
      {children}
    </Link>
  )
}
