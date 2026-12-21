import { Suspense } from 'react'
import { TripLayout, TripLayoutFallback } from '@/components/trips/TripLayout'

// The trip id is only known at request time, so the client layout that reads it renders inside Suspense.
export default function Layout({ children }: LayoutProps<'/trips/[tripId]'>) {
  return (
    <Suspense fallback={<TripLayoutFallback />}>
      <TripLayout>{children}</TripLayout>
    </Suspense>
  )
}
