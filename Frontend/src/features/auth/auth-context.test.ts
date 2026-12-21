import { clearAuthContext, readAuthContext, safeReturnTo, saveAuthContext } from './auth-context'
beforeEach(() => { sessionStorage.clear(); localStorage.clear() })
it.each(['https://evil.example', '//evil.example', 'javascript:alert(1)', '/trips/../login', '/trips/../../evil', '/trips\\evil', '/register'])('rejects unsafe or unsupported return destination %s', value => {
  expect(safeReturnTo(value)).toBe('/trips')
})
it('allows local trip links and canonical invite links', () => {
  expect(safeReturnTo('/trips/abc-123')).toBe('/trips/abc-123')
  expect(safeReturnTo('/join?token=a%26b')).toBe('/join?token=a%26b')
})
it('preserves only destination context across reloads, with no credentials', () => {
  const context = readAuthContext(new URLSearchParams({ inviteToken: 'a&b' }))
  saveAuthContext(context)
  expect(readAuthContext(new URLSearchParams())).toEqual(context)
})
it('ignores corrupted persisted context', () => {
  sessionStorage.setItem('onetrip_pending_auth', '{invalid')
  expect(readAuthContext(new URLSearchParams())).toEqual({ returnTo: '/trips' })
})
it('keeps an invite available in a new tab, such as the email verification link (US-005 AC 3)', () => {
  const context = readAuthContext(new URLSearchParams({ inviteToken: 'invite-A' }))
  saveAuthContext(context)
  sessionStorage.clear() // a new tab starts with empty sessionStorage
  expect(readAuthContext(new URLSearchParams())).toEqual(context)
})
it('drops a saved invite after it expires', () => {
  const now = Date.now()
  const spy = jest.spyOn(Date, 'now').mockReturnValue(now)
  saveAuthContext(readAuthContext(new URLSearchParams({ inviteToken: 'invite-A' })))
  sessionStorage.clear()
  spy.mockReturnValue(now + 25 * 60 * 60 * 1000)
  expect(readAuthContext(new URLSearchParams())).toEqual({ returnTo: '/trips' })
  spy.mockRestore()
})
it('clears the invite everywhere once the user is signed in', () => {
  saveAuthContext(readAuthContext(new URLSearchParams({ inviteToken: 'invite-A' })))
  clearAuthContext()
  expect(localStorage.getItem('onetrip_pending_auth')).toBeNull()
  expect(readAuthContext(new URLSearchParams())).toEqual({ returnTo: '/trips' })
})
it('does not persist a plain return path beyond the tab', () => {
  saveAuthContext({ returnTo: '/trips/abc' })
  expect(localStorage.getItem('onetrip_pending_auth')).toBeNull()
})
