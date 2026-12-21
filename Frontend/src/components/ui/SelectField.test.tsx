import { render, screen } from '@testing-library/react'
import { SelectField } from './SelectField'

describe('SelectField', () => {
  it('labels the dropdown and marks optional fields', () => {
    render(
      <SelectField label="Country">
        <option value="">Choose a country</option>
      </SelectField>,
    )
    expect(screen.getByLabelText(/Country/)).toBeInstanceOf(HTMLSelectElement)
    expect(screen.getByText('(optional)')).toBeInTheDocument()
  })

  it('shows the error and flags the dropdown as invalid', () => {
    render(
      <SelectField label="City" error="Choose a city from the list.">
        <option value="">Choose a city</option>
      </SelectField>,
    )
    const select = screen.getByLabelText(/City/)
    expect(select).toHaveAttribute('aria-invalid', 'true')
    expect(select).toHaveAccessibleDescription('Choose a city from the list.')
  })
})
