import { Suspense } from 'react'
import type { Metadata } from 'next'
import { VerifyEmail } from '@/features/auth/VerifyEmail'

export const metadata: Metadata = { title: 'Verify email | Travel Mates', referrer: 'no-referrer', robots: { index: false, follow: false } }

export default function Page() {
  return <Suspense fallback={<p role="status" className="p-5">Loading verification…</p>}><VerifyEmail /></Suspense>
}
