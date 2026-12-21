import { Suspense } from 'react'
import type { Metadata } from 'next'
import { JoinFromQuery } from './JoinFromQuery'

export const metadata: Metadata = { title: 'Join a trip | Travel Mates', referrer: 'no-referrer', robots: { index: false, follow: false } }

// Login and registration return invited visitors here as /join?token=..., so this route shares the same screen.
export default function Page() {
  return (
    <Suspense fallback={<p role="status" className="p-5">Opening your invitation…</p>}>
      <JoinFromQuery />
    </Suspense>
  )
}
