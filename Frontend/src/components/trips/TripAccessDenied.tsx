import Link from 'next/link'
import { buttonClass } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { card } from '@/components/ui/styles'

const copy = {
  forbidden: {
    title: "You don't have access to this trip",
    body: 'This trip is private. Ask the organizer to send you an invite link.',
  },
  notFound: {
    title: "We can't find this trip",
    body: 'The link may be wrong, or the trip may have been removed.',
  },
} as const

// US-007 AC4: trips are private; anyone who isn't an active member sees this instead of trip data.
export function TripAccessDenied({ reason }: { reason: keyof typeof copy }) {
  const { title, body } = copy[reason]
  return (
    <main className="mx-auto flex w-full max-w-lg flex-1 flex-col justify-center px-5 py-12">
      <div className={`${card} flex flex-col gap-4 p-6 sm:p-8`}>
        <span className="flex size-14 items-center justify-center rounded-full bg-primary-soft text-primary">
          <Icon name="lock" className="size-7" />
        </span>
        <h1 className="font-display text-3xl leading-tight font-bold tracking-tight">{title}</h1>
        <p className="text-lg text-muted-foreground">{body}</p>
        <Link href="/trips" className={buttonClass('primary', 'mt-2 min-h-12 text-base')}>
          Back to my trips
        </Link>
      </div>
    </main>
  )
}
