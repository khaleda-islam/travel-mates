import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { AxiosError, AxiosHeaders } from 'axios'
import { VerifyEmail } from './VerifyEmail'
import { api } from '@/lib/api'

jest.mock('@/lib/api', () => ({ api: { get: jest.fn() } }))
let params = new URLSearchParams()
jest.mock('next/navigation', () => ({ useSearchParams: () => params }))
const get = api.get as jest.Mock
const token = 'a'.repeat(43)
function page() {
  const client = new QueryClient()
  render(<QueryClientProvider client={client}><VerifyEmail /></QueryClientProvider>)
}
beforeEach(() => { get.mockReset(); sessionStorage.clear(); localStorage.clear(); params = new URLSearchParams({ token }) })
it('does not consume the token merely by opening the email link', () => {
  page()
  expect(screen.getByRole('button', { name: 'Verify my email' })).toBeEnabled()
  expect(get).not.toHaveBeenCalled()
})
it('verifies on confirmation and offers login without issuing a session', async () => {
  get.mockResolvedValue({ data: { message: 'Verified' } })
  page()
  await userEvent.click(screen.getByRole('button', { name: 'Verify my email' }))
  expect(await screen.findByRole('heading', { name: 'Email verified' })).toBeInTheDocument()
  expect(get).toHaveBeenCalledWith('/auth/verify', { params: { token } })
  expect(screen.getByRole('link', { name: 'Go to login' })).toHaveAttribute('href', '/login?returnTo=%2Ftrips')
  expect(localStorage.getItem('onetrip_token')).toBeNull()
})
it.each(['', 'malformed'])('rejects a missing or malformed token locally', value => {
  params = new URLSearchParams({ token: value })
  page()
  expect(screen.getByRole('alert')).toHaveTextContent('missing or invalid')
  expect(get).not.toHaveBeenCalled()
})
it('explains expired or reused links and prevents a repeat confirmation', async () => {
  get.mockRejectedValue(new AxiosError('Bad Request', undefined, undefined, undefined,
    { status: 400, statusText: 'Bad Request', data: {}, headers: {}, config: { headers: new AxiosHeaders() } }))
  page()
  await userEvent.click(screen.getByRole('button', { name: 'Verify my email' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('expired, or already used')
  expect(screen.getByRole('button', { name: 'Verify my email' })).toBeDisabled()
})
it('allows retry after a network failure', async () => {
  get.mockRejectedValueOnce(new AxiosError('Network Error')).mockResolvedValueOnce({ data: {} })
  page()
  await userEvent.click(screen.getByRole('button', { name: 'Verify my email' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('Check your connection')
  await userEvent.click(screen.getByRole('button', { name: 'Verify my email' }))
  await waitFor(() => expect(screen.getByRole('heading', { name: 'Email verified' })).toBeInTheDocument())
})
it('preserves pending invite context in the login link', async () => {
  params = new URLSearchParams({ token, inviteToken: 'invite-context' })
  get.mockResolvedValue({ data: {} })
  page()
  await userEvent.click(screen.getByRole('button', { name: 'Verify my email' }))
  await screen.findByRole('heading', { name: 'Email verified' })
  expect(screen.getByRole('link', { name: 'Go to login' })).toHaveAttribute('href', '/login?returnTo=%2Fjoin%3Ftoken%3Dinvite-context')
})
