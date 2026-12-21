import { Suspense } from 'react'
import { AuthForm } from '@/features/auth/AuthForm'

export default function Page() {
  return <Suspense fallback={<p role="status" className="p-5">Loading form…</p>}><AuthForm mode="register" /></Suspense>
}
