// Only known local destinations may be used after login. Never accept arbitrary URLs.
export function safeReturnTo(value: string | null): string {
  if (!value || /[\\\r\n]/.test(value) || !value.startsWith('/') || value.startsWith('//')) return '/trips'
  try {
    const url = new URL(value, 'https://onetrip.invalid')
    if (url.origin !== 'https://onetrip.invalid') return '/trips'
    if (/^\/trips(?:\/[a-zA-Z0-9-]+)?$/.test(url.pathname)) return url.pathname + url.search
    if (url.pathname === '/join' && url.searchParams.get('token')) return '/join?' + new URLSearchParams({ token: url.searchParams.get('token')! })
  } catch { /* Fall back to the trip list. */ }
  return '/trips'
}

const CONTEXT_KEY = 'onetrip_pending_auth'
// Email verification opens in a new tab, where sessionStorage is empty. An invite is therefore also kept
// in localStorage for as long as the verification email stays valid, then dropped.
const INVITE_CONTEXT_TTL_MS = 24 * 60 * 60 * 1000
export type AuthContext = { returnTo: string; inviteToken?: string }

export function savedAuthContext(): string | null {
  try {
    const tab = sessionStorage.getItem(CONTEXT_KEY)
    if (tab) return tab
  } catch { /* Fall through to the cross-tab copy. */ }
  try {
    const shared = JSON.parse(localStorage.getItem(CONTEXT_KEY) || 'null')
    if (shared && typeof shared.value === 'string' && typeof shared.expiresAt === 'number' && shared.expiresAt > Date.now()) {
      return shared.value
    }
  } catch { /* Corrupt or unavailable storage is treated as no saved context. */ }
  return null
}

export function readAuthContext(params: Pick<URLSearchParams, 'get'>, persisted = savedAuthContext()): AuthContext {
  const inviteToken = params.get('inviteToken') || undefined
  const returnTo = params.get('returnTo')
  if (inviteToken) return { returnTo: '/join?' + new URLSearchParams({ token: inviteToken }), inviteToken }
  if (returnTo) {
    const safe = safeReturnTo(returnTo)
    const token = new URL(safe, 'https://onetrip.invalid').searchParams.get('token') || undefined
    return { returnTo: safe, inviteToken: safe.startsWith('/join?') ? token : undefined }
  }
  try {
    const saved = JSON.parse(persisted || 'null')
    if (saved && typeof saved.returnTo === 'string') {
      const safe = safeReturnTo(saved.returnTo)
      return { returnTo: safe, inviteToken: safe.startsWith('/join?')
        ? new URL(safe, 'https://onetrip.invalid').searchParams.get('token') || undefined : undefined }
    }
  } catch { /* Context persistence is best effort; credentials are never stored. */ }
  return { returnTo: '/trips' }
}

export function saveAuthContext(context: AuthContext) {
  const value = JSON.stringify(context)
  try { sessionStorage.setItem(CONTEXT_KEY, value) } catch { /* Links also preserve context. */ }
  // Only an invite needs to outlive the tab; a plain return path is cheap to lose.
  if (context.inviteToken) {
    try {
      localStorage.setItem(CONTEXT_KEY, JSON.stringify({ value, expiresAt: Date.now() + INVITE_CONTEXT_TTL_MS }))
    } catch { /* Storage may be unavailable. */ }
  }
}
export function clearAuthContext() {
  try { sessionStorage.removeItem(CONTEXT_KEY) } catch { /* Storage may be unavailable. */ }
  try { localStorage.removeItem(CONTEXT_KEY) } catch { /* Storage may be unavailable. */ }
}
export function authLink(path: '/login' | '/register', context: AuthContext): string {
  return path + '?' + new URLSearchParams({ returnTo: context.returnTo })
}
