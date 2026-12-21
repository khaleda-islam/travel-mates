'use client'

import { useMemo, useState } from 'react'
import { useParams } from 'next/navigation'
import { Button } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { card, noticeClass } from '@/components/ui/styles'
import { useTrip } from '@/components/trips/useTrips'
import { AddEventModal } from './AddEventModal'
import { TextField } from '@/components/ui/TextField'
import { easternDayKey, formatDayChip, formatDayHeading, formatEasternTime, todayDayKey, tripDayKeys } from './calendarTime'
import { eventLoadProblem, useEvents, type CalendarEvent } from './useCalendar'

type Day = { key: string; events: CalendarEvent[] }

// US-015 AC 1: one entry per trip day, in order, plus any day that has plans outside the trip dates.
// Events arrive in chronological order, so each day's events stay in order too.
function buildAgenda(events: CalendarEvent[], tripDays: string[]): Day[] {
  const byKey = new Map<string, CalendarEvent[]>(tripDays.map((key) => [key, []]))
  for (const event of events) {
    const key = easternDayKey(event.startAt)
    const list = byKey.get(key)
    if (list) list.push(event)
    else byKey.set(key, [event])
  }
  return [...byKey.entries()].sort(([a], [b]) => a.localeCompare(b)).map(([key, list]) => ({ key, events: list }))
}

function matches(event: CalendarEvent, query: string) {
  const q = query.trim().toLowerCase()
  if (!q) return true
  return event.title.toLowerCase().includes(q) || (event.location ?? '').toLowerCase().includes(q)
}

// US-013: the shared trip calendar. Every active member sees the same events, earliest first.
export function CalendarView() {
  const { tripId } = useParams<{ tripId: string }>()
  const { data: trip } = useTrip(tripId)
  const events = useEvents(tripId)
  const [adding, setAdding] = useState(false)
  const [query, setQuery] = useState('')
  // null = "All days". While the trip is on, open on today so attendees see where to be now.
  const [pickedDay, setPickedDay] = useState<string | null | undefined>(undefined)

  const agenda = useMemo(
    () => (events.data ? buildAgenda(events.data.content, tripDayKeys(trip?.startDate ?? null, trip?.endDate ?? null)) : []),
    [events.data, trip?.startDate, trip?.endDate],
  )
  const today = todayDayKey()
  const selectedDay = pickedDay === undefined ? (agenda.some((d) => d.key === today) ? today : null) : pickedDay
  const searching = query.trim().length > 0
  const days = agenda
    .filter((day) => selectedDay === null || day.key === selectedDay)
    .map((day) => ({ ...day, events: day.events.filter((event) => matches(event, query)) }))
    // While searching, days with no matches are noise; otherwise empty days stay to show they are free.
    .filter((day) => !searching || day.events.length > 0)
  const hasEvents = (events.data?.content.length ?? 0) > 0
  const chips: { key: string | null; label: string }[] = [
    { key: null, label: 'All days' },
    ...agenda.map((d) => ({ key: d.key, label: d.key === today ? `Today · ${formatDayChip(d.key)}` : formatDayChip(d.key) })),
  ]
  const hiddenCount = events.data ? events.data.totalElements - events.data.content.length : 0

  return (
    <main className="flex flex-col gap-6 px-5 pt-2 pb-10 sm:px-8">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div className="space-y-1">
          <h1 className="font-display text-4xl leading-none font-bold tracking-tight">Calendar</h1>
          <p className="text-sm text-muted-foreground">Times are in Eastern time.</p>
        </div>

        <Button type="button" variant="dark" onClick={() => setAdding(true)} className="shrink-0 self-start sm:self-auto">
          <Icon name="plus" />
          Add event
        </Button>
      </div>

      {events.isPending ? (
        <div role="status" aria-busy="true" className={`${card} p-5 text-sm text-muted-foreground`}>
          Loading your plans…
        </div>
      ) : events.isError ? (
        <div role="alert" className={`${card} flex flex-col items-start gap-3 p-5`}>
          <p className="font-semibold">
            {eventLoadProblem(events.error) === 'forbidden'
              ? 'Only members of this trip can see its calendar.'
              : "We couldn't load the calendar."}
          </p>
          <Button variant="secondary" onClick={() => events.refetch()}>
            <Icon name="refresh" />
            Try again
          </Button>
        </div>
      ) : !hasEvents ? (
        <div className={`${card} flex flex-col items-start gap-3 border-dashed p-6 sm:p-8`}>
          <span className="flex size-12 items-center justify-center rounded-xl bg-primary-soft text-primary">
            <Icon name="calendar" className="size-6" />
          </span>
          <div className="space-y-1">
            <p className="font-display text-2xl font-bold tracking-tight">Nothing planned yet.</p>
            <p className="text-muted-foreground">Add the first activity or reservation so everyone can see it.</p>
          </div>
          <Button type="button" variant="secondary" onClick={() => setAdding(true)}>
            Add first event
          </Button>
        </div>
      ) : (
        <div className="grid items-start gap-6 lg:grid-cols-[18rem_minmax(0,1fr)]">
          {/* US-015: pick one day (handy on phones) and search the plans. */}
          <div className="flex min-w-0 flex-col gap-4 lg:sticky lg:top-24">
            <TextField
              label="Search plans"
              icon="search"
              type="search"
              autoComplete="off"
              placeholder="Title or place"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
            />
            <div
              role="group"
              aria-label="Choose a day"
              className="-mx-5 flex gap-2 overflow-x-auto px-5 pb-1 sm:-mx-8 sm:px-8 lg:mx-0 lg:flex-wrap lg:overflow-visible lg:px-0"
            >
              {chips.map((chip) => {
                const active = selectedDay === chip.key
                return (
                  <button
                    key={chip.key ?? 'all'}
                    type="button"
                    aria-pressed={active}
                    onClick={() => setPickedDay(chip.key)}
                    className={`min-h-11 shrink-0 rounded-full border px-4 text-sm font-medium whitespace-nowrap transition-colors outline-none focus-visible:ring-2 focus-visible:ring-primary ${
                      active
                        ? 'border-foreground bg-foreground text-primary-foreground'
                        : 'border-border bg-surface text-foreground hover:border-input'
                    }`}
                  >
                    {chip.label}
                  </button>
                )
              })}
            </div>
          </div>

          <div className={`${card} flex min-w-0 flex-col gap-7 p-5 sm:p-6`}>
            {days.length === 0 && (
              <p role="status" className={noticeClass('info')}>
                {searching ? `No plans match “${query.trim()}”.` : 'No scheduled activities'}
              </p>
            )}

            {days.map((day) => (
              <section key={day.key} aria-labelledby={`day-${day.key}`} className="flex flex-col gap-3">
                <h2 id={`day-${day.key}`} className="font-display text-xl leading-tight font-bold tracking-tight sm:text-2xl">
                  {formatDayHeading(day.key)}
                </h2>

                {day.events.length === 0 ? (
                  <div className="relative ml-1 border-l-2 border-dashed border-border pl-5">
                    <span aria-hidden="true" className="absolute top-4 -left-[5px] size-2 rounded-full bg-input" />
                    <p className="flex items-center gap-2 rounded-xl border border-border bg-muted/60 px-4 py-3 text-sm text-muted-foreground">
                      <Icon name="calendar" />
                      No scheduled activities
                    </p>
                  </div>
                ) : (
                  /* Itinerary timeline rail */
                  <ul className="relative ml-1 flex flex-col gap-3 border-l-2 border-border pl-5">
                    {day.events.map((event) => (
                      <li
                        key={event.id}
                        className="group relative flex flex-col gap-1.5 rounded-xl border border-border bg-surface px-4 py-3.5 shadow-xs transition-colors hover:border-primary/40"
                      >
                        {/* Timeline node dot */}
                        <span aria-hidden="true" className="absolute top-5 -left-[26px] size-2.5 rounded-full bg-foreground ring-4 ring-surface" />

                        {/* Time pill */}
                        <span className="inline-flex w-fit items-center rounded-md bg-primary-soft px-2 py-0.5 font-mono text-[11px] font-medium uppercase tracking-wider text-primary">
                          {formatEasternTime(event.startAt)} – {formatEasternTime(event.endAt)}
                        </span>

                        <span className="text-base leading-snug font-semibold wrap-break-word">{event.title}</span>

                        {event.location && (
                          <span className="flex items-center gap-1.5 text-sm text-muted-foreground wrap-break-word">
                            <Icon name="pin" className="size-4 text-danger" />
                            {event.location}
                          </span>
                        )}
                      </li>
                    ))}
                  </ul>
                )}
              </section>
            ))}

            {hiddenCount > 0 && (
              <p role="status" className={noticeClass('info', 'text-center')}>
                Showing the first {events.data?.content.length} events.
              </p>
            )}
          </div>
        </div>
      )}

      {/* Mounted only once the trip is known so the date limits are right from the first open. */}
      {trip && (
        <AddEventModal
          key={adding ? 'open' : 'closed'}
          open={adding}
          onClose={() => setAdding(false)}
          tripId={tripId}
          trip={{ startDate: trip.startDate, endDate: trip.endDate }}
        />
      )}
    </main>
  )
}