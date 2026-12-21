import { render, screen, within } from '@testing-library/react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { api } from '@/lib/api'
import { TripWorkspace } from './TripWorkspace'

jest.mock('@/lib/api', () => ({ api: { get: jest.fn(), post: jest.fn() } }))
jest.mock('next/navigation', () => ({ useParams: () => ({ tripId: 'trip-1' }) }))

const get = api.get as jest.Mock

const baseTrip = {
  id: 'trip-1',
  name: 'Cabin weekend',
  destination: 'Lake Muskoka',
  startDate: '2026-08-02',
  endDate: '2026-08-04',
  createdAt: '',
}

// Answers the trip request and the events request separately, like the real API.
function serve(
  trip: object,
  events: { title: string; endAt: string }[] | Error = [],
  expenses: { id: string; description: string; amountCents: number }[] = [],
) {
  get.mockImplementation(async (url: string) => {
    if (url.endsWith('/events')) {
      if (events instanceof Error) throw events
      return { data: { content: events, totalElements: events.length } }
    }
    // GET /expenses is a Spring page with amounts in cents.
    if (url.endsWith('/expenses')) return { data: { content: expenses, totalElements: expenses.length, totalPages: 1 } }
    if (url.endsWith('/media')) return { data: [] }
    return { data: trip }
  })
}

function renderWorkspaceWithUnmount() {
  return render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <TripWorkspace />
    </QueryClientProvider>,
  )
}

function renderWorkspace() {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <TripWorkspace />
    </QueryClientProvider>,
  )
}

beforeEach(() => get.mockReset())

describe('TripWorkspace', () => {
  it('shows the trip with links to Budget, Calendar and Photos (US-003 AC3)', async () => {
    serve(baseTrip)
    renderWorkspace()

    expect(await screen.findByRole('heading', { level: 1, name: 'Cabin weekend' })).toBeInTheDocument()
    expect(screen.getByText('Aug 2 – 4')).toBeInTheDocument()
    expect(screen.getByText('Lake Muskoka')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /Budget/ })).toHaveAttribute('href', '/trips/trip-1/budget')
    expect(screen.getByRole('link', { name: /Calendar/ })).toHaveAttribute('href', '/trips/trip-1/calendar')
    expect(screen.getByRole('link', { name: /Photos/ })).toHaveAttribute('href', '/trips/trip-1/photos')
  })

  it('shows Edit trip details to the organizer only', async () => {
    serve({ ...baseTrip, role: 'ORGANIZER' })
    const { unmount } = renderWorkspaceWithUnmount()
    expect(await screen.findByRole('button', { name: 'Edit trip details' })).toBeInTheDocument()
    unmount()

    serve({ ...baseTrip, role: 'MEMBER' })
    renderWorkspace()
    await screen.findByRole('heading', { level: 1, name: 'Cabin weekend' })
    expect(screen.queryByRole('button', { name: 'Edit trip details' })).not.toBeInTheDocument()
  })

  it('says when dates have not been set', async () => {
    serve({ ...baseTrip, destination: null, startDate: null, endDate: null })
    renderWorkspace()

    expect(await screen.findByText('Dates not set yet')).toBeInTheDocument()
  })

  it('shows "Nothing planned yet." on the Calendar card when there are no events', async () => {
    serve(baseTrip, [])
    renderWorkspace()

    expect(await within(await calendarCard()).findByText('Nothing planned yet.')).toBeInTheDocument()
  })

  it('shows how many events are planned and the next one on the Calendar card (US-013)', async () => {
    const future = new Date(Date.now() + 2 * 24 * 60 * 60 * 1000).toISOString()
    serve(baseTrip, [
      { title: 'Old hike', endAt: '2020-01-01T10:00:00Z' },
      { title: 'Dinner at the harbour', endAt: future },
    ])
    renderWorkspace()

    const card = await calendarCard()
    expect(await within(card).findByText('2 events planned.')).toBeInTheDocument()
    expect(within(card).getByText('Next: Dinner at the harbour')).toBeInTheDocument()
    expect(within(card).queryByText('Nothing planned yet.')).not.toBeInTheDocument()
  })

  it('uses the singular for one event', async () => {
    serve(baseTrip, [{ title: 'Dinner', endAt: '2020-01-01T10:00:00Z' }])
    renderWorkspace()

    expect(await within(await calendarCard()).findByText('1 event planned.')).toBeInTheDocument()
  })

  it('does not claim nothing is planned when the events cannot be loaded', async () => {
    serve(baseTrip, new Error('offline'))
    renderWorkspace()

    expect(await within(await calendarCard()).findByText('Open to see your plans.')).toBeInTheDocument()
  })

  it('totals the paged expenses in cents on the Budget card', async () => {
    serve(baseTrip, [], [
      { id: 'e1', description: 'Groceries', amountCents: 1250 },
      { id: 'e2', description: 'Gas', amountCents: 1750 },
    ])
    renderWorkspace()

    const budget = await screen.findByRole('link', { name: /Budget/ })
    expect(await within(budget).findByText(/2 expenses logged/)).toBeInTheDocument()
    expect(within(budget).getByText('CA$30.00 total')).toBeInTheDocument()
    expect(within(budget).getByText(/Gas · CA\$17\.50/)).toBeInTheDocument()
  })

  it('says when there are no expenses yet', async () => {
    serve(baseTrip)
    renderWorkspace()

    const budget = await screen.findByRole('link', { name: /Budget/ })
    expect(await within(budget).findByText('No expenses yet. Add the first shared cost.')).toBeInTheDocument()
  })
})

async function calendarCard() {
  return await screen.findByRole('link', { name: /Calendar/ })
}
