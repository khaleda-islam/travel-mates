'use client'

import { useSearchParams } from 'next/navigation'
import { JoinInvite } from '@/features/trips/JoinInvite'

export function JoinFromQuery() {
  return <JoinInvite token={useSearchParams().get('token') ?? ''} />
}
