import { clearToken, currentUserId, getToken, setToken, subscribeSession } from './auth-token'
function token(exp: number) { return 'header.' + btoa(JSON.stringify({ exp })) + '.signature' }
beforeEach(() => { localStorage.clear(); jest.useFakeTimers(); jest.setSystemTime(new Date('2026-10-19T12:00:00Z')) })
afterEach(() => jest.useRealTimers())
it('persists a live session across repeated reads', () => {
  const value = token(Date.now() / 1000 + 86400)
  setToken(value)
  expect(getToken()).toBe(value)
  expect(getToken()).toBe(value)
})
it('expires at the exact backend JWT expiry and notifies subscribers', () => {
  setToken(token(Date.now() / 1000 + 1))
  const changed = jest.fn()
  const unsubscribe = subscribeSession(changed)
  changed.mockClear()
  jest.advanceTimersByTime(1000)
  expect(getToken()).toBeNull()
  expect(localStorage.getItem('onetrip_token')).toBeNull()
  expect(changed).toHaveBeenCalled()
  unsubscribe()
})
it.each(['malformed', 'header.invalid.signature', token(1)])('rejects malformed or expired token %s', value => {
  localStorage.setItem('onetrip_token', value)
  expect(getToken()).toBeNull()
  expect(() => setToken(value)).toThrow()
})
it('clears tokens and broadcasts cross-tab storage updates', () => {
  setToken(token(Date.now() / 1000 + 100))
  const changed = jest.fn()
  const unsubscribe = subscribeSession(changed)
  changed.mockClear()
  window.dispatchEvent(new StorageEvent('storage', { key: 'onetrip_token' }))
  expect(changed).toHaveBeenCalled()
  clearToken()
  expect(getToken()).toBeNull()
  unsubscribe()
})
it('returns no session when browser storage cannot be read', () => {
  const read = jest.spyOn(Storage.prototype, 'getItem').mockImplementation(() => { throw new Error('blocked') })
  expect(getToken()).toBeNull()
  read.mockRestore()
})
it('reads the signed-in user id from the token subject', () => {
  const exp = Date.now() / 1000 + 100
  setToken('header.' + btoa(JSON.stringify({ exp, sub: '0b9f6a3c-1111-4222-8333-444455556666' })) + '.signature')
  expect(currentUserId()).toBe('0b9f6a3c-1111-4222-8333-444455556666')
})
it('has no user id when signed out or the token has no subject', () => {
  expect(currentUserId()).toBeNull()
  setToken(token(Date.now() / 1000 + 100))
  expect(currentUserId()).toBeNull()
})
