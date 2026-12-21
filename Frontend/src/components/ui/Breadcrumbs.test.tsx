import { render, screen, within } from '@testing-library/react'
import { Breadcrumbs } from './Breadcrumbs'

describe('Breadcrumbs', () => {
  it('links every level above the page and marks the last one as the current page', () => {
    render(
      <Breadcrumbs
        items={[
          { label: 'Trips', href: '/trips' },
          { label: 'Cabin weekend', href: '/trips/t1' },
          { label: 'Budget' },
        ]}
      />,
    )

    const nav = screen.getByRole('navigation', { name: 'Breadcrumb' })
    const links = within(nav).getAllByRole('link')
    expect(links.map((l) => l.getAttribute('href'))).toEqual(['/trips', '/trips/t1'])
    expect(within(nav).getByText('Budget')).toHaveAttribute('aria-current', 'page')
    expect(within(nav).getAllByRole('listitem')).toHaveLength(3)
  })

  it('does not link the last crumb even when it has an address', () => {
    render(<Breadcrumbs items={[{ label: 'Trips', href: '/trips' }, { label: 'Cabin', href: '/trips/t1' }]} />)

    expect(screen.queryByRole('link', { name: 'Cabin' })).not.toBeInTheDocument()
    expect(screen.getByText('Cabin')).toHaveAttribute('aria-current', 'page')
  })

  it('makes every link at least 44px tall for thumbs', () => {
    render(<Breadcrumbs items={[{ label: 'Trips', href: '/trips' }, { label: 'Cabin' }]} />)

    expect(screen.getByRole('link', { name: 'Trips' })).toHaveClass('min-h-11')
  })
})
