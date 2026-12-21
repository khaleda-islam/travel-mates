import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { AxiosError, AxiosHeaders } from 'axios'
import { api } from '@/lib/api'
import { AuthForm } from './AuthForm'
import { getToken } from '@/lib/auth-token'

jest.mock('@/lib/api', () => ({ api: { post: jest.fn() } }))
const replace = jest.fn()
let search = new URLSearchParams()
jest.mock('next/navigation', () => ({ useRouter: () => ({ replace }), useSearchParams: () => search }))
const post = api.post as jest.Mock

function token() {
  return 'eyJhbGciOiJIUzI1NiJ9.' + btoa(JSON.stringify({ sub: 'user-1', exp: Math.floor(Date.now() / 1000) + 86400 })) + '.signature'
}
function response() {
  const accessToken = token()
  return { data: { accessToken, tokenType: 'Bearer', expiresInSeconds: 86400,
    expiresAt: new Date((Math.floor(Date.now() / 1000) + 86400) * 1000).toISOString(), user: { verified: true } } }
}
function failure(status: number) {
  return new AxiosError('failure', undefined, undefined, undefined, {
    status, statusText: 'failure', data: { message: 'internal detail' }, headers: {}, config: { headers: new AxiosHeaders() },
  })
}
function form(mode: 'register' | 'login' = 'register') {
  const client = new QueryClient({ defaultOptions: { mutations: { retry: false } } })
  render(<QueryClientProvider client={client}><AuthForm mode={mode} /></QueryClientProvider>)
  return client
}
async function fill(registering = true, password = 'SecurePassword123') {
  if (registering) await userEvent.type(screen.getByLabelText('Display name'), '  Alex  ')
  await userEvent.type(screen.getByLabelText('Email'), 'ALEX@Example.com')
  await userEvent.type(screen.getByLabelText('Password'), password)
}
beforeEach(() => { post.mockReset(); replace.mockReset(); search = new URLSearchParams(); localStorage.clear(); sessionStorage.clear() })

it('requires registration fields and focuses the first invalid input without calling the API (FR-001)', async () => {
  form()
  await userEvent.click(screen.getByRole('button', { name: 'Create account' }))
  expect(screen.getByLabelText('Display name')).toHaveFocus()
  expect(screen.getByLabelText('Email')).toHaveAccessibleDescription('Enter your email address.')
  expect(post).not.toHaveBeenCalled()
})
it('rejects invalid email and short registration password before submission', async () => {
  form()
  await userEvent.type(screen.getByLabelText('Display name'), 'Alex')
  await userEvent.type(screen.getByLabelText('Email'), 'not-an-email')
  await userEvent.type(screen.getByLabelText('Password'), 'short')
  await userEvent.click(screen.getByRole('button', { name: 'Create account' }))
  expect(screen.getByLabelText('Email')).toHaveAttribute('aria-invalid', 'true')
  expect(screen.getByLabelText('Password')).toHaveAccessibleDescription('Use at least 8 characters for your password.')
  expect(post).not.toHaveBeenCalled()
})
it('registers with the real DTO fields and shows verification guidance without issuing a session (AC-001)', async () => {
  post.mockResolvedValue({ data: { status: 'UNVERIFIED', userId: 'user-1' } })
  const client = form()
  await fill()
  await userEvent.click(screen.getByRole('button', { name: 'Create account' }))
  expect(await screen.findByRole('heading', { name: 'Check your email' })).toBeInTheDocument()
  expect(post).toHaveBeenCalledWith('/auth/register', { displayName: 'Alex', email: 'alex@example.com', password: 'SecurePassword123' })
  expect(getToken()).toBeNull()
  expect(client.getMutationCache().getAll()).toHaveLength(0)
})
it('offers a login link when the email already exists, preserving the invite (AC-002)', async () => {
  search = new URLSearchParams({ inviteToken: 'invite-A' })
  post.mockRejectedValue(failure(409))
  form()
  await fill()
  await userEvent.click(screen.getByRole('button', { name: 'Create account' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('This email already has an account')
  expect(screen.getByRole('link', { name: 'Log in instead' })).toHaveAttribute('href', '/login?returnTo=%2Fjoin%3Ftoken%3Dinvite-A')
})
it.each([401, 403, 503])('shows readable login failure for HTTP %s and keeps entered details (AC-005)', async status => {
  post.mockRejectedValue(failure(status))
  form('login')
  await fill(false)
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }))
  expect(await screen.findByRole('alert')).not.toHaveTextContent('internal detail')
  expect(screen.getByLabelText('Email')).toHaveValue('ALEX@Example.com')
  expect(screen.getByLabelText('Password')).toHaveValue('SecurePassword123')
  expect(replace).not.toHaveBeenCalled()
  expect(getToken()).toBeNull()
})
it('keeps retryable registration details after a network failure', async () => {
  post.mockRejectedValue(new AxiosError('Network Error'))
  form()
  await fill()
  await userEvent.click(screen.getByRole('button', { name: 'Create account' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('Check your connection')
  expect(screen.getByLabelText('Display name')).toHaveValue('  Alex  ')
})
it('saves the session, clears private cache and goes to trips on login (AC-004)', async () => {
  post.mockResolvedValue(response())
  const client = form('login')
  client.setQueryData(['trips'], ['old-private-trip'])
  await fill(false)
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }))
  await waitFor(() => expect(replace).toHaveBeenCalledWith('/trips'))
  expect(getToken()).not.toBeNull()
  expect(client.getQueryData(['trips'])).toBeUndefined()
  expect(client.getMutationCache().getAll()).toHaveLength(0)
})
it('preserves invite context across registration confirmation and a login reload (AC-009)', async () => {
  sessionStorage.setItem('onetrip_pending_auth', JSON.stringify({ returnTo: '/join?token=invite-A' }))
  post.mockResolvedValue({ data: { ...response().data, pendingInviteToken: 'invite-A' } })
  form('login')
  await fill(false)
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }))
  await waitFor(() => expect(replace).toHaveBeenCalledWith('/join?token=invite-A'))
  expect(post).toHaveBeenCalledWith('/auth/login', expect.objectContaining({ inviteToken: 'invite-A' }))
  expect(sessionStorage.getItem('onetrip_pending_auth')).toBeNull()
})
it('ignores external return destinations', async () => {
  search = new URLSearchParams({ returnTo: 'https://evil.example' })
  post.mockResolvedValue(response())
  form('login')
  await fill(false)
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }))
  await waitFor(() => expect(replace).toHaveBeenCalledWith('/trips'))
})
it('disables duplicate submissions while waiting for the API', async () => {
  post.mockReturnValue(new Promise(() => {}))
  form('login')
  await fill(false)
  const button = screen.getByRole('button', { name: 'Log in' })
  await userEvent.dblClick(button)
  expect(post).toHaveBeenCalledTimes(1)
  expect(screen.getByRole('button', { name: 'Logging in…' })).toBeDisabled()
})
it('provides password autocomplete and a usable show/hide control', async () => {
  form('login')
  expect(screen.getByLabelText('Password')).toHaveAttribute('autocomplete', 'current-password')
  await userEvent.click(screen.getByRole('button', { name: 'Show password' }))
  expect(screen.getByLabelText('Password')).toHaveAttribute('type', 'text')
  await userEvent.click(screen.getByRole('button', { name: 'Hide password' }))
  expect(screen.getByLabelText('Password')).toHaveAttribute('type', 'password')
})
