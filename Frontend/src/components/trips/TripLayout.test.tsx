import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { AxiosError, AxiosHeaders } from 'axios'
import { api } from '@/lib/api'
import { TripLayout } from './TripLayout'

jest.mock('@/lib/api', () => ({ api: { get: jest.fn(), post: jest.fn() } }))

let pathname = '/trips/trip-1'
jest.mock('next/navigation', () => ({
  useParams: () => ({ tripId: 'trip-1' }),
  usePathname: () => pathname,
}))

const get = api.get as jest.Mock

const trip = {
  id: 'trip-1',
  name: 'Barcelona girls trip',
  destination: 'Barcelona',
  startDate: '2026-06-12',
  endDate: '2026-06-19',
  createdAt: '2026-05-01T00:00:00Z',
}

function httpError(status: number) {
  return new AxiosError('Request failed', String(status), undefined, undefined, {
    status,
    statusText: '',
    headers: {},
    config: { headers: new AxiosHeaders() },
    data: { status },
  })
}

function renderLayout() {
  const client = new QueryClient({ defaultOptions: { queries: { retryDelay: 0 } } })
  render(
    <QueryClientProvider client={client}>
      <TripLayout>
        <p>Section content</p>
      </TripLayout>
    </QueryClientProvider>,
  )
}

beforeEach(() => {
  get.mockReset()
  pathname = '/trips/trip-1'
})

describe('TripLayout', () => {
  it('shows the trip name, the section and the tab bar once the trip loads', async () => {
    get.mockResolvedValue({ data: trip })
    renderLayout()

    expect(await screen.findByText('Section content')).toBeInTheDocument()
    expect(get).toHaveBeenCalledWith('/trips/trip-1')
    await screen.findByText('Barcelona girls trip')
    const crumbs = screen.getByRole('navigation', { name: 'Breadcrumb' })
    expect(within(crumbs).getByText('Barcelona girls trip')).toHaveAttribute('aria-current', 'page')

    const nav = screen.getByRole('navigation', { name: 'Trip sections' })
    const links = within(nav).getAllByRole('link')
    expect(links.map((l) => l.getAttribute('href'))).toEqual([
      '/trips/trip-1',
      '/trips/trip-1/budget',
      '/trips/trip-1/calendar',
      '/trips/trip-1/photos',
    ])
    expect(within(nav).getByRole('link', { name: 'Home' })).toHaveAttribute('aria-current', 'page')
  })

  it('puts the section tabs above the page content, never below it', async () => {
    get.mockResolvedValue({ data: trip })
    renderLayout()

    const content = await screen.findByText('Section content')
    const nav = screen.getByRole('navigation', { name: 'Trip sections' })
    expect(nav.compareDocumentPosition(content) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
    expect(nav).toHaveClass('sticky', 'top-0')
    expect(nav).not.toHaveClass('bottom-0')
  })

  it('shows breadcrumbs back through the trip when on a section page', async () => {
    pathname = '/trips/trip-1/budget'
    get.mockResolvedValue({ data: trip })
    renderLayout()

    await screen.findByRole('link', { name: 'Barcelona girls trip' })
    const crumbs = screen.getByRole('navigation', { name: 'Breadcrumb' })
    expect(within(crumbs).getByRole('link', { name: 'Trips' })).toHaveAttribute('href', '/trips')
    expect(within(crumbs).getByRole('link', { name: 'Barcelona girls trip' })).toHaveAttribute('href', '/trips/trip-1')
    expect(within(crumbs).getByText('Budget')).toHaveAttribute('aria-current', 'page')
    expect(within(crumbs).queryByRole('link', { name: 'Budget' })).not.toBeInTheDocument()
  })

  it('marks the current tab on a section page', async () => {
    pathname = '/trips/trip-1/calendar'
    get.mockResolvedValue({ data: trip })
    renderLayout()

    const nav = await screen.findByRole('navigation', { name: 'Trip sections' })
    expect(within(nav).getByRole('link', { name: 'Calendar' })).toHaveAttribute('aria-current', 'page')
    expect(within(nav).getByRole('link', { name: 'Home' })).not.toHaveAttribute('aria-current')
  })

  it('shows the no-access screen and hides trip content for non-members (US-007 AC4)', async () => {
    get.mockRejectedValue(httpError(403))
    renderLayout()

    expect(await screen.findByRole('heading', { name: "You don't have access to this trip" })).toBeInTheDocument()
    expect(screen.queryByText('Section content')).not.toBeInTheDocument()
    expect(screen.queryByRole('navigation', { name: 'Trip sections' })).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Back to my trips' })).toHaveAttribute('href', '/trips')
    expect(get).toHaveBeenCalledTimes(1) // access answers are not retried
  })

  it('shows a not-found message for an invalid trip link', async () => {
    get.mockRejectedValue(httpError(400))
    renderLayout()

    expect(await screen.findByRole('heading', { name: "We can't find this trip" })).toBeInTheDocument()
  })

  it('offers a retry when the connection fails', async () => {
    get
      .mockRejectedValueOnce(new AxiosError('Network Error', 'ERR_NETWORK'))
      .mockRejectedValueOnce(new AxiosError('Network Error', 'ERR_NETWORK'))
      .mockResolvedValueOnce({ data: trip })
    renderLayout()

    expect(await screen.findByRole('alert')).toHaveTextContent("We couldn't open this trip.")
    await userEvent.click(screen.getByRole('button', { name: 'Try again' }))
    expect(await screen.findByText('Section content')).toBeInTheDocument()
  })
})
