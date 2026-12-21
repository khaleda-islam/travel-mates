// T-003: browser persistence is UX only; Spring Security validates every JWT.
const TOKEN_KEY = 'onetrip_token'
export const SESSION_EVENT = 'onetrip-session-changed'

export function tokenExpiresAt(token: string): number | null {
  try {
    const parts = token.split('.')
    if (parts.length !== 3) return null
    const payload = JSON.parse(atob(parts[1].replace(/-/g, '+').replace(/_/g, '/')))
    return typeof payload.exp === 'number' && Number.isFinite(payload.exp) && payload.exp > 0
      ? payload.exp * 1000 : null
  } catch { return null }
}

// The signed-in user's id (the token's `sub`), used only to show actions the person is allowed to take.
// The backend checks who the caller is on every request, so this is a convenience, not a security check.
export function currentUserId(): string | null {
  const token = getToken()
  if (!token) return null
  try {
    const parts = token.split('.')
    if (parts.length !== 3) return null
    const payload = JSON.parse(atob(parts[1].replace(/-/g, '+').replace(/_/g, '/')))
    return typeof payload.sub === 'string' && payload.sub ? payload.sub : null
  } catch { return null }
}

export function getToken(): string | null {
  if (typeof window === 'undefined') return null
  try {
    const token = window.localStorage.getItem(TOKEN_KEY)
    return token && (tokenExpiresAt(token) ?? 0) > Date.now() ? token : null
  } catch { return null }
}

export function setToken(token: string) {
  if ((tokenExpiresAt(token) ?? 0) <= Date.now()) throw new Error('Invalid or expired session')
  // Surface blocked storage to the login form instead of claiming persistence succeeded.
  window.localStorage.setItem(TOKEN_KEY, token)
  window.dispatchEvent(new Event(SESSION_EVENT))
}

export function clearToken() {
  if (typeof window === 'undefined') return
  try {
    if (!window.localStorage.getItem(TOKEN_KEY)) return
    window.localStorage.removeItem(TOKEN_KEY)
  } catch { /* Storage may be disabled. */ }
  window.dispatchEvent(new Event(SESSION_EVENT))
}

export function subscribeSession(onChange: () => void) {
  let timer: ReturnType<typeof setTimeout> | undefined
  const check = () => {
    clearTimeout(timer)
    const token = getToken()
    if (token) timer = setTimeout(check, Math.min((tokenExpiresAt(token) ?? 0) - Date.now(), 2147483647))
    else {
      // Remove stale persisted credentials even while the visitor is on a public page.
      try { window.localStorage.removeItem(TOKEN_KEY) } catch { /* Storage may be disabled. */ }
    }
    onChange()
  }
  window.addEventListener(SESSION_EVENT, check)
  window.addEventListener('storage', check)
  window.addEventListener('focus', check)
  check()
  return () => {
    clearTimeout(timer)
    window.removeEventListener(SESSION_EVENT, check)
    window.removeEventListener('storage', check)
    window.removeEventListener('focus', check)
  }
}
