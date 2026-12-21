import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { getToken, setToken } from '@/lib/auth-token'
import { saveAuthContext, savedAuthContext } from './auth-context'
import { LogoutButton } from './LogoutButton'
import { SessionManager } from './SessionManager'

const replace = jest.fn()
jest.mock('next/navigation', () => ({ useRouter: () => ({ replace }) }))

function token(seconds = 100) {
  return 'header.' + btoa(JSON.stringify({ sub: 'user-1', exp: Math.floor(Date.now() / 1000) + seconds })) + '.signature'
}

beforeEach(() => {
  localStorage.clear()
  sessionStorage.clear()
  replace.mockClear()
})

it('ends the session, clears private data and goes to login', async () => {
  setToken(token())
  saveAuthContext({ returnTo: '/trips/trip-1' })
  const client = new QueryClient()
  client.setQueryData(['trips'], [{ id: 'trip-1', name: 'Private trip' }])
  render(
    <QueryClientProvider client={client}>
      <SessionManager />
      <LogoutButton />
    </QueryClientProvider>,
  )

  await userEvent.click(screen.getByRole('button', { name: 'Log out' }))

  expect(getToken()).toBeNull()
  expect(localStorage.getItem('onetrip_token')).toBeNull()
  expect(client.getQueryData(['trips'])).toBeUndefined()
  expect(savedAuthContext()).toBeNull()
  expect(replace).toHaveBeenCalledWith('/login')
})
