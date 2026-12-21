'use client'

import { useRef, useSyncExternalStore } from 'react'
import Link from 'next/link'
import { useRouter } from 'next/navigation'
import { Button, buttonClass } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { card, kicker, noticeClass } from '@/components/ui/styles'
import { formatTripDates } from '@/components/trips/TripCard'
import { AuthShell } from '@/features/auth/AuthShell'
import { getToken, subscribeSession } from '@/lib/auth-token'
import {
  isWellFormedInviteToken,
  joinProblem,
  joinProblemMessage,
  useInvitePreview,
  useJoinTrip,
} from './useJoinInvite'

const chip = 'inline-flex items-center gap-1.5 rounded-full border border-border bg-muted px-3 py-1 font-medium'

// US-005: the page behind an invite link. Shows the trip, then joins (signed in) or sends the visitor to sign up or log in.
export function JoinInvite({ token }: { token: string }) {
  const router = useRouter()
  const session = useSyncExternalStore(subscribeSession, getToken, () => null)
  const preview = useInvitePreview(token)
  const join = useJoinTrip(token)
  const joining = useRef(false)

  async function accept() {
    if (joining.current) return
    joining.current = true
    try {
      const result = await join.mutateAsync()
      router.replace(`/trips/${result.tripId}`)
    } catch {
      /* The message below explains the failure; the visitor can press Join again. */
    } finally {
      joining.current = false
    }
  }

  // Invite context travels in the query string so it survives sign-up, email verification and login.
  const authQuery = '?' + new URLSearchParams({ inviteToken: token })
  const dates = preview.data ? formatTripDates(preview.data) : null
  const problem = !isWellFormedInviteToken(token)
    ? 'invalid'
    : preview.isError
      ? joinProblem(preview.error)
      : null

  return (
    <AuthShell>
      <main className="flex flex-col gap-6">
        <p className={kicker}>Travel Mates / Invite</p>

        {problem ? (
          <div role="alert" className={`${card} flex flex-col gap-4 p-6`}>
            <span className="flex size-12 items-center justify-center rounded-full bg-danger-soft text-danger">
              <Icon name="link" className="size-6" />
            </span>
            <h1 className="font-display text-3xl leading-tight font-bold tracking-tight">This link doesn&apos;t work</h1>
            <p className="text-muted-foreground">{joinProblemMessage[problem]}</p>
            {problem === 'network' && (
              <Button type="button" onClick={() => preview.refetch()}>
                Try again
              </Button>
            )}
          </div>
        ) : !preview.data ? (
          <p role="status" className="text-muted-foreground">Opening your invitation…</p>
        ) : (
          <>
            <header className="-mt-2 flex flex-col gap-2">
              <h1 className="font-display text-4xl leading-tight font-bold tracking-tight">You&apos;re invited</h1>
              <p className="text-lg text-muted-foreground">Join this trip to see the plan, costs and photos with your group.</p>
            </header>

            <section aria-label="Trip overview" className={`${card} overflow-hidden`}>
              <div className="bg-topo h-20 bg-ink" aria-hidden="true" />
              <div className="flex flex-col gap-3 p-5">
                <h2 className="font-display text-2xl leading-tight font-bold break-words">{preview.data.tripName}</h2>
                <ul className="flex flex-wrap gap-2 text-sm">
                  <li className={chip}><Icon name="calendar" className="size-4 text-primary" />{dates ?? 'Dates not set yet'}</li>
                  {preview.data.destination && <li className={`${chip} break-words`}><Icon name="pin" className="size-4 text-danger" />{preview.data.destination}</li>}
                </ul>
              </div>
            </section>

            {join.isError && (
              <p role="alert" className={noticeClass('danger', 'font-semibold')}>
                {joinProblemMessage[joinProblem(join.error)]}
              </p>
            )}

            {session ? (
              <Button type="button" onClick={accept} disabled={join.isPending} className="min-h-12 w-full text-base">
                {join.isPending ? 'Joining…' : 'Join this trip'}
              </Button>
            ) : (
              <div className="flex flex-col gap-3">
                <p className="text-sm text-muted-foreground">Create a free account or log in to join. You&apos;ll come straight back here.</p>
                <Link href={`/register${authQuery}`} className={buttonClass('primary', 'min-h-12 text-base')}>
                  Create an account
                </Link>
                <Link href={`/login${authQuery}`} className={buttonClass('secondary', 'min-h-12 text-base')}>
                  Log in
                </Link>
              </div>
            )}
          </>
        )}
      </main>
    </AuthShell>
  )
}
