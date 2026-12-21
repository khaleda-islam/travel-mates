'use client'

import { isAxiosError } from 'axios'
import { useParams } from 'next/navigation'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { Button } from '@/components/ui/Button'
import { Icon, type IconName } from '@/components/ui/Icon'
import { card, initials, kicker, noticeClass } from '@/components/ui/styles'
import { currentUserId } from '@/lib/auth-token'
import type { SplitMember } from '@/lib/expense-splits'
import {
  deleteExpense,
  fetchAllExpenses,
  fetchBalances,
  fetchSettlements,
  formatMoney,
  type BalanceSummary,
  type Expense,
  type SettlementPlan,
} from './expenses'
import { ExpenseModal } from './ExpenseModal'

function describeLoadError(error: unknown) {
  if (isAxiosError(error)) {
    if (error.response?.status === 403) return 'Only members of this trip can see its budget.'
    if (error.response?.status === 404) return "We can't find this trip. It may have been removed."
    if (!error.response) return "We couldn't reach Travel Mates. Check your connection and try again."
  }
  return "We couldn't load the budget. Try again in a moment."
}

const plural = (count: number, word: string) => `${count} ${word}${count === 1 ? '' : 's'}`

type BudgetData = { balances: BalanceSummary; expenses: Expense[]; settlements: SettlementPlan | null }

async function fetchBudget(tripId: string): Promise<BudgetData> {
  const balances = await fetchBalances(tripId)
  const expenses = await fetchAllExpenses(tripId)
  let settlements: SettlementPlan | null = null
  try {
    settlements = await fetchSettlements(tripId)
  } catch (err) {
    // Suggestions are optional; balances and the ledger still work without them.
    if (!(isAxiosError(err) && err.response?.status === 404)) throw err
  }
  return { balances, expenses, settlements }
}

// US-008, US-010, US-011, US-012: shared costs, who owes what, and how to settle up.
export function BudgetView() {
  const { tripId } = useParams<{ tripId: string }>()

  const [balanceSummary, setBalanceSummary] = useState<BalanceSummary | null>(null)
  const [settlementPlan, setSettlementPlan] = useState<SettlementPlan | null>(null)
  const [expenses, setExpenses] = useState<Expense[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [modalOpen, setModalOpen] = useState(false)

  // Deleting an expense asks once first. Only the expense in `confirmingDeleteId` shows the question.
  const [confirmingDeleteId, setConfirmingDeleteId] = useState<string | null>(null)
  const [deletingId, setDeletingId] = useState<string | null>(null)
  const [deleteError, setDeleteError] = useState<string | null>(null)

  // Decides which expenses show Delete. The backend checks the creator again on every delete.
  const signedInUserId = useMemo(() => currentUserId(), [])

  const members: SplitMember[] = useMemo(
    () => (balanceSummary?.balances ?? []).map((b) => ({ id: String(b.memberId), name: String(b.displayName) })),
    [balanceSummary],
  )
  const memberName = (id: string | undefined) => members.find((m) => m.id === id)?.name

  const apply = useCallback((result: BudgetData) => {
    setBalanceSummary(result.balances)
    setExpenses(result.expenses)
    setSettlementPlan(result.settlements)
    setError(null)
    setLoading(false)
  }, [])

  const fail = useCallback((err: unknown) => {
    setError(describeLoadError(err))
    setLoading(false)
  }, [])

  const reloadAll = useCallback(async () => {
    if (!tripId) return
    setLoading(true)
    setError(null)
    try {
      apply(await fetchBudget(tripId))
    } catch (err) {
      fail(err)
    }
  }, [tripId, apply, fail])

  useEffect(() => {
    let active = true
    fetchBudget(tripId).then(
      (result) => active && apply(result),
      (err) => active && fail(err),
    )
    return () => {
      active = false
    }
  }, [tripId, apply, fail])

  async function confirmDelete(expenseId: string) {
    setDeletingId(expenseId)
    setDeleteError(null)
    try {
      await deleteExpense(tripId, expenseId)
      setConfirmingDeleteId(null)
      await reloadAll()
    } catch (err) {
      const status = isAxiosError(err) ? err.response?.status : undefined
      if (status === 403) {
        setDeleteError('Only the person who added an expense can delete it.')
      } else if (status === 404) {
        setConfirmingDeleteId(null)
        setDeleteError('That expense was already removed.')
        await reloadAll()
      } else {
        setDeleteError("We couldn't delete that expense. Try again.")
      }
    } finally {
      setDeletingId(null)
    }
  }

  const sortedBalances = useMemo(
    () => [...(balanceSummary?.balances ?? [])].sort((a, b) => (b.netBalanceCents ?? 0) - (a.netBalanceCents ?? 0)),
    [balanceSummary],
  )
  const totalSpentCents = useMemo(() => expenses.reduce((sum, e) => sum + e.amountCents, 0), [expenses])
  const transferCount = settlementPlan?.transferCount ?? 0
  const netTotal = balanceSummary?.totalNetBalanceCents ?? 0

  return (
    <main className="flex flex-col gap-6 px-5 pt-2 pb-10 sm:px-8">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div className="space-y-1">
          <h1 className="font-display text-4xl leading-none font-bold tracking-tight">Budget</h1>
          <p className="text-sm text-muted-foreground">Shared costs and who owes what.</p>
        </div>

        <div className="flex items-center gap-2">
          <Button type="button" variant="secondary" onClick={() => void reloadAll()} disabled={loading}>
            <Icon name="refresh" />
            Refresh
          </Button>
          <Button
            type="button"
            onClick={() => setModalOpen(true)}
            disabled={!members.length}
            title={!members.length ? 'Trip members are still loading' : undefined}
          >
            <Icon name="plus" />
            Add expense
          </Button>
        </div>
      </div>

      {loading && !balanceSummary && (
        <div role="status" className={`${card} p-5 text-sm text-muted-foreground`}>
          Loading budget…
        </div>
      )}

      {error && (
        <div role="alert" className={`${card} flex flex-col items-start gap-3 p-5`}>
          <p className="font-semibold">{error}</p>
          <Button variant="secondary" onClick={() => void reloadAll()}>
            <Icon name="refresh" />
            Try again
          </Button>
        </div>
      )}

      {!error && balanceSummary && (
        <>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <StatCard label="Total trip spend" icon="card" value={formatMoney(totalSpentCents)} note={`Across ${plural(expenses.length, 'recorded expense')}`} />
            <StatCard
              label="Balance check"
              icon="check"
              value={formatMoney(netTotal)}
              tone={netTotal === 0 ? 'success' : 'danger'}
              note={
                netTotal === 0
                  ? `${plural(sortedBalances.length, 'active trip member')} · everything adds up`
                  : "Balances don't add up. Refresh, and tell the organizer if it stays."
              }
            />
            <StatCard
              label="Settle-up plan"
              icon="transfer"
              value={plural(transferCount, 'transfer')}
              note={transferCount ? `${formatMoney(settlementPlan!.totalSettledCents)} to clear all debts` : 'All balances cleared'}
            />
          </div>

          <div className="grid grid-cols-1 items-start gap-5 lg:grid-cols-2">
            <div className="flex flex-col gap-5">
              <section className={`${card} p-5 sm:p-6`}>
                <SectionHeader title="Balances" subtitle="Current net balance per member">
                  <span className="rounded-lg bg-muted px-2.5 py-1 text-right text-xs">
                    <span className="block text-muted-foreground">Total net</span>
                    <span className="font-semibold tabular-nums">{formatMoney(netTotal)}</span>
                  </span>
                </SectionHeader>

                <ul className="mt-4 flex flex-col gap-2.5">
                  {sortedBalances.length === 0 ? (
                    <li className={noticeClass('info', 'text-center')}>No balances found.</li>
                  ) : (
                    sortedBalances.map((b) => {
                      const tone = b.status === 'OWED' ? 'owed' : b.status === 'OWES' ? 'owes' : 'settled'
                      return (
                        <li key={String(b.memberId)} className={`flex items-center justify-between gap-3 rounded-xl border p-3.5 ${balanceTone[tone].row}`}>
                          <span className="flex min-w-0 items-center gap-3">
                            <span aria-hidden="true" className={`flex size-10 shrink-0 items-center justify-center rounded-full text-sm font-semibold ${balanceTone[tone].avatar}`}>
                              {initials(b.displayName ?? '')}
                            </span>
                            <span className="min-w-0">
                              <span className="block truncate text-sm font-semibold">{b.displayName}</span>
                              <span className={`mt-0.5 inline-flex rounded-full px-2 py-0.5 text-xs font-medium ${balanceTone[tone].pill}`}>
                                {balanceTone[tone].label}
                              </span>
                            </span>
                          </span>
                          <span className={`text-base font-bold tabular-nums ${balanceTone[tone].amount}`}>
                            {formatMoney(Math.abs(b.netBalanceCents ?? 0))}
                          </span>
                        </li>
                      )
                    })
                  )}
                </ul>
              </section>

              <section className={`${card} p-5 sm:p-6`}>
                <SectionHeader title="Suggested Settlements" subtitle="Fewest transfers needed to bring everyone to zero.">
                  <span className="shrink-0 rounded-full bg-success-soft px-2.5 py-1 text-xs font-semibold text-success">{plural(transferCount, 'transfer')}</span>
                </SectionHeader>

                <ul className="mt-4 flex flex-col gap-2.5">
                  {!settlementPlan || settlementPlan.transfers.length === 0 ? (
                    <li className={noticeClass('info', 'text-center')}>Everyone is settled up.</li>
                  ) : (
                    settlementPlan.transfers.map((t) => (
                      <li key={`${t.fromMemberId}-${t.toMemberId}`} className="flex items-center justify-between gap-3 rounded-xl border border-border p-3.5">
                        <span className="flex flex-wrap items-center gap-1.5 text-sm">
                          <span className="rounded-md bg-danger-soft px-2 py-0.5 font-semibold text-danger">{t.fromDisplayName}</span>
                          <span className="text-xs text-muted-foreground">pays</span>
                          <span className="rounded-md bg-success-soft px-2 py-0.5 font-semibold text-success">{t.toDisplayName}</span>
                        </span>
                        <span className="flex shrink-0 items-center gap-1.5 text-base font-bold tabular-nums text-success">
                          <Icon name="arrowRight" className="size-3.5 text-muted-foreground" />
                          {formatMoney(t.amountCents)}
                        </span>
                      </li>
                    ))
                  )}
                </ul>
              </section>
            </div>

            <section className={`${card} p-5 sm:p-6`}>
              <SectionHeader title="Ledger" subtitle="All recorded expenses, newest first.">
                <span className="shrink-0 rounded-full bg-muted px-2.5 py-1 text-xs font-semibold tabular-nums">Total: {formatMoney(totalSpentCents)}</span>
              </SectionHeader>

              <div className="mt-4 flex flex-col gap-2.5 lg:max-h-[42rem] lg:overflow-y-auto lg:pr-1">
                {deleteError && (
                  <p role="alert" className={noticeClass('danger')}>
                    {deleteError}
                  </p>
                )}

                {expenses.length === 0 && (
                  <div className={`${noticeClass('info')} flex flex-col items-center gap-2 py-8 text-center`}>
                    <Icon name="receipt" className="size-6 text-muted-foreground" />
                    <p>No expenses yet.</p>
                  </div>
                )}

                {[...expenses].reverse().map((ex) => {
                  const payerName = ex.payerDisplayName ?? memberName(ex.payerMemberId) ?? 'Unknown'
                  const canDelete = !!signedInUserId && !!ex.createdBy && ex.createdBy.toLowerCase() === signedInUserId.toLowerCase()
                  const confirming = confirmingDeleteId === ex.id
                  const deleting = deletingId === ex.id

                  return (
                    <article key={ex.id} className="flex flex-col gap-3 rounded-xl border border-border p-3.5 transition-shadow hover:shadow-card">
                      <div className="flex items-start justify-between gap-3">
                        <div className="flex min-w-0 gap-3">
                          <span aria-hidden="true" className="flex size-10 shrink-0 items-center justify-center rounded-lg bg-primary-soft text-primary">
                            <Icon name="receipt" />
                          </span>
                          <div className="min-w-0">
                            <p className="truncate text-sm font-semibold">{ex.description}</p>
                            <p className="mt-0.5 text-xs text-muted-foreground">
                              {`Paid by ${payerName}${ex.expenseDate ? ` • ${ex.expenseDate}` : ''}`}
                            </p>
                            {ex.splits && (
                              <p className="mt-0.5 text-xs text-muted-foreground">
                                {`Split: ${ex.splits
                                  .map((s) => `${memberName(s.memberId) ?? 'Former member'} ${formatMoney(s.shareCents)}`)
                                  .join(' · ')}`}
                              </p>
                            )}
                          </div>
                        </div>
                        <span className="shrink-0 text-base font-bold tabular-nums">{formatMoney(ex.amountCents)}</span>
                      </div>

                      {canDelete && !confirming && (
                        <Button
                          type="button"
                          variant="secondary"
                          onClick={() => {
                            setDeleteError(null)
                            setConfirmingDeleteId(ex.id)
                          }}
                          aria-label={`Delete expense ${ex.description}`}
                          className="w-full"
                        >
                          <Icon name="trash" />
                          Delete
                        </Button>
                      )}

                      {canDelete && confirming && (
                        <div role="group" aria-label={`Confirm deleting ${ex.description}`} className="flex flex-col gap-2 rounded-xl bg-danger-soft p-3 text-sm">
                          <p className="font-medium text-danger">Delete this expense? Everyone&apos;s balances will update.</p>
                          <div className="flex flex-wrap gap-2">
                            <Button type="button" variant="danger" disabled={deleting} onClick={() => void confirmDelete(ex.id)}>
                              {deleting ? 'Deleting…' : 'Yes, delete'}
                            </Button>
                            <Button type="button" variant="secondary" disabled={deleting} onClick={() => setConfirmingDeleteId(null)}>
                              Keep it
                            </Button>
                          </div>
                        </div>
                      )}
                    </article>
                  )
                })}
              </div>
            </section>
          </div>
        </>
      )}

      <ExpenseModal open={modalOpen} onClose={() => setModalOpen(false)} members={members} tripId={tripId} onCreated={() => void reloadAll()} />
    </main>
  )
}

const balanceTone = {
  owed: { label: 'Is owed', row: 'border-success/25 bg-success-soft', avatar: 'bg-surface text-success', pill: 'bg-surface text-success', amount: 'text-success' },
  owes: { label: 'Owes', row: 'border-danger/25 bg-danger-soft', avatar: 'bg-surface text-danger', pill: 'bg-surface text-danger', amount: 'text-danger' },
  settled: { label: 'Settled', row: 'border-border bg-surface', avatar: 'bg-muted text-muted-foreground', pill: 'bg-muted text-muted-foreground', amount: 'text-muted-foreground' },
} as const

function SectionHeader({ title, subtitle, children }: { title: string; subtitle: string; children?: React.ReactNode }) {
  return (
    <div className="flex items-start justify-between gap-3">
      <div>
        <h2 className="font-display text-lg font-bold tracking-tight">{title}</h2>
        <p className="text-sm text-muted-foreground">{subtitle}</p>
      </div>
      {children}
    </div>
  )
}

function StatCard({
  label,
  icon,
  value,
  note,
  tone,
}: {
  label: string
  icon: IconName
  value: string
  note: string
  tone?: 'success' | 'danger'
}) {
  return (
    <div className={`${card} flex flex-col gap-1 p-4 sm:p-5`}>
      <div className="flex items-start justify-between gap-2">
        <span className={kicker}>{label}</span>
        <Icon name={icon} className={`size-5 ${tone === 'success' ? 'text-success' : tone === 'danger' ? 'text-danger' : 'text-muted-foreground'}`} />
      </div>
      <p className={`font-display text-2xl font-bold tracking-tight tabular-nums ${tone === 'success' ? 'text-success' : tone === 'danger' ? 'text-danger' : ''}`}>{value}</p>
      <p className="text-xs text-muted-foreground">{note}</p>
    </div>
  )
}
