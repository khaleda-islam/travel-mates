import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { AxiosError } from 'axios'
import { api } from '@/lib/api'
import { getToken } from '@/lib/auth-token'
import { JoinInvite } from './JoinInvite'

jest.mock('@/lib/api', () => ({ api: { get: jest.fn(), post: jest.fn() } }))
jest.mock('@/lib/auth-token', () => ({ getToken: jest.fn(), subscribeSession: () => () => {} }))
const replace = jest.fn()
jest.mock('next/navigation', () => ({ useRouter: () => ({ replace }) }))

const get = api.get as jest.Mock
const post = api.post as jest.Mock
const session = getToken as jest.Mock

const TOKEN = 'E_1SOssLZ4hY7Kd4hBjbOa1b2c3d4e5f6g7h8i9j0kA' // 43 URL-safe characters
const preview = { tripName: 'Cabin weekend', destination: 'Lake Muskoka', startDate: '2026-08-02', endDate: '2026-08-04' }

function httpError(status: number) {
  return new AxiosError('failed', undefined, undefined, undefined, { status } as never)
}

function renderJoin(token = TOKEN) {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { mutations: { retry: false } } })}>
      <JoinInvite token={token} />
    </QueryClientProvider>,
  )
}

beforeEach(() => {
  get.mockReset()
  post.mockReset()
  replace.mockReset()
  session.mockReset()
})

describe('JoinInvite (US-005)', () => {
  it('shows the trip overview and an invitation prompt for a valid link (AC 1)', async () => {
    get.mockResolvedValue({ data: preview })
    renderJoin()

    expect(await screen.findByRole('heading', { name: 'Cabin weekend' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: /You.re invited/ })).toBeInTheDocument()
    expect(screen.getByText('Aug 2 – 4')).toBeInTheDocument()
    expect(screen.getByText('Lake Muskoka')).toBeInTheDocument()
    expect(get).toHaveBeenCalledWith(`/invites/${TOKEN}`)
  })

  it('joins immediately for a signed-in user and opens the trip (AC 2)', async () => {
    session.mockReturnValue('jwt')
    get.mockResolvedValue({ data: preview })
    post.mockResolvedValue({ data: { tripId: 'trip-9', userId: 'u1', role: 'MEMBER', status: 'ACTIVE' } })
    renderJoin()

    await userEvent.click(await screen.findByRole('button', { name: 'Join this trip' }))

    expect(post).toHaveBeenCalledWith(`/invites/${TOKEN}/join`)
    await waitFor(() => expect(replace).toHaveBeenCalledWith('/trips/trip-9'))
  })

  it('sends a visitor who is not signed in to sign up or log in with the invite kept (AC 3)', async () => {
    session.mockReturnValue(null)
    get.mockResolvedValue({ data: preview })
    renderJoin()

    expect(await screen.findByRole('link', { name: 'Create an account' })).toHaveAttribute('href', `/register?inviteToken=${TOKEN}`)
    expect(screen.getByRole('link', { name: 'Log in' })).toHaveAttribute('href', `/login?inviteToken=${TOKEN}`)
    expect(screen.queryByRole('button', { name: 'Join this trip' })).not.toBeInTheDocument()
  })

  it('explains an invalid, revoked or expired link in plain language (AC 4)', async () => {
    get.mockRejectedValue(httpError(404))
    renderJoin()

    expect(await screen.findByRole('alert')).toHaveTextContent('Ask the trip organizer to send you a new one')
    expect(screen.queryByText(/404/)).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Join this trip' })).not.toBeInTheDocument()
  })

  it('treats a malformed link as invalid without calling the server (AC 4)', async () => {
    renderJoin('not-a-real-token')

    expect(await screen.findByRole('alert')).toHaveTextContent('no longer valid')
    expect(get).not.toHaveBeenCalled()
  })

  it('lets the visitor retry when the connection fails', async () => {
    get.mockRejectedValueOnce(new AxiosError('offline')).mockRejectedValueOnce(new AxiosError('offline'))
    renderJoin()

    expect(await screen.findByRole('button', { name: 'Try again' }, { timeout: 4000 })).toBeInTheDocument()
  })

  it('keeps the screen and shows a message when joining fails, so the user can try again', async () => {
    session.mockReturnValue('jwt')
    get.mockResolvedValue({ data: preview })
    post.mockRejectedValueOnce(httpError(404))
    renderJoin()

    await userEvent.click(await screen.findByRole('button', { name: 'Join this trip' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('no longer valid')
    expect(replace).not.toHaveBeenCalled()
    expect(screen.getByRole('button', { name: 'Join this trip' })).toBeEnabled()
  })

  it('tells a removed member they cannot rejoin (403)', async () => {
    session.mockReturnValue('jwt')
    get.mockResolvedValue({ data: preview })
    post.mockRejectedValueOnce(httpError(403))
    renderJoin()

    await userEvent.click(await screen.findByRole('button', { name: 'Join this trip' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Ask the trip organizer for help')
  })
})
