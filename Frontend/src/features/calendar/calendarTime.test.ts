import { easternDayKey, easternToInstant, formatDayChip, formatDayHeading, formatEasternTime, tripDayKeys } from './calendarTime'

describe('Eastern time helpers (US-013)', () => {
  it('converts summer wall time (EDT, UTC-4) to the right instant', () => {
    expect(easternToInstant('2026-08-02', '19:00').toISOString()).toBe('2026-08-02T23:00:00.000Z')
  })

  it('converts winter wall time (EST, UTC-5) to the right instant', () => {
    expect(easternToInstant('2026-01-10', '19:00').toISOString()).toBe('2026-01-11T00:00:00.000Z')
  })

  it('handles the day daylight saving starts and ends', () => {
    // Spring forward 2026-03-08 02:00 -> 03:00; 12:00 that day is already EDT.
    expect(easternToInstant('2026-03-08', '12:00').toISOString()).toBe('2026-03-08T16:00:00.000Z')
    // Fall back 2026-11-01; 12:00 that day is EST.
    expect(easternToInstant('2026-11-01', '12:00').toISOString()).toBe('2026-11-01T17:00:00.000Z')
  })

  it('groups by the Eastern day, not the UTC day', () => {
    // 2026-08-03T01:00Z is still the evening of Aug 2 in Toronto.
    expect(easternDayKey('2026-08-03T01:00:00Z')).toBe('2026-08-02')
    expect(easternDayKey('2026-08-02T04:00:00Z')).toBe('2026-08-02')
    expect(easternDayKey('2026-08-02T03:59:00Z')).toBe('2026-08-01')
  })

  it('shows times in Eastern time whatever the device zone', () => {
    expect(formatEasternTime('2026-08-02T23:00:00Z')).toBe('7:00 PM')
  })

  it('formats a day heading without shifting the date', () => {
    expect(formatDayHeading('2026-08-02')).toBe('Sunday, Aug 2')
  })

  it('round-trips: an entered time displays as entered', () => {
    const instant = easternToInstant('2026-08-02', '09:30').toISOString()
    expect(easternDayKey(instant)).toBe('2026-08-02')
    expect(formatEasternTime(instant)).toBe('9:30 AM')
  })
})

describe('tripDayKeys (US-015)', () => {
  it('lists every day of the trip, across month ends', () => {
    expect(tripDayKeys('2026-07-30', '2026-08-02')).toEqual(['2026-07-30', '2026-07-31', '2026-08-01', '2026-08-02'])
  })

  it('returns no days when dates are missing, reversed or the trip is very long', () => {
    expect(tripDayKeys(null, '2026-08-02')).toEqual([])
    expect(tripDayKeys('2026-08-05', '2026-08-02')).toEqual([])
    expect(tripDayKeys('2026-01-01', '2026-12-31')).toEqual([])
  })

  it('formats a compact chip label', () => {
    expect(formatDayChip('2026-08-02')).toBe('Sun, Aug 2')
  })
})

