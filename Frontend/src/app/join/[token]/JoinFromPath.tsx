'use client'

import { useParams } from 'next/navigation'
import { JoinInvite } from '@/features/trips/JoinInvite'

export function JoinFromPath() {
  return <JoinInvite token={useParams<{ token: string }>().token ?? ''} />
}
