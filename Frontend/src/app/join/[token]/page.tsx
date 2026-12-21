import { Suspense } from 'react'
import type { Metadata } from 'next'
import { JoinFromPath } from './JoinFromPath'

// The invite token must not leak through the Referer header.
export const metadata: Metadata = { title: 'Join a trip | Travel Mates', referrer: 'no-referrer', robots: { index: false, follow: false } }

// US-005: the link organizers share, {FRONTEND_URL}/join/{token}.
export default function Page() {
  return (
    <Suspense fallback={<p role="status" className="p-5">Opening your invitation…</p>}>
      <JoinFromPath />
    </Suspense>
  )
}
