// Small shared pieces of the card-based layout.

export const card = 'rounded-bubble border border-border bg-surface shadow-card'

// Mono "01 · LABEL" style kicker used above section titles.
export const kicker = 'font-mono text-[11px] uppercase tracking-[0.14em] text-muted-foreground'

const tones = {
  danger: 'border-danger/25 bg-danger-soft text-danger',
  info: 'border-border bg-muted text-foreground',
  success: 'border-success/20 bg-success-soft text-success',
} as const

// A boxed message: errors (role="alert"), confirmations and neutral notes.
export function noticeClass(tone: keyof typeof tones = 'info', className = '') {
  return `rounded-xl border px-4 py-3 text-sm ${tones[tone]} ${className}`
}

// Initials in a circle, for people named in balances and settlements.
export function initials(name: string) {
  const parts = name.trim().split(/\s+/).filter(Boolean)
  if (parts.length === 0) return '?'
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase()
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase()
}
