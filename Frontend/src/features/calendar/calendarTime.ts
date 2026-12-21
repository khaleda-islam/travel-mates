// US-013. The server decides which trip day an event falls on in Eastern time (CalendarEvent.TRIP_ZONE),
// so the screen shows and enters times in the same zone, whatever the viewer's device is set to.
export const TRIP_TIME_ZONE = 'America/Toronto'

// Offset of the trip zone from UTC at a given instant, in ms (negative for Toronto). Handles daylight saving.
function zoneOffsetMs(utcMs: number): number {
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone: TRIP_TIME_ZONE,
    hourCycle: 'h23',
    year: 'numeric',
    month: 'numeric',
    day: 'numeric',
    hour: 'numeric',
    minute: 'numeric',
    second: 'numeric',
  }).formatToParts(new Date(utcMs))
  const get = (type: string) => Number(parts.find((p) => p.type === type)?.value)
  const wallAsUtc = Date.UTC(get('year'), get('month') - 1, get('day'), get('hour'), get('minute'), get('second'))
  return wallAsUtc - Math.floor(utcMs / 1000) * 1000
}

// "2026-08-02" + "19:00" entered as Eastern wall-clock time -> the matching instant.
export function easternToInstant(date: string, time: string): Date {
  const [y, m, d] = date.split('-').map(Number)
  const [h, min] = time.split(':').map(Number)
  const wall = Date.UTC(y, m - 1, d, h, min)
  // Second pass settles the offset when the wall time is near a daylight-saving change.
  const first = wall - zoneOffsetMs(wall)
  return new Date(wall - zoneOffsetMs(first))
}

const dayKeyFormat = new Intl.DateTimeFormat('en-CA', {
  timeZone: TRIP_TIME_ZONE,
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
})

// Calendar day ("2026-08-02") of an instant in the trip zone; used to group events by day.
export function easternDayKey(iso: string): string {
  return dayKeyFormat.format(new Date(iso))
}

const timeFormat = new Intl.DateTimeFormat('en-US', {
  timeZone: TRIP_TIME_ZONE,
  hour: 'numeric',
  minute: '2-digit',
})

export function formatEasternTime(iso: string): string {
  return timeFormat.format(new Date(iso))
}

const dayHeadingFormat = new Intl.DateTimeFormat('en-US', {
  timeZone: 'UTC',
  weekday: 'long',
  month: 'short',
  day: 'numeric',
})

// "2026-08-02" -> "Sunday, Aug 2". The key is a plain date, so it is formatted in UTC to never shift a day.
export function formatDayHeading(dayKey: string): string {
  const [y, m, d] = dayKey.split('-').map(Number)
  return dayHeadingFormat.format(new Date(Date.UTC(y, m - 1, d)))
}

const dayChipFormat = new Intl.DateTimeFormat('en-US', { timeZone: 'UTC', weekday: 'short', month: 'short', day: 'numeric' })

// "2026-08-02" -> "Sun, Aug 2", for the compact day picker.
export function formatDayChip(dayKey: string): string {
  const [y, m, d] = dayKey.split('-').map(Number)
  return dayChipFormat.format(new Date(Date.UTC(y, m - 1, d)))
}

// Today's calendar day in the trip zone. Uses Date.now() so tests can pin the clock.
export function todayDayKey(): string {
  return easternDayKey(new Date(Date.now()).toISOString())
}

// Very long trips would make an unreadable picker; past this many days only days with plans are listed.
export const MAX_LISTED_TRIP_DAYS = 62

// Every day from start to end inclusive ("2026-08-01".."2026-08-04"), or [] when dates are missing or the trip is too long.
export function tripDayKeys(startDate: string | null, endDate: string | null): string[] {
  if (!startDate || !endDate || endDate < startDate) return []
  const keys: string[] = []
  const [y, m, d] = startDate.split('-').map(Number)
  for (let day = new Date(Date.UTC(y, m - 1, d)); ; day.setUTCDate(day.getUTCDate() + 1)) {
    const key = day.toISOString().slice(0, 10)
    if (key > endDate) break
    keys.push(key)
    if (keys.length > MAX_LISTED_TRIP_DAYS) return []
  }
  return keys
}
