import { render, screen } from '@testing-library/react'
import { formatTripDates, TripCard, tripTiming } from './TripCard'
import type { Trip } from './useTrips'

const trip: Trip = {
  id: 'trip-1',
  name: "Barcelona girls' trip",
  destination: 'Barcelona',
  startDate: '2026-06-12',
  endDate: '2026-06-19',
  createdAt: '2026-05-01T00:00:00Z',
}

describe('formatTripDates', () => {
  it('shortens ranges within one month', () => {
    expect(formatTripDates(trip)).toBe('Jun 12 – 19')
  })

  it('shows both months when the trip spans two', () => {
    expect(formatTripDates({ startDate: '2026-07-30', endDate: '2026-08-02' })).toBe('Jul 30 – Aug 2')
  })

  it('returns null when no dates are set', () => {
    expect(formatTripDates({ startDate: null, endDate: null })).toBeNull()
  })
})

describe('tripTiming', () => {
  const now = new Date(2026, 5, 1) // Jun 1, 2026, local time

  it('counts days until an upcoming trip', () => {
    expect(tripTiming(trip, now)).toBe('In 11 days')
  })

  it('marks a trip in progress', () => {
    expect(tripTiming(trip, new Date(2026, 5, 15))).toBe('Happening now')
  })

  it('marks a finished trip', () => {
    expect(tripTiming(trip, new Date(2026, 5, 20))).toBe('Past trip')
  })

  it('treats a trip without dates as planning', () => {
    expect(tripTiming({ startDate: null, endDate: null }, now)).toBe('Planning')
  })
})

describe('TripCard', () => {
  it('links to the trip workspace and shows its details', () => {
    render(<ul><TripCard trip={trip} index={0} /></ul>)
    const link = screen.getByRole('link', { name: /Barcelona girls' trip/ })
    expect(link).toHaveAttribute('href', '/trips/trip-1')
    expect(link).toHaveTextContent('Jun 12 – 19')
    expect(link).toHaveTextContent('Barcelona')
  })

  it('uses the planning wording when dates are missing', () => {
    render(<ul><TripCard trip={{ ...trip, startDate: null, endDate: null, destination: null }} index={1} /></ul>)
    const link = screen.getByRole('link')
    expect(link).toHaveTextContent('Dates not set yet')
    expect(link).toHaveTextContent('02 · Planning')
  })

  it('shows the cover photo when the trip has one, as decoration only', () => {
    const { container } = render(<ul><TripCard trip={trip} index={0} coverUrl="https://files.example/lake.jpg" /></ul>)
    const img = container.querySelector('img')
    expect(img).toHaveAttribute('src', 'https://files.example/lake.jpg')
    expect(img).toHaveAttribute('alt', '')
    expect(screen.getByRole('link', { name: /Barcelona girls' trip/ })).toBeInTheDocument()
  })

  it('falls back to the contour artwork without a cover photo', () => {
    const { container } = render(<ul><TripCard trip={trip} index={0} /></ul>)
    expect(container.querySelector('img')).toBeNull()
    expect(container.querySelector('.bg-topo')).not.toBeNull()
  })
})
