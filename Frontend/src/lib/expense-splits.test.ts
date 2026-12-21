import {
  equalShares,
  parseCents,
  planCustomSplit,
  planEqualSplit,
} from "./expense-splits";

const alice = { id: "m-1", name: "Alice" };
const bob = { id: "m-2", name: "Bob" };
const cara = { id: "m-3", name: "Cara" };
const members = [alice, bob, cara];

describe("parseCents", () => {
  it.each([
    ["12", 1200],
    ["12.5", 1250],
    ["12.50", 1250],
    ["12.", 1200],
    [".5", 50],
    ["0.00", 0],
    ["  7.05 ", 705],
  ])("reads %j as %i cents", (input, cents) => {
    expect(parseCents(input)).toBe(cents);
  });

  it.each(["", " ", "abc", "-5", "1,50", "12.345", "1e2", "$5", "."])(
    "rejects %j",
    (input) => {
      expect(parseCents(input)).toBeNull();
    },
  );
});

describe("equalShares", () => {
  it("gives the leftover cents to the payer and always adds up to the amount", () => {
    const shares = equalShares(1001, ["m-1", "m-2", "m-3"], "m-2");
    expect(shares).toEqual([
      { memberId: "m-1", shareCents: 333 },
      { memberId: "m-2", shareCents: 335 },
      { memberId: "m-3", shareCents: 333 },
    ]);
    expect(shares.reduce((sum, s) => sum + s.shareCents, 0)).toBe(1001);
  });

  it("gives the leftover cents to the first person when the payer is not in the list", () => {
    const shares = equalShares(1001, ["m-1", "m-2"], "m-9");
    expect(shares).toEqual([
      { memberId: "m-1", shareCents: 501 },
      { memberId: "m-2", shareCents: 500 },
    ]);
  });

  it("returns nothing for an empty list", () => {
    expect(equalShares(500, [], "m-1")).toEqual([]);
  });
});

describe("planEqualSplit", () => {
  it("sends no split fields when everyone is included, so the server splits it", () => {
    const plan = planEqualSplit(1001, members, [], "m-1");
    expect(plan).toMatchObject({ ok: true, payload: {} });
    expect(plan.ok && plan.shares.map((s) => s.shareCents)).toEqual([335, 333, 333]);
  });

  it("sends exact amounts when someone is left out", () => {
    const plan = planEqualSplit(1001, members, ["m-3"], "m-1");
    expect(plan).toEqual({
      ok: true,
      shares: [
        { memberId: "m-1", shareCents: 501 },
        { memberId: "m-2", shareCents: 500 },
      ],
      payload: {
        splitMode: "CUSTOM",
        splits: [
          { memberId: "m-1", shareCents: 501 },
          { memberId: "m-2", shareCents: 500 },
        ],
      },
    });
  });

  it("allows the payer to be left out", () => {
    const plan = planEqualSplit(1000, members, ["m-1"], "m-1");
    expect(plan.ok && plan.shares).toEqual([
      { memberId: "m-2", shareCents: 500 },
      { memberId: "m-3", shareCents: 500 },
    ]);
  });

  it("explains when nobody is picked", () => {
    expect(planEqualSplit(1000, members, ["m-1", "m-2", "m-3"], "m-1")).toEqual({
      ok: false,
      message: "Pick at least one person to split with.",
    });
  });

  it("explains when the amount is too small to give everyone a cent", () => {
    expect(planEqualSplit(2, members, [], "m-1")).toEqual({
      ok: false,
      message: "That amount is too small to split between 3 people.",
    });
  });
});

describe("planCustomSplit", () => {
  it("builds exact shares and leaves out blank and 0.00 boxes", () => {
    const plan = planCustomSplit(4550, members, { "m-1": "30", "m-2": "15.50", "m-3": "0.00" });
    expect(plan).toEqual({
      ok: true,
      shares: [
        { memberId: "m-1", shareCents: 3000 },
        { memberId: "m-2", shareCents: 1550 },
      ],
      payload: {
        splitMode: "CUSTOM",
        splits: [
          { memberId: "m-1", shareCents: 3000 },
          { memberId: "m-2", shareCents: 1550 },
        ],
      },
    });
  });

  it("explains when the amounts do not add up", () => {
    expect(planCustomSplit(4550, members, { "m-1": "30", "m-2": "10" })).toEqual({
      ok: false,
      message: "The amounts add up to $40.00 but the expense is $45.50.",
    });
  });

  it("uses the formatter it is given for the amounts in messages", () => {
    const plan = planCustomSplit(4550, members, { "m-1": "10" }, (c) => `${c} cents`);
    expect(plan).toEqual({
      ok: false,
      message: "The amounts add up to 1000 cents but the expense is 4550 cents.",
    });
  });

  it("names the person whose amount is not a valid number", () => {
    expect(planCustomSplit(1000, members, { "m-2": "ten" })).toEqual({
      ok: false,
      message: "Enter Bob's amount like 12.50.",
    });
  });

  it("asks for at least one amount", () => {
    expect(planCustomSplit(1000, members, {})).toEqual({
      ok: false,
      message: "Enter an amount for at least one person.",
    });
  });
});
