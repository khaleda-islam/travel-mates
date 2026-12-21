import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { api } from '@/lib/api'
import TripsPage from '@/app/trips/page'

jest.mock('@/lib/api', () => ({ api: { get: jest.fn(), post: jest.fn() } }))
jest.mock('next/navigation', () => ({ useRouter: () => ({ push: jest.fn() }) }))

const get = api.get as jest.Mock

beforeAll(() => {
  HTMLDialogElement.prototype.showModal = function (this: HTMLDialogElement) {
    this.setAttribute('open', '')
  }
  HTMLDialogElement.prototype.close = function (this: HTMLDialogElement) {
    this.removeAttribute('open')
  }
})

beforeEach(() => get.mockReset())

function renderPage() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  render(
    <QueryClientProvider client={client}>
      <TripsPage />
    </QueryClientProvider>,
  )
}

const page = (content: unknown[]) => ({ data: { content, totalElements: content.length } })

describe('Trips page', () => {
  it("lists the user's trips from GET /trips", async () => {
    get.mockResolvedValue(
      page([
        { id: 'a', name: 'Cabin weekend', destination: null, startDate: '2026-08-02', endDate: '2026-08-04', createdAt: '' },
        { id: 'b', name: "Mom's 60th", destination: 'Lisbon', startDate: null, endDate: null, createdAt: '' },
      ]),
    )
    renderPage()

    const list = await screen.findByRole('list', { name: 'Your trips' })
    expect(within(list).getAllByRole('link')).toHaveLength(2)
    expect(get).toHaveBeenCalledWith('/trips')
  })

  it('invites the user to plan a first trip when there are none', async () => {
    get.mockResolvedValue(page([]))
    renderPage()
    expect(await screen.findByText('Plan your first trip')).toBeInTheDocument()
  })

  it('shows a retry option when trips fail to load', async () => {
    // useTrips retries once before showing the error.
    get
      .mockRejectedValueOnce(new Error('offline'))
      .mockRejectedValueOnce(new Error('offline'))
      .mockResolvedValueOnce(page([]))
    renderPage()

    expect(await screen.findByRole('alert', {}, { timeout: 3000 })).toHaveTextContent("We couldn't load your trips.")
    await userEvent.click(screen.getByRole('button', { name: 'Try again' }))
    expect(await screen.findByText('Plan your first trip')).toBeInTheDocument()
  })

  it('opens the Create Workspace modal from "New trip"', async () => {
    get.mockResolvedValue(page([]))
    renderPage()

    await userEvent.click(screen.getByRole('button', { name: 'New trip' }))
    expect(screen.getByRole('dialog', { name: 'New trip' })).toBeVisible()
  })

  it("uses each trip's newest photo as its cover", async () => {
    get.mockImplementation(async (url: string) => {
      if (url === '/trips/a/media') {
        return {
          data: [
            { objectKey: 'k1', fileName: 'old.jpg', contentType: 'image/jpeg', uploadedAt: '2026-08-01T10:00:00Z', viewUrl: 'https://files.example/old.jpg' },
            { objectKey: 'k2', fileName: 'new.jpg', contentType: 'image/jpeg', uploadedAt: '2026-08-03T10:00:00Z', viewUrl: 'https://files.example/new.jpg' },
            { objectKey: 'k3', fileName: 'clip.mp4', contentType: 'video/mp4', uploadedAt: '2026-08-04T10:00:00Z', viewUrl: 'https://files.example/clip.mp4' },
          ],
        }
      }
      if (url.endsWith('/media')) return { data: [] }
      return page([{ id: 'a', name: 'Cabin weekend', destination: null, startDate: null, endDate: null, createdAt: '' }])
    })
    renderPage()

    const link = await screen.findByRole('link', { name: /Cabin weekend/ })
    await waitFor(() => expect(link.querySelector('img')).toHaveAttribute('src', 'https://files.example/new.jpg'))
  })
})
