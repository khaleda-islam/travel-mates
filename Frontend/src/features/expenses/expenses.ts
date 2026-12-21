import { useQuery } from '@tanstack/react-query'
import { api } from '@/lib/api'
import type { SplitPayload, SplitShare } from '@/lib/expense-splits'

// US-008 / US-009: one expense as the Budget screens use it. Money is always whole cents.
export type Expense = {
  id: string
  description: string
  amountCents: number
  expenseDate?: string
  payerMemberId?: string
  payerDisplayName?: string
  // The user who added the expense. Only that person sees the Delete button.
  createdBy?: string
  // How much each person owes for this expense (US-009).
  splits?: SplitShare[]
}

// Trip money is shown in Canadian dollars ("CA$12.50").
const money = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'CAD' })

export function formatMoney(cents: number) {
  const n = Number(cents)
  return money.format(Number.isFinite(n) ? n / 100 : 0)
}

function asText(value: unknown) {
  return value === undefined || value === null || value === '' ? undefined : String(value)
}

function normalizeSplits(data: unknown): SplitShare[] | undefined {
  if (!Array.isArray(data)) return undefined
  const shares = data.flatMap((s) => {
    const memberId = s?.memberId ? String(s.memberId) : ''
    const shareCents = Number(s?.shareCents)
    return memberId && Number.isFinite(shareCents) ? [{ memberId, shareCents }] : []
  })
  return shares.length > 0 ? shares : undefined
}

// Accepts the backend's Spring page (`content`) or a plain list; anything else is treated as empty.
// eslint-disable-next-line @typescript-eslint/no-explicit-any
export function normalizeExpenses(data: any): Expense[] {
  const list: unknown[] = Array.isArray(data) ? data : Array.isArray(data?.content) ? data.content : []
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  return list.flatMap((e: any, index) => {
    if (!e || typeof e !== 'object') return []
    const amountCents = Number(e.amountCents)
    return [{
      id: asText(e.id) ?? `expense-${index}`,
      description: asText(e.description) ?? 'Expense',
      amountCents: Number.isFinite(amountCents) ? amountCents : 0,
      expenseDate: asText(e.expenseDate),
      payerMemberId: asText(e.payerMemberId),
      payerDisplayName: asText(e.payerDisplayName),
      createdBy: asText(e.createdBy),
      splits: normalizeSplits(e.splits),
    }]
  })
}

const PAGE_SIZE = 100
const MAX_PAGES = 50

// GET /trips/{id}/expenses is paged (oldest first). Read every page so totals are never cut short.
export async function fetchAllExpenses(tripId: string): Promise<Expense[]> {
  const all: Expense[] = []
  for (let page = 0; page < MAX_PAGES; page++) {
    const { data } = await api.get(`/trips/${encodeURIComponent(tripId)}/expenses`, { params: { page, size: PAGE_SIZE } })
    const items = normalizeExpenses(data)
    all.push(...items)
    const totalPages = typeof data?.totalPages === 'number' ? data.totalPages : null
    if (!Array.isArray(data?.content) || items.length < PAGE_SIZE || (totalPages !== null && page + 1 >= totalPages)) break
  }
  return all
}

export const tripExpensesKey = (tripId: string) => ['trips', tripId, 'expenses'] as const

// GET /trips/{id}/balances: every active member's net balance. memberId is a membership id, not a user id.
export type MemberBalance = {
  memberId: string
  displayName: string
  netBalanceCents: number
  status: 'OWED' | 'OWES' | 'SETTLED' | string
}

export type BalanceSummary = {
  tripId: string
  balances: MemberBalance[]
  totalNetBalanceCents: number
}

// GET /trips/{id}/settlements: the fewest transfers that bring everyone to zero (US-012).
export type SettlementTransfer = {
  fromMemberId: string
  fromDisplayName: string
  toMemberId: string
  toDisplayName: string
  amountCents: number
}

export type SettlementPlan = {
  tripId: string
  transfers: SettlementTransfer[]
  transferCount: number
  totalSettledCents: number
}

const tripPath = (tripId: string) => `/trips/${encodeURIComponent(tripId)}`

export async function fetchBalances(tripId: string): Promise<BalanceSummary> {
  return (await api.get<BalanceSummary>(`${tripPath(tripId)}/balances`)).data
}

export async function fetchSettlements(tripId: string): Promise<SettlementPlan> {
  return (await api.get<SettlementPlan>(`${tripPath(tripId)}/settlements`)).data
}

export type CreateExpenseInput = {
  description: string
  amountCents: number
  expenseDate: string
  payerMemberId: string
  // One key per filled-in form, so a retry after a dropped connection never saves the expense twice.
  idempotencyKey: string
} & SplitPayload

export async function createExpense(tripId: string, input: CreateExpenseInput) {
  return (await api.post(`${tripPath(tripId)}/expenses`, input)).data
}

export async function deleteExpense(tripId: string, expenseId: string) {
  await api.delete(`${tripPath(tripId)}/expenses/${encodeURIComponent(expenseId)}`)
}

// The workspace Budget card: how many expenses, the total, and the latest one.
export function useExpenseSummary(tripId: string) {
  return useQuery({
    queryKey: tripExpensesKey(tripId),
    queryFn: () => fetchAllExpenses(tripId),
    select: (expenses) => ({
      count: expenses.length,
      totalCents: expenses.reduce((sum, e) => sum + e.amountCents, 0),
      latest: expenses.length > 0 ? expenses[expenses.length - 1] : null,
    }),
    retry: 1,
  })
}
