import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { AxiosError } from 'axios'
import { api } from '@/lib/api'
import { InvitePanel } from './InvitePanel'

jest.mock('@/lib/api', () => ({ api: { get: jest.fn(), post: jest.fn(), delete: jest.fn() } }))

const post = api.post as jest.Mock
const del = api.delete as jest.Mock

function renderPanel() {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { mutations: { retry: false } } })}>
      <InvitePanel tripId="trip-1" />
    </QueryClientProvider>,
  )
}

function httpError(status: number) {
  return new AxiosError('failed', undefined, undefined, undefined, { status } as never)
}

const link = { inviteUrl: 'http://localhost:3000/join/abc123', expiresAt: '2026-10-27T12:00:00Z' }

beforeEach(() => {
  post.mockReset()
  del.mockReset()
})

describe('InvitePanel (US-004)', () => {
  it('creates a link and shows it with its expiry (AC-006)', async () => {
    post.mockResolvedValue({ data: link })
    renderPanel()

    await userEvent.click(screen.getByRole('button', { name: 'Create invite link' }))

    expect(post).toHaveBeenCalledWith('/trips/trip-1/invites')
    expect(await screen.findByLabelText(/Invite link/)).toHaveValue(link.inviteUrl)
    expect(screen.getByText(/until Oct 27, 2026/)).toBeInTheDocument()
  })

  it('copies the link', async () => {
    post.mockResolvedValue({ data: link })
    const writeText = jest.fn().mockResolvedValue(undefined)
    Object.defineProperty(navigator, 'clipboard', { value: { writeText }, configurable: true })
    renderPanel()

    await userEvent.click(screen.getByRole('button', { name: 'Create invite link' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Copy link' }))

    expect(writeText).toHaveBeenCalledWith(link.inviteUrl)
    expect(await screen.findByText('Link copied.')).toBeInTheDocument()
  })

  it('shows the new link after regenerating (AC-007)', async () => {
    post
      .mockResolvedValueOnce({ data: link })
      .mockResolvedValueOnce({ data: { ...link, inviteUrl: 'http://localhost:3000/join/new999' } })
    renderPanel()

    await userEvent.click(screen.getByRole('button', { name: 'Create invite link' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Make a new link' }))

    await waitFor(() => expect(screen.getByLabelText(/Invite link/)).toHaveValue('http://localhost:3000/join/new999'))
  })

  it('revokes the link and says it no longer works (AC-007)', async () => {
    post.mockResolvedValue({ data: link })
    del.mockResolvedValue({})
    renderPanel()

    await userEvent.click(screen.getByRole('button', { name: 'Create invite link' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Stop sharing' }))

    expect(del).toHaveBeenCalledWith('/trips/trip-1/invites/active')
    expect(await screen.findByText(/Nobody can join with it anymore/)).toBeInTheDocument()
    expect(screen.queryByLabelText(/Invite link/)).not.toBeInTheDocument()
  })

  it('explains in plain language when a non-organizer tries (403)', async () => {
    post.mockRejectedValue(httpError(403))
    renderPanel()

    await userEvent.click(screen.getByRole('button', { name: 'Create invite link' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Only the trip organizer can manage the invite link.')
  })

  it('keeps the existing link when a refresh fails', async () => {
    post.mockResolvedValueOnce({ data: link }).mockRejectedValueOnce(new AxiosError('offline'))
    renderPanel()

    await userEvent.click(screen.getByRole('button', { name: 'Create invite link' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Make a new link' }))

    expect(await screen.findByRole('alert')).toHaveTextContent("We couldn't reach Travel Mates")
    expect(screen.getByLabelText(/Invite link/)).toHaveValue(link.inviteUrl)
  })
})
