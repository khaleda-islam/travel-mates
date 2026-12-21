import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { AxiosError, AxiosHeaders } from 'axios'
import { api } from '@/lib/api'
import type { Trip } from '@/components/trips/useTrips'
import { CalendarView } from './CalendarView'

jest.mock('@/lib/api', () => ({ api: { get: jest.fn(), post: jest.fn() } }))
jest.mock('next/navigation', () => ({ useParams: () => ({ tripId: 'trip-1' }) }))

const get = api.get as jest.Mock
const post = api.post as jest.Mock

// jsdom has no <dialog> modal support.
beforeAll(() => {
  HTMLDialogElement.prototype.showModal = function (this: HTMLDialogElement) {
    this.setAttribute('open', '')
  }
  HTMLDialogElement.prototype.close = function (this: HTMLDialogElement) {
    this.removeAttribute('open')
  }
})

const trip: Trip = { id: 'trip-1', name: 'Cabin', destination: null, startDate: '2026-08-01', endDate: '2026-08-04', createdAt: '' }

const event = (id: string, title: string, startAt: string, endAt: string, location: string | null = null) => ({
  id, tripId: 'trip-1', title, startAt, endAt, location, notes: null, createdBy: 'u1', createdAt: '',
})

function serve(events: ReturnType<typeof event>[] | Error, tripData: Trip = trip) {
  get.mockImplementation(async (url: string) => {
    if (url.endsWith('/events')) {
      if (events instanceof Error) throw events
      return { data: { content: events, totalElements: events.length } }
    }
    if (url.endsWith('/balances')) {
      return {
        data: {
          balances: [
            { memberId: 'm-ana', displayName: 'Ana', netBalanceCents: 0 },
            { memberId: 'm-ben', displayName: 'Ben', netBalanceCents: 0 },
          ],
        },
      }
    }
    return { data: tripData }
  })
}

function renderCalendar() {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } })}>
      <CalendarView />
    </QueryClientProvider>,
  )
}

function badRequest(message: string) {
  return new AxiosError('Bad Request', '400', undefined, undefined, {
    status: 400, statusText: 'Bad Request', headers: {}, config: { headers: new AxiosHeaders() },
    data: { status: 400, message },
  })
}

async function openForm() {
  await userEvent.click(await screen.findByRole('button', { name: 'Add event' }))
  return screen.getByRole('dialog', { hidden: true })
}

function fill(dialog: HTMLElement, values: { title?: string; date?: string; start?: string; end?: string; location?: string }) {
  const q = within(dialog)
  if (values.title !== undefined) fireEvent.change(q.getByLabelText('Title'), { target: { value: values.title } })
  if (values.date !== undefined) fireEvent.change(q.getByLabelText('Date'), { target: { value: values.date } })
  if (values.start !== undefined) fireEvent.change(q.getByLabelText('Start time'), { target: { value: values.start } })
  if (values.end !== undefined) fireEvent.change(q.getByLabelText('End time'), { target: { value: values.end } })
  if (values.location !== undefined) fireEvent.change(q.getByLabelText(/Location/), { target: { value: values.location } })
}

const submit = (dialog: HTMLElement) => userEvent.click(within(dialog).getByRole('button', { name: 'Add event' }))

beforeEach(() => {
  get.mockReset()
  post.mockReset()
})

describe('CalendarView (US-013)', () => {
  it('lists events by day in chronological order, in Eastern time (AC 3)', async () => {
    serve([
      event('1', 'Hike', '2026-08-02T14:00:00Z', '2026-08-02T16:00:00Z', 'Trailhead'),
      event('2', 'Dinner', '2026-08-02T23:00:00Z', '2026-08-03T01:00:00Z', 'Old Port'),
      event('3', 'Brunch', '2026-08-03T15:00:00Z', '2026-08-03T16:00:00Z'),
    ])
    renderCalendar()

    expect(await screen.findByRole('heading', { name: 'Sunday, Aug 2' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Monday, Aug 3' })).toBeInTheDocument()
    const titles = screen.getAllByRole('listitem').map((li) => within(li).getByText(/Hike|Dinner|Brunch/).textContent)
    expect(titles).toEqual(['Hike', 'Dinner', 'Brunch'])
    expect(screen.getByText('7:00 PM – 9:00 PM')).toBeInTheDocument()
    expect(screen.getByText('Old Port')).toBeInTheDocument()
  })

  it('shows a friendly empty state', async () => {
    serve([])
    renderCalendar()

    expect(await screen.findByText('Nothing planned yet.')).toBeInTheDocument()
  })

  it('adds an event with title, date, times and location, sending Eastern times as instants (AC 1)', async () => {
    serve([])
    post.mockResolvedValue({ data: {} })
    renderCalendar()
    const dialog = await openForm()

    fill(dialog, { title: ' Dinner ', date: '2026-08-02', start: '19:00', end: '21:00', location: 'Old Port' })
    await submit(dialog)

    await waitFor(() =>
      expect(post).toHaveBeenCalledWith('/trips/trip-1/events', {
        title: 'Dinner',
        startAt: '2026-08-02T23:00:00.000Z',
        endAt: '2026-08-03T01:00:00.000Z',
        location: 'Old Port',
      }),
    )
  })

  it('leaves the location out when it is blank (it is optional)', async () => {
    serve([])
    post.mockResolvedValue({ data: {} })
    renderCalendar()
    const dialog = await openForm()

    fill(dialog, { title: 'Walk', date: '2026-08-02', start: '09:00', end: '10:00' })
    await submit(dialog)

    await waitFor(() => expect(post).toHaveBeenCalled())
    expect(post.mock.calls[0][1]).not.toHaveProperty('location')
  })

  it('requires a title, a date and both times, without calling the server', async () => {
    serve([])
    renderCalendar()
    const dialog = await openForm()
    fill(dialog, { date: '' })
    await submit(dialog)

    expect(within(dialog).getByLabelText('Title')).toHaveAccessibleDescription('Give the event a title.')
    expect(within(dialog).getByLabelText('Date')).toHaveAccessibleDescription('Pick the day of the event.')
    expect(within(dialog).getByLabelText('Start time')).toHaveAccessibleDescription('Add a start time.')
    expect(within(dialog).getByLabelText('End time')).toHaveAccessibleDescription('Add an end time.')
    expect(post).not.toHaveBeenCalled()
  })

  it('rejects an end time that is not after the start time', async () => {
    serve([])
    renderCalendar()
    const dialog = await openForm()
    fill(dialog, { title: 'A', date: '2026-08-02', start: '21:00', end: '19:00' })
    await submit(dialog)

    expect(within(dialog).getByLabelText('End time')).toHaveAccessibleDescription('The event must end after it starts.')
    expect(post).not.toHaveBeenCalled()
  })

  it('rejects a date outside the trip dates (AC 2)', async () => {
    serve([])
    renderCalendar()
    const dialog = await openForm()
    fill(dialog, { title: 'A', date: '2026-08-09', start: '09:00', end: '10:00' })
    await submit(dialog)

    expect(within(dialog).getByLabelText('Date')).toHaveAccessibleDescription(/within the trip/)
    expect(post).not.toHaveBeenCalled()
  })

  it('accepts any date when the trip has no dates', async () => {
    serve([], { ...trip, startDate: null, endDate: null })
    post.mockResolvedValue({ data: {} })
    renderCalendar()
    const dialog = await openForm()
    fill(dialog, { title: 'A', date: '2030-01-05', start: '09:00', end: '10:00' })
    await submit(dialog)

    await waitFor(() => expect(post).toHaveBeenCalled())
  })

  it('keeps what was typed and shows the server message when the server rejects the event', async () => {
    serve([])
    post.mockRejectedValue(badRequest('This event falls outside the trip dates (2026-08-01 to 2026-08-04). Pick a day within the trip.'))
    renderCalendar()
    const dialog = await openForm()
    fill(dialog, { title: 'Dinner', date: '2026-08-02', start: '19:00', end: '21:00' })
    await submit(dialog)

    expect(await within(dialog).findByRole('alert')).toHaveTextContent('outside the trip dates')
    expect(within(dialog).getByLabelText('Title')).toHaveValue('Dinner')
  })

  it('offers a retry when the calendar cannot load', async () => {
    serve(new AxiosError('offline'))
    renderCalendar()

    // A connection problem is retried once after a short delay before the message appears.
    expect(await screen.findByRole('alert', {}, { timeout: 4000 })).toHaveTextContent("We couldn't load the calendar.")
    expect(screen.getByRole('button', { name: 'Try again' })).toBeInTheDocument()
  })

  it('tells a non-member in plain language (403)', async () => {
    serve(new AxiosError('no', '403', undefined, undefined, {
      status: 403, statusText: 'Forbidden', headers: {}, config: { headers: new AxiosHeaders() }, data: {},
    }))
    renderCalendar()

    expect(await screen.findByRole('alert')).toHaveTextContent('Only members of this trip can see its calendar.')
  })
})

describe('Add event with a shared cost (US-014)', () => {
  async function openCostForm() {
    const dialog = await openForm()
    fill(dialog, { title: ' Dinner ', date: '2026-08-02', start: '19:00', end: '21:00', location: 'Old Port' })
    await userEvent.click(within(dialog).getByRole('checkbox', { name: 'Log cost to budget' }))
    return dialog
  }

  it('hides the cost fields until "Log cost to budget" is turned on (AC 1-2)', async () => {
    serve([])
    renderCalendar()
    const dialog = await openForm()

    expect(within(dialog).queryByLabelText(/Total cost/)).not.toBeInTheDocument()
    await userEvent.click(within(dialog).getByRole('checkbox', { name: 'Log cost to budget' }))

    expect(within(dialog).getByLabelText(/Total cost/)).toBeInTheDocument()
    expect(await within(dialog).findByRole('option', { name: 'Ben' })).toBeInTheDocument()
    expect(within(dialog).getByText('Split equally between all 2 members.')).toBeInTheDocument()
  })

  it('saves the event and its cost in one request, in whole cents (AC 3)', async () => {
    serve([])
    post.mockResolvedValue({ data: { event: {}, expense: {} } })
    renderCalendar()
    const dialog = await openCostForm()

    fireEvent.change(within(dialog).getByLabelText(/Total cost/), { target: { value: '45.5' } })
    await within(dialog).findByRole('option', { name: 'Ben' })
    await userEvent.selectOptions(within(dialog).getByLabelText('Paid by'), 'm-ben')
    await submit(dialog)

    await waitFor(() => expect(post).toHaveBeenCalledTimes(1))
    const [url, body] = post.mock.calls[0]
    expect(url).toBe('/trips/trip-1/events-with-expense')
    expect(body).toMatchObject({
      title: 'Dinner',
      startAt: '2026-08-02T23:00:00.000Z',
      endAt: '2026-08-03T01:00:00.000Z',
      location: 'Old Port',
      description: 'Dinner',
      amountCents: 4550,
      expenseDate: '2026-08-02',
      payerMemberId: 'm-ben',
    })
    expect(typeof body.idempotencyKey).toBe('string')
    expect(body.idempotencyKey.length).toBeGreaterThan(0)
  })

  it('reuses the same request id when retrying, so the cost is never saved twice', async () => {
    serve([])
    post.mockRejectedValueOnce(new AxiosError('offline')).mockResolvedValueOnce({ data: { event: null, expense: {} } })
    renderCalendar()
    const dialog = await openCostForm()
    fireEvent.change(within(dialog).getByLabelText(/Total cost/), { target: { value: '20' } })
    await within(dialog).findByRole('option', { name: 'Ana' })
    await userEvent.selectOptions(within(dialog).getByLabelText('Paid by'), 'm-ana')

    await submit(dialog)
    expect(await within(dialog).findByRole('alert')).toHaveTextContent("We couldn't reach Travel Mates")
    await submit(dialog)

    await waitFor(() => expect(post).toHaveBeenCalledTimes(2))
    expect(post.mock.calls[1][1].idempotencyKey).toBe(post.mock.calls[0][1].idempotencyKey)
  })

  it('requires a valid cost and a payer, without calling the server', async () => {
    serve([])
    renderCalendar()
    const dialog = await openCostForm()

    await submit(dialog)
    expect(within(dialog).getByLabelText(/Total cost/)).toHaveAccessibleDescription('Enter the total cost.')
    expect(within(dialog).getByLabelText('Paid by')).toHaveAccessibleDescription('Pick who paid.')

    fireEvent.change(within(dialog).getByLabelText(/Total cost/), { target: { value: '12.345' } })
    await submit(dialog)
    expect(within(dialog).getByLabelText(/Total cost/)).toHaveAccessibleDescription(/like 45 or 45.50/)

    fireEvent.change(within(dialog).getByLabelText(/Total cost/), { target: { value: '0' } })
    await submit(dialog)
    expect(within(dialog).getByLabelText(/Total cost/)).toHaveAccessibleDescription('The cost must be more than $0.')
    expect(post).not.toHaveBeenCalled()
  })

  it('still adds a plain event when the toggle is off', async () => {
    serve([])
    post.mockResolvedValue({ data: {} })
    renderCalendar()
    const dialog = await openForm()
    fill(dialog, { title: 'Walk', date: '2026-08-02', start: '09:00', end: '10:00' })
    await submit(dialog)

    await waitFor(() => expect(post).toHaveBeenCalledWith('/trips/trip-1/events', expect.any(Object)))
  })
})

describe('Daily agenda (US-015)', () => {
  const plans = () => [
    event('1', 'Hike', '2026-08-02T14:00:00Z', '2026-08-02T16:00:00Z', 'Trailhead'),
    event('2', 'Dinner', '2026-08-02T23:00:00Z', '2026-08-03T01:00:00Z', 'Old Port'),
    event('3', 'Brunch', '2026-08-03T15:00:00Z', '2026-08-03T16:00:00Z', 'Cafe'),
  ]

  afterEach(() => jest.restoreAllMocks())

  it('shows every trip day in order, and says when a day has nothing planned (AC 1, AC 3)', async () => {
    serve(plans())
    renderCalendar()

    const headings = (await screen.findAllByRole('heading', { level: 2 })).map((h) => h.textContent)
    expect(headings).toEqual(['Saturday, Aug 1', 'Sunday, Aug 2', 'Monday, Aug 3', 'Tuesday, Aug 4'])
    const saturday = screen.getByRole('region', { name: 'Saturday, Aug 1' })
    expect(within(saturday).getByText('No scheduled activities')).toBeInTheDocument()
    expect(within(screen.getByRole('region', { name: 'Sunday, Aug 2' })).getAllByRole('listitem')).toHaveLength(2)
  })

  it('shows one day at a time from the day picker, and all days again', async () => {
    serve(plans())
    renderCalendar()
    const picker = await screen.findByRole('group', { name: 'Choose a day' })

    await userEvent.click(within(picker).getByRole('button', { name: 'Mon, Aug 3' }))
    expect(within(picker).getByRole('button', { name: 'Mon, Aug 3' })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getAllByRole('heading', { level: 2 }).map((h) => h.textContent)).toEqual(['Monday, Aug 3'])
    expect(screen.getByText('Brunch')).toBeInTheDocument()
    expect(screen.queryByText('Hike')).not.toBeInTheDocument()

    await userEvent.click(within(picker).getByRole('button', { name: 'All days' }))
    expect(screen.getAllByRole('heading', { level: 2 })).toHaveLength(4)
  })

  it('opens on today while the trip is happening', async () => {
    jest.spyOn(Date, 'now').mockReturnValue(Date.parse('2026-08-03T16:00:00Z'))
    serve(plans())
    renderCalendar()

    const today = await screen.findByRole('button', { name: 'Today · Mon, Aug 3' })
    expect(today).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getAllByRole('heading', { level: 2 }).map((h) => h.textContent)).toEqual(['Monday, Aug 3'])
  })

  it('searches plans by title or place', async () => {
    serve(plans())
    renderCalendar()
    const search = await screen.findByRole('searchbox', { name: /Search plans/ })

    await userEvent.type(search, 'old port')
    expect(screen.getByText('Dinner')).toBeInTheDocument()
    expect(screen.queryByText('Hike')).not.toBeInTheDocument()
    expect(screen.getAllByRole('heading', { level: 2 }).map((h) => h.textContent)).toEqual(['Sunday, Aug 2'])

    await userEvent.clear(search)
    await userEvent.type(search, 'karaoke')
    expect(screen.getByRole('status')).toHaveTextContent('No plans match “karaoke”.')
  })

  it('still lists plans that fall outside the trip dates', async () => {
    serve([event('9', 'Airport pickup', '2026-07-31T20:00:00Z', '2026-07-31T21:00:00Z')])
    renderCalendar()

    expect(await screen.findByRole('heading', { name: 'Friday, Jul 31' })).toBeInTheDocument()
    expect(screen.getByText('Airport pickup')).toBeInTheDocument()
  })
})

