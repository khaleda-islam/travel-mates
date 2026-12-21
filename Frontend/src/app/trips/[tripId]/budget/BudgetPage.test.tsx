import {
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { AxiosError, AxiosHeaders } from "axios";
import { api } from "@/lib/api";
import BudgetPage from "./page";

jest.mock("@/lib/api", () => ({
  api: { get: jest.fn(), post: jest.fn(), delete: jest.fn() },
}));
let mockUserId: string | null = null;
jest.mock("@/lib/auth-token", () => ({
  getToken: () => null,
  currentUserId: () => mockUserId,
}));
jest.mock("next/navigation", () => ({
  useParams: () => ({ tripId: "trip-1" }),
}));

const get = api.get as jest.Mock;
const post = api.post as jest.Mock;
const del = api.delete as jest.Mock;

const sampleBalances = {
  tripId: "trip-1",
  totalNetBalanceCents: 0,
  balances: [
    {
      memberId: "m-1",
      displayName: "Alice",
      netBalanceCents: 5000,
      status: "OWED",
    },
    {
      memberId: "m-2",
      displayName: "Bob",
      netBalanceCents: -5000,
      status: "OWES",
    },
  ],
};

const sampleExpenses = {
  content: [
    {
      id: "exp-1",
      tripId: "trip-1",
      description: "Groceries",
      amountCents: 10000,
      expenseDate: "2026-08-02",
      payerMemberId: "m-1",
      splits: [
        { memberId: "m-1", shareCents: 5000 },
        { memberId: "m-2", shareCents: 5000 },
      ],
    },
  ],
};

const sampleSettlements = {
  tripId: "trip-1",
  transferCount: 1,
  totalSettledCents: 5000,
  transfers: [
    {
      fromMemberId: "m-2",
      fromDisplayName: "Bob",
      toMemberId: "m-1",
      toDisplayName: "Alice",
      amountCents: 5000,
    },
  ],
};

function mockEndpoints(overrides?: {
  balances?: unknown;
  expenses?: unknown;
  settlements?: unknown;
}) {
  get.mockImplementation(async (url: string) => {
    if (url.endsWith("/balances")) {
      const b = overrides?.balances ?? sampleBalances;
      if (b instanceof Error) throw b;
      return { data: b };
    }
    if (url.endsWith("/expenses")) {
      const e = overrides?.expenses ?? sampleExpenses;
      if (e instanceof Error) throw e;
      return { data: e };
    }
    if (url.endsWith("/settlements")) {
      const s = overrides?.settlements ?? sampleSettlements;
      if (s instanceof Error) throw s;
      return { data: s };
    }
    throw new Error(`Unexpected GET ${url}`);
  });
}

function httpError(status: number, message = "Error") {
  return new AxiosError(message, String(status), undefined, undefined, {
    status,
    statusText: message,
    headers: {},
    config: { headers: new AxiosHeaders() },
    data: { status, message },
  });
}

beforeEach(() => {
  get.mockReset();
  post.mockReset();
  del.mockReset();
  mockUserId = null;
});

describe("BudgetPage (US-008, US-010, US-012 / T-020)", () => {
  it("renders net balances, recorded expenses, and greedy suggested settlements (US-012)", async () => {
    mockEndpoints();
    render(<BudgetPage />);

    expect(
      await screen.findByRole("heading", { name: "Suggested Settlements" }),
    ).toBeInTheDocument();

    // Balances section
    expect(screen.getByText("Is owed")).toBeInTheDocument();
    expect(screen.getByText("Owes")).toBeInTheDocument();

    // Ledger section resolves payer displayName from members
    expect(screen.getByText("Groceries")).toBeInTheDocument();
    expect(screen.getByText(/Paid by Alice • 2026-08-02/)).toBeInTheDocument();

    // Suggested Settlements card (US-012)
    const settlementsSection = screen
      .getByRole("heading", { name: "Suggested Settlements" })
      .closest("section")!;
    expect(
      within(settlementsSection).getByText("1 transfer"),
    ).toBeInTheDocument();
    expect(within(settlementsSection).getByText("Bob")).toBeInTheDocument();
    expect(within(settlementsSection).getByText("Alice")).toBeInTheDocument();
  });

  it('shows "Everyone is settled up." when transferCount is 0 (US-012)', async () => {
    mockEndpoints({
      balances: {
        tripId: "trip-1",
        totalNetBalanceCents: 0,
        balances: [
          {
            memberId: "m-1",
            displayName: "Alice",
            netBalanceCents: 0,
            status: "SETTLED",
          },
          {
            memberId: "m-2",
            displayName: "Bob",
            netBalanceCents: 0,
            status: "SETTLED",
          },
        ],
      },
      expenses: { content: [] },
      settlements: {
        tripId: "trip-1",
        transferCount: 0,
        totalSettledCents: 0,
        transfers: [],
      },
    });
    render(<BudgetPage />);

    expect(
      await screen.findByText("Everyone is settled up."),
    ).toBeInTheDocument();
    const settlementsSection = screen
      .getByRole("heading", { name: "Suggested Settlements" })
      .closest("section")!;
    expect(
      within(settlementsSection).getByText("0 transfers"),
    ).toBeInTheDocument();
    expect(screen.getByText("No expenses yet.")).toBeInTheDocument();
  });

  it("handles a 404 from /settlements gracefully without breaking balances or ledger", async () => {
    mockEndpoints({ settlements: httpError(404, "Not Found") });
    render(<BudgetPage />);

    expect(await screen.findByText("Groceries")).toBeInTheDocument();
    expect(screen.getByText("Everyone is settled up.")).toBeInTheDocument();
  });

  it("submits a new expense using the 5-field CreateExpenseRequest contract and reloads data", async () => {
    mockEndpoints();
    post.mockResolvedValue({ data: { id: "exp-2" } });
    render(<BudgetPage />);

    const addBtn = await screen.findByRole("button", { name: "Add expense" });
    await waitFor(() => expect(addBtn).not.toBeDisabled());
    await userEvent.click(addBtn);

    const dialog = screen.getByRole("dialog");
    fireEvent.change(within(dialog).getByLabelText("Description"), {
      target: { value: "  Park Pass  " },
    });
    fireEvent.change(within(dialog).getByLabelText("Amount"), {
      target: { value: "45.50" },
    });
    fireEvent.change(within(dialog).getByLabelText("Date"), {
      target: { value: "2026-08-03" },
    });
    fireEvent.change(within(dialog).getByLabelText("Paid by"), {
      target: { value: "m-2" },
    });

    await userEvent.click(
      within(dialog).getByRole("button", { name: "Add expense" }),
    );

    await waitFor(() => expect(post).toHaveBeenCalledTimes(1));
    expect(post).toHaveBeenCalledWith(
      "/trips/trip-1/expenses",
      expect.objectContaining({
        description: "Park Pass",
        amountCents: 4550,
        expenseDate: "2026-08-03",
        payerMemberId: "m-2",
        idempotencyKey: expect.any(String),
      }),
    );
    // Ensure old splitMemberIds field is not sent
    expect(post.mock.calls[0][1]).not.toHaveProperty("splitMemberIds");
  });

  it("reads every page of expenses so the total is never cut short", async () => {
    const expense = (n: number) => ({
      id: `exp-${n}`,
      description: `Item ${n}`,
      amountCents: 100,
      expenseDate: "2026-08-02",
      payerMemberId: "m-1",
    });
    mockEndpoints();
    const base = get.getMockImplementation()!;
    get.mockImplementation(async (url: string, config?: { params?: { page?: number } }) => {
      if (!url.endsWith("/expenses")) return base(url);
      const page = config?.params?.page ?? 0;
      const content =
        page === 0 ? Array.from({ length: 100 }, (_, i) => expense(i)) : [expense(100), expense(101)];
      return { data: { content, totalPages: 2, totalElements: 102 } };
    });
    render(<BudgetPage />);

    expect(await screen.findByText("Across 102 recorded expenses")).toBeInTheDocument();
    expect(screen.getByText("Total: CA$102.00")).toBeInTheDocument();
  });

  it("reuses the same request id when an expense is retried after a dropped connection", async () => {
    mockEndpoints();
    post
      .mockRejectedValueOnce(new AxiosError("Network Error"))
      .mockResolvedValueOnce({ data: { id: "exp-2" } });
    render(<BudgetPage />);

    const addBtn = await screen.findByRole("button", { name: "Add expense" });
    await waitFor(() => expect(addBtn).not.toBeDisabled());
    await userEvent.click(addBtn);
    const dialog = screen.getByRole("dialog");
    fireEvent.change(within(dialog).getByLabelText("Description"), { target: { value: "Taxi" } });
    fireEvent.change(within(dialog).getByLabelText("Amount"), { target: { value: "20" } });

    await userEvent.click(within(dialog).getByRole("button", { name: "Add expense" }));
    expect(await within(dialog).findByRole("alert")).toHaveTextContent("Check your connection");
    await userEvent.click(within(dialog).getByRole("button", { name: "Add expense" }));

    await waitFor(() => expect(post).toHaveBeenCalledTimes(2));
    expect(post.mock.calls[1][1].idempotencyKey).toBe(post.mock.calls[0][1].idempotencyKey);
  });

  it("explains missing details in the form instead of sending them", async () => {
    mockEndpoints();
    render(<BudgetPage />);

    const addBtn = await screen.findByRole("button", { name: "Add expense" });
    await waitFor(() => expect(addBtn).not.toBeDisabled());
    await userEvent.click(addBtn);
    const dialog = screen.getByRole("dialog");
    fireEvent.change(within(dialog).getByLabelText("Amount"), { target: { value: "1e3" } });
    await userEvent.click(within(dialog).getByRole("button", { name: "Add expense" }));

    expect(within(dialog).getByLabelText("Description")).toHaveAccessibleDescription(
      "Add a short description, like Groceries.",
    );
    expect(within(dialog).getByLabelText("Amount")).toHaveAccessibleDescription(
      "Enter the amount in dollars, like 45 or 45.50.",
    );
    expect(post).not.toHaveBeenCalled();
  });

  it("shows a plain-language alert when loading balances fails", async () => {
    mockEndpoints({ balances: httpError(403, "Not a member of this trip") });
    render(<BudgetPage />);

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Only members of this trip can see its budget.",
    );
    expect(screen.queryByText(/403/)).not.toBeInTheDocument();
  });
    it("shows plain-language balance labels, never the raw status codes (US-011 / T-019)", async () => {
    mockEndpoints({
      balances: {
        tripId: "trip-1",
        totalNetBalanceCents: 0,
        balances: [
          { memberId: "m-1", displayName: "Alice", netBalanceCents: 5000, status: "OWED" },
          { memberId: "m-2", displayName: "Bob", netBalanceCents: -5000, status: "OWES" },
          { memberId: "m-3", displayName: "Cara", netBalanceCents: 0, status: "SETTLED" },
        ],
      },
    });
    render(<BudgetPage />);

    expect(await screen.findByText("Is owed")).toBeInTheDocument();
    expect(screen.getByText("Owes")).toBeInTheDocument();
    expect(screen.getByText("Settled")).toBeInTheDocument();
    expect(screen.queryByText("OWED")).not.toBeInTheDocument();
    expect(screen.queryByText("OWES")).not.toBeInTheDocument();
    expect(screen.queryByText("SETTLED")).not.toBeInTheDocument();
  });

  describe("deleting an expense", () => {
    const withCreator = (createdBy: string) => ({
      content: [{ ...sampleExpenses.content[0], createdBy }],
    });

    it("shows Delete only on expenses the signed-in user added", async () => {
      mockUserId = "user-1";
      mockEndpoints({
        expenses: {
          content: [
            { ...sampleExpenses.content[0], id: "mine", description: "Mine", createdBy: "user-1" },
            { ...sampleExpenses.content[0], id: "theirs", description: "Theirs", createdBy: "user-2" },
          ],
        },
      });
      render(<BudgetPage />);

      expect(await screen.findByRole("button", { name: "Delete expense Mine" })).toBeInTheDocument();
      expect(screen.queryByRole("button", { name: "Delete expense Theirs" })).not.toBeInTheDocument();
    });

    it("shows no Delete button when nobody is signed in or the creator is unknown", async () => {
      mockUserId = null;
      mockEndpoints({ expenses: withCreator("user-1") });
      const { unmount } = render(<BudgetPage />);
      await screen.findByText("Groceries");
      expect(screen.queryByRole("button", { name: /Delete expense/ })).not.toBeInTheDocument();
      unmount();

      mockUserId = "user-1";
      mockEndpoints(); // sample expense has no createdBy
      render(<BudgetPage />);
      await screen.findByText("Groceries");
      expect(screen.queryByRole("button", { name: /Delete expense/ })).not.toBeInTheDocument();
    });

    it("asks first, and Keep it leaves the expense alone", async () => {
      mockUserId = "user-1";
      mockEndpoints({ expenses: withCreator("user-1") });
      render(<BudgetPage />);

      await userEvent.click(await screen.findByRole("button", { name: "Delete expense Groceries" }));
      expect(screen.getByText(/Delete this expense\?/)).toBeInTheDocument();

      await userEvent.click(screen.getByRole("button", { name: "Keep it" }));
      expect(del).not.toHaveBeenCalled();
      expect(screen.getByRole("button", { name: "Delete expense Groceries" })).toBeInTheDocument();
    });

    it("deletes after confirming and reloads the balances", async () => {
      mockUserId = "user-1";
      mockEndpoints({ expenses: withCreator("user-1") });
      del.mockResolvedValue({});
      render(<BudgetPage />);

      await userEvent.click(await screen.findByRole("button", { name: "Delete expense Groceries" }));
      const balanceCallsBefore = get.mock.calls.filter(([url]) => String(url).endsWith("/balances")).length;
      await userEvent.click(screen.getByRole("button", { name: "Yes, delete" }));

      await waitFor(() => expect(del).toHaveBeenCalledWith("/trips/trip-1/expenses/exp-1"));
      await waitFor(() =>
        expect(get.mock.calls.filter(([url]) => String(url).endsWith("/balances")).length).toBeGreaterThan(
          balanceCallsBefore,
        ),
      );
    });

    it("explains a refusal in plain language and keeps the expense", async () => {
      mockUserId = "user-1";
      mockEndpoints({ expenses: withCreator("user-1") });
      del.mockRejectedValue(httpError(403, "Forbidden"));
      render(<BudgetPage />);

      await userEvent.click(await screen.findByRole("button", { name: "Delete expense Groceries" }));
      await userEvent.click(screen.getByRole("button", { name: "Yes, delete" }));

      expect(await screen.findByRole("alert")).toHaveTextContent(
        "Only the person who added an expense can delete it.",
      );
      expect(screen.getByText("Groceries")).toBeInTheDocument();
    });
  });

  describe("splitting an expense (US-009)", () => {
    const threeMembers = {
      tripId: "trip-1",
      totalNetBalanceCents: 0,
      balances: [
        { memberId: "m-1", displayName: "Alice", netBalanceCents: 0, status: "SETTLED" },
        { memberId: "m-2", displayName: "Bob", netBalanceCents: 0, status: "SETTLED" },
        { memberId: "m-3", displayName: "Cara", netBalanceCents: 0, status: "SETTLED" },
      ],
    };

    async function openDialog(amount: string) {
      mockEndpoints({ balances: threeMembers, expenses: { content: [] } });
      post.mockResolvedValue({ data: { id: "exp-2" } });
      render(<BudgetPage />);

      const addBtn = await screen.findByRole("button", { name: "Add expense" });
      await waitFor(() => expect(addBtn).not.toBeDisabled());
      await userEvent.click(addBtn);

      const dialog = screen.getByRole("dialog");
      fireEvent.change(within(dialog).getByLabelText("Description"), {
        target: { value: "Dinner" },
      });
      fireEvent.change(within(dialog).getByLabelText("Amount"), {
        target: { value: amount },
      });
      return dialog;
    }

    const submitButton = (dialog: HTMLElement) =>
      within(dialog).getByRole("button", { name: "Add expense" });

    it("splits equally among everyone by default and sends no split fields", async () => {
      const dialog = await openDialog("10.01");

      expect(within(dialog).getByRole("radio", { name: "Split equally" })).toBeChecked();
      for (const name of ["Alice", "Bob", "Cara"]) {
        expect(within(dialog).getByRole("checkbox", { name })).toBeChecked();
      }
      // Each person's share is shown; the payer (Alice) gets the leftover cent.
      expect(within(dialog).getByText(/3\.35/)).toBeInTheDocument();
      expect(within(dialog).getAllByText(/3\.33/)).toHaveLength(2);

      await userEvent.click(submitButton(dialog));

      await waitFor(() => expect(post).toHaveBeenCalledTimes(1));
      const body = post.mock.calls[0][1];
      expect(body).toMatchObject({ amountCents: 1001, payerMemberId: "m-1" });
      expect(body).not.toHaveProperty("splitMode");
      expect(body).not.toHaveProperty("splits");
    });

    it("sends exact shares when someone is left out of an equal split", async () => {
      const dialog = await openDialog("10.01");

      await userEvent.click(within(dialog).getByRole("checkbox", { name: "Cara" }));
      expect(within(dialog).getByRole("checkbox", { name: "Cara" })).not.toBeChecked();

      await userEvent.click(submitButton(dialog));

      await waitFor(() => expect(post).toHaveBeenCalledTimes(1));
      expect(post.mock.calls[0][1]).toMatchObject({
        amountCents: 1001,
        splitMode: "CUSTOM",
        splits: [
          { memberId: "m-1", shareCents: 501 },
          { memberId: "m-2", shareCents: 500 },
        ],
      });
    });

    it("will not submit when nobody is picked and says why", async () => {
      const dialog = await openDialog("10.00");

      for (const name of ["Alice", "Bob", "Cara"]) {
        await userEvent.click(within(dialog).getByRole("checkbox", { name }));
      }

      expect(within(dialog).getByRole("status")).toHaveTextContent(
        "Pick at least one person to split with.",
      );
      expect(submitButton(dialog)).toBeDisabled();
      expect(post).not.toHaveBeenCalled();
    });

    it("sends the exact amounts typed for a custom split, leaving out empty boxes", async () => {
      const dialog = await openDialog("45.50");

      await userEvent.click(within(dialog).getByRole("radio", { name: "Custom amounts" }));
      fireEvent.change(within(dialog).getByLabelText("Alice"), { target: { value: "30" } });
      fireEvent.change(within(dialog).getByLabelText("Bob"), { target: { value: "15.50" } });

      expect(within(dialog).getByRole("status")).toHaveTextContent(/is assigned/);
      await userEvent.click(submitButton(dialog));

      await waitFor(() => expect(post).toHaveBeenCalledTimes(1));
      expect(post.mock.calls[0][1]).toMatchObject({
        amountCents: 4550,
        splitMode: "CUSTOM",
        splits: [
          { memberId: "m-1", shareCents: 3000 },
          { memberId: "m-2", shareCents: 1550 },
        ],
      });
    });

    it("blocks a custom split that does not add up to the amount", async () => {
      const dialog = await openDialog("45.50");

      await userEvent.click(within(dialog).getByRole("radio", { name: "Custom amounts" }));
      fireEvent.change(within(dialog).getByLabelText("Alice"), { target: { value: "30" } });
      fireEvent.change(within(dialog).getByLabelText("Bob"), { target: { value: "10" } });

      expect(within(dialog).getByRole("status")).toHaveTextContent(
        /The amounts add up to .*40\.00 but the expense is .*45\.50\./,
      );
      expect(submitButton(dialog)).toBeDisabled();
      expect(post).not.toHaveBeenCalled();
    });

    it("shows how each expense was split in the ledger", async () => {
      mockEndpoints();
      render(<BudgetPage />);

      expect(await screen.findByText(/^Split: Alice .*50\.00 · Bob .*50\.00$/)).toBeInTheDocument();
    });

    it("explains a refusal from the server in the dialog", async () => {
      const dialog = await openDialog("10.00");
      post.mockRejectedValue(httpError(400, "Every member in splits must be an active member of this trip."));

      await userEvent.click(within(dialog).getByRole("checkbox", { name: "Cara" }));
      await userEvent.click(submitButton(dialog));

      expect(await within(dialog).findByRole("alert")).toHaveTextContent(
        "Every member in splits must be an active member of this trip.",
      );
    });
  });
});
