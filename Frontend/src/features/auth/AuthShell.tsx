import Link from 'next/link'
import type { ReactNode } from 'react'
import { Icon } from '@/components/ui/Icon'

// Split screen for signed-out pages: a slate brand panel with contour lines, and the form on the right.
// On phones the panel shrinks to a short band above the content.
export function AuthShell({ children }: { children: ReactNode }) {
  return (
    <div className="flex min-h-dvh flex-1 flex-col lg:grid lg:grid-cols-[minmax(0,5fr)_minmax(0,7fr)]">
      <aside className="bg-topo relative flex flex-col justify-center gap-5 overflow-hidden bg-ink px-6 py-8 text-ink-foreground sm:px-10 lg:px-14 lg:py-16">
        <Link
          href="/"
          className="inline-flex min-h-11 items-center gap-2 self-start font-mono text-xs uppercase tracking-[0.14em] text-ink-foreground focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ink-foreground"
        >
          <Icon name="send" className="size-4" />
          Travel Mates
        </Link>
        <p className="max-w-sm font-display text-3xl leading-[1.1] font-bold tracking-tight sm:text-4xl lg:text-[2.6rem]">
          Travel together, planned together.
        </p>
        <p className="hidden max-w-sm text-base leading-relaxed text-ink-foreground/85 sm:block">
          The private workspace for group itineraries, budgets, and memories.
        </p>
        <TripPreview />
      </aside>

      <div className="flex flex-1 items-start justify-center px-5 py-10 sm:px-10 lg:items-center lg:py-16">
        <div className="w-full max-w-md">{children}</div>
      </div>
    </div>
  )
}

// A tiny decorative "trip card": a few travellers and a pin on a map.
function TripPreview() {
  return (
    <div aria-hidden="true" className="mt-3 hidden w-44 overflow-hidden rounded-xl bg-surface shadow-xl lg:block">
      <div className="relative flex h-16 items-center bg-primary-soft px-3">
        <div className="flex -space-x-2">
          {['bg-primary', 'bg-accent', 'bg-success', 'bg-danger'].map((tone) => (
            <span key={tone} className={`size-6 rounded-full border-2 border-surface ${tone}`} />
          ))}
        </div>
        <Icon name="pin" className="absolute top-2 right-3 size-5 text-primary" />
      </div>
      <div className="space-y-1.5 p-3">
        <div className="h-1.5 w-28 rounded-full bg-border" />
        <div className="h-1.5 w-20 rounded-full bg-muted" />
      </div>
    </div>
  )
}
