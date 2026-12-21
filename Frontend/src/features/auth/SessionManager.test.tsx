import { act, render, screen, waitFor } from '@testing-library/react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { SessionManager, RequireSession } from './SessionManager'
import { clearToken, setToken } from '@/lib/auth-token'
import { renderToString } from 'react-dom/server.node'
const replace = jest.fn()
const router = { replace }
jest.mock('next/navigation', () => ({ useRouter: () => router }))
function token(id = 'user-1', seconds = 100) {
  return 'header.' + btoa(JSON.stringify({ sub: id, exp: Math.floor(Date.now() / 1000) + seconds })) + '.signature'
}
function page() {
  const client = new QueryClient()
  render(<QueryClientProvider client={client}><SessionManager /><RequireSession><h1>Private trips</h1></RequireSession></QueryClientProvider>)
  return client
}
beforeEach(() => { localStorage.clear(); replace.mockClear(); window.history.replaceState({}, '', '/trips/trip-1') })
it('keeps protected children hidden and restores the destination after login', async () => {
  page()
  expect(screen.queryByRole('heading', { name: 'Private trips' })).not.toBeInTheDocument()
  await waitFor(() => expect(replace).toHaveBeenCalledWith('/login?returnTo=%2Ftrips%2Ftrip-1'))
})
it('restores an existing valid session and clears cache on logout', async () => {
  setToken(token())
  const client = page()
  expect(await screen.findByRole('heading', { name: 'Private trips' })).toBeInTheDocument()
  client.setQueryData(['trips'], ['private-data'])
  act(() => clearToken())
  expect(client.getQueryData(['trips'])).toBeUndefined()
  expect(screen.queryByRole('heading', { name: 'Private trips' })).not.toBeInTheDocument()
  await waitFor(() => expect(replace).toHaveBeenCalled())
})
it('hydrates a valid returning session without redirecting to login', async () => {
  setToken(token())
  const content = <RequireSession><h1>Private trips</h1></RequireSession>
  const container = document.createElement('div')
  container.innerHTML = renderToString(content)
  document.body.appendChild(container)
  expect(container).toHaveTextContent('Checking your session')
  const view = render(content, { container, hydrate: true })
  expect(await screen.findByRole('heading', { name: 'Private trips' })).toBeInTheDocument()
  expect(replace).not.toHaveBeenCalled()
  view.unmount()
  container.remove()
})
it('expires an open protected page without another API call', async () => {
  jest.useFakeTimers()
  setToken(token('user-1', 1))
  const client = page()
  client.setQueryData(['trips'], ['private-data'])
  act(() => jest.advanceTimersByTime(1001))
  expect(screen.queryByRole('heading', { name: 'Private trips' })).not.toBeInTheDocument()
  expect(client.getQueryData(['trips'])).toBeUndefined()
  expect(replace).toHaveBeenCalled()
  jest.useRealTimers()
})
it('clears the prior account cache when another tab changes identity', () => {
  setToken(token())
  const client = page()
  client.setQueryData(['trips'], ['old-account'])
  act(() => {
    localStorage.setItem('onetrip_token', token('user-2'))
    window.dispatchEvent(new StorageEvent('storage', { key: 'onetrip_token' }))
  })
  expect(client.getQueryData(['trips'])).toBeUndefined()
})
