// US-009: working out who owes what for one expense. All money is whole cents.
//
// The API takes either no split fields (it splits equally among everyone) or
// splitMode "CUSTOM" with an exact number of cents for each person. Every share must be
// above zero and the shares must add up to the expense amount. People left out owe nothing.

export type SplitMember = { id: string; name: string };
export type SplitShare = { memberId: string; shareCents: number };

/** Fields to add to the create-expense request. Empty means "split equally among everyone". */
export type SplitPayload = { splitMode?: "CUSTOM"; splits?: SplitShare[] };

export type SplitPlan =
  | { ok: true; payload: SplitPayload; shares: SplitShare[] }
  | { ok: false; message: string };

function dollars(cents: number): string {
  return `$${Math.floor(cents / 100)}.${String(cents % 100).padStart(2, "0")}`;
}

/** "12", "12.5" and "12.50" become cents. Anything else (letters, three decimals, negatives) is null. */
export function parseCents(input: string): number | null {
  const text = input.trim();
  if (!/^(\d+(\.\d{0,2})?|\.\d{1,2})$/.test(text)) return null;
  const [whole = "", fraction = ""] = text.split(".");
  const cents = Number(whole || "0") * 100 + Number(fraction.padEnd(2, "0") || "0");
  return Number.isSafeInteger(cents) ? cents : null;
}

/**
 * Divides the amount equally. Any leftover cents go to the payer when they are in the list
 * (otherwise to the first person), so the shares always add up to the amount exactly.
 */
export function equalShares(
  amountCents: number,
  memberIds: string[],
  payerId: string,
): SplitShare[] {
  const count = memberIds.length;
  if (count === 0) return [];
  const base = Math.floor(amountCents / count);
  const remainder = amountCents - base * count;
  const remainderTo = memberIds.includes(payerId) ? payerId : memberIds[0];
  return memberIds.map((memberId) => ({
    memberId,
    shareCents: memberId === remainderTo ? base + remainder : base,
  }));
}

/** Equal split among everyone except `excludedIds`. */
export function planEqualSplit(
  amountCents: number,
  members: SplitMember[],
  excludedIds: string[],
  payerId: string,
): SplitPlan {
  const included = members.filter((m) => !excludedIds.includes(m.id));
  if (included.length === 0) {
    return { ok: false, message: "Pick at least one person to split with." };
  }
  if (amountCents < included.length) {
    return {
      ok: false,
      message: `That amount is too small to split between ${included.length} people.`,
    };
  }
  const shares = equalShares(
    amountCents,
    included.map((m) => m.id),
    payerId,
  );
  const everyone = included.length === members.length;
  return { ok: true, shares, payload: everyone ? {} : { splitMode: "CUSTOM", splits: shares } };
}

/**
 * Exact amount per person. A blank or 0.00 box means that person is left out.
 * `money` formats cents for the messages (defaults to "$12.50").
 */
export function planCustomSplit(
  amountCents: number,
  members: SplitMember[],
  amounts: Record<string, string>,
  money: (cents: number) => string = dollars,
): SplitPlan {
  const shares: SplitShare[] = [];
  for (const member of members) {
    const typed = (amounts[member.id] ?? "").trim();
    if (typed === "") continue;
    const cents = parseCents(typed);
    if (cents === null) {
      return { ok: false, message: `Enter ${member.name}'s amount like 12.50.` };
    }
    if (cents > 0) shares.push({ memberId: member.id, shareCents: cents });
  }
  if (shares.length === 0) {
    return { ok: false, message: "Enter an amount for at least one person." };
  }
  const total = shares.reduce((sum, s) => sum + s.shareCents, 0);
  if (total !== amountCents) {
    return {
      ok: false,
      message: `The amounts add up to ${money(total)} but the expense is ${money(amountCents)}.`,
    };
  }
  return { ok: true, shares, payload: { splitMode: "CUSTOM", splits: shares } };
}
