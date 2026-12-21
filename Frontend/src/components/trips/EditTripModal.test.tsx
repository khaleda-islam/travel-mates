import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { AxiosError, AxiosHeaders } from 'axios'
import { api } from '@/lib/api'
import { EditTripModal } from './EditTripModal'
import type { Trip } from './useTrips'

jest.mock('@/lib/api', () => ({ api: { get: jest.fn(), post: jest.fn(), put: jest.fn() } }))

const get = api.get as jest.Mock
const put = api.put as jest.Mock

// jsdom has no <dialog> modal support.
beforeAll(() => {
  HTMLDialogElement.prototype.showModal = function (this: HTMLDialogElement) {
    this.setAttribute('open', '')
  }
  HTMLDialogElement.prototype.close = function (this: HTMLDialogElement) {
    this.removeAttribute('open')
  }
})

const countries = [
  { id: 1, isoCode: 'CA', name: 'Canada' },
  { id: 2, isoCode: 'PT', name: 'Portugal' },
]
const cities: Record<string, { id: number; name: string }[]> = {
  '1': [{ id: 10, name: 'Calgary' }],
  '2': [{ id: 20, name: 'Lisbon' }],
}

beforeEach(() => {
  get.mockReset()
  put.mockReset()
  get.mockImplementation(async (url: string) => {
    if (url === '/locations/countries') return { data: countries }
    const match = url.match(/^\/locations\/countries\/(\d+)\/cities$/)
    if (match) return { data: cities[match[1]] ?? [] }
    throw new Error(`Unexpected GET ${url}`)
  })
})

const trip: Trip = {
  id: 'trip-1',
  name: 'Banff weekend',
  destination: 'Calgary, Canada',
  countryId: 1,
  countryName: 'Canada',
  cityId: 10,
  cityName: 'Calgary',
  startDate: '2026-08-02',
  endDate: '2026-08-04',
  createdAt: '',
  role: 'ORGANIZER',
}

function renderModal(tripToEdit: Trip = trip, onClose = jest.fn()) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } })
  render(
    <QueryClientProvider client={client}>
      <EditTripModal trip={tripToEdit} open onClose={onClose} />
    </QueryClientProvider>,
  )
  return { onClose }
}

describe('EditTripModal', () => {
  it("starts from the trip's saved details", async () => {
    renderModal()

    expect(screen.getByLabelText('Trip name')).toHaveValue('Banff weekend')
    expect(screen.getByLabelText(/Start date/)).toHaveValue('2026-08-02')
    expect(screen.getByLabelText(/End date/)).toHaveValue('2026-08-04')
    await waitFor(() => expect(screen.getByLabelText(/Country/)).toHaveValue('1'))
    await waitFor(() => expect(screen.getByLabelText(/City/)).toHaveValue('10'))
  })

  it('saves the changes with PUT and closes', async () => {
    put.mockResolvedValue({ data: { ...trip, name: 'Lisbon trip' } })
    const { onClose } = renderModal()
    await screen.findByRole('option', { name: 'Portugal' })

    await userEvent.clear(screen.getByLabelText('Trip name'))
    await userEvent.type(screen.getByLabelText('Trip name'), 'Lisbon trip')
    await userEvent.selectOptions(screen.getByLabelText(/Country/), 'Portugal')
    await userEvent.selectOptions(await screen.findByRole('combobox', { name: /City/ }), 'Lisbon')
    await userEvent.click(screen.getByRole('button', { name: 'Save changes' }))

    await waitFor(() =>
      expect(put).toHaveBeenCalledWith('/trips/trip-1', {
        name: 'Lisbon trip',
        countryId: 2,
        cityId: 20,
        startDate: '2026-08-02',
        endDate: '2026-08-04',
      }),
    )
    await waitFor(() => expect(onClose).toHaveBeenCalled())
  })

  it('does not save a blank name', async () => {
    renderModal()

    await userEvent.clear(screen.getByLabelText('Trip name'))
    await userEvent.click(screen.getByRole('button', { name: 'Save changes' }))

    expect(screen.getByLabelText('Trip name')).toHaveAccessibleDescription('Give your trip a name.')
    expect(put).not.toHaveBeenCalled()
  })

  it('explains it when someone who is not the organizer tries to save', async () => {
    put.mockRejectedValue(
      new AxiosError('Forbidden', '403', undefined, undefined, {
        status: 403,
        statusText: 'Forbidden',
        headers: {},
        config: { headers: new AxiosHeaders() },
        data: { status: 403 },
      }),
    )
    renderModal()

    await userEvent.click(screen.getByRole('button', { name: 'Save changes' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Only the trip organizer can change these details.')
    expect(screen.getByLabelText('Trip name')).toHaveValue('Banff weekend')
  })

  it('points out an older free-text destination and lets the organizer replace it', async () => {
    renderModal({ ...trip, countryId: null, cityId: null, destination: 'Muskoka' })

    expect(await screen.findByText(/Current destination: Muskoka/)).toBeInTheDocument()
  })
})
