import Link from 'next/link'

export type Crumb = {
  label: string
  // Leave href off for the page the person is on.
  href?: string
}

// Where you are, and a link back to every level above it. The last crumb is the current page.
export function Breadcrumbs({ items }: { items: Crumb[] }) {
  return (
    <nav aria-label="Breadcrumb">
      <ol className="-ml-2 flex flex-wrap items-center gap-x-0.5 font-mono text-[11px] uppercase tracking-[0.14em] text-muted-foreground">
        {items.map((item, index) => {
          const last = index === items.length - 1
          return (
            <li key={`${index}-${item.label}`} className="flex min-w-0 items-center gap-0.5">
              {index > 0 && <span aria-hidden="true" className="text-input">/</span>}
              {item.href && !last ? (
                <Link
                  href={item.href}
                  className="inline-flex min-h-11 max-w-[14rem] items-center truncate rounded-lg px-2 transition-colors hover:text-primary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
                >
                  {item.label}
                </Link>
              ) : (
                <span
                  aria-current={last ? 'page' : undefined}
                  className={`inline-flex min-h-11 max-w-[14rem] items-center truncate px-2 ${last ? 'font-bold text-foreground' : ''}`}
                >
                  {item.label}
                </span>
              )}
            </li>
          )
        })}
      </ol>
    </nav>
  )
}
