import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { AxiosError, AxiosHeaders } from "axios";
import { api } from "@/lib/api";
import PhotosPage from "./page";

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
const del = api.delete as jest.Mock;

const photo = (name: string, uploadedBy: string | null, minutesAgo = 0) => ({
  objectKey: `trips/trip-1/photos/${uploadedBy}/${name}`,
  fileName: name,
  contentType: "image/jpeg",
  sizeBytes: 1000,
  uploadedAt: new Date(Date.now() - minutesAgo * 60_000).toISOString(),
  viewUrl: `https://files.example/${name}`,
  downloadUrl: `https://files.example/${name}?download`,
  uploadedBy,
});

function httpError(status: number) {
  return new AxiosError("Request failed", String(status), undefined, undefined, {
    status,
    statusText: "",
    headers: {},
    config: { headers: new AxiosHeaders() },
    data: { status },
  });
}

beforeEach(() => {
  get.mockReset();
  del.mockReset();
  mockUserId = null;
});

async function openPhoto(name: string) {
  await userEvent.click(await screen.findByRole("button", { name: `Open ${name}` }));
}

// The gallery refreshes the shared photo list used by the trip cards, so it needs a query client.
function renderPage() {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <PhotosPage />
    </QueryClientProvider>,
  );
}

describe("PhotosPage deleting a photo", () => {
  it("shows Delete only on photos the signed-in user added", async () => {
    mockUserId = "user-1";
    get.mockResolvedValue({ data: [photo("mine.jpg", "user-1"), photo("theirs.jpg", "user-2", 5)] });
    renderPage();

    await openPhoto("mine.jpg");
    expect(screen.getByRole("button", { name: "Delete mine.jpg" })).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Close photo viewer" }));
    await openPhoto("theirs.jpg");
    expect(screen.queryByRole("button", { name: /^Delete / })).not.toBeInTheDocument();
  });

  it("shows no Delete when nobody is signed in or the uploader is unknown", async () => {
    mockUserId = "user-1";
    get.mockResolvedValue({ data: [photo("old.jpg", null)] });
    renderPage();

    await openPhoto("old.jpg");
    expect(screen.queryByRole("button", { name: /^Delete / })).not.toBeInTheDocument();
  });

  it("asks first, and Keep it leaves the photo alone", async () => {
    mockUserId = "user-1";
    get.mockResolvedValue({ data: [photo("mine.jpg", "user-1")] });
    renderPage();

    await openPhoto("mine.jpg");
    await userEvent.click(screen.getByRole("button", { name: "Delete mine.jpg" }));
    expect(screen.getByText("Delete this photo for everyone on the trip?")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Keep it" }));
    expect(del).not.toHaveBeenCalled();
    expect(screen.getByRole("button", { name: "Delete mine.jpg" })).toBeInTheDocument();
  });

  it("deletes after confirming, closes the viewer and removes the photo from the gallery", async () => {
    mockUserId = "user-1";
    get.mockResolvedValue({ data: [photo("mine.jpg", "user-1"), photo("theirs.jpg", "user-2", 5)] });
    del.mockResolvedValue({});
    renderPage();

    await openPhoto("mine.jpg");
    await userEvent.click(screen.getByRole("button", { name: "Delete mine.jpg" }));
    await userEvent.click(screen.getByRole("button", { name: "Yes, delete" }));

    await waitFor(() =>
      expect(del).toHaveBeenCalledWith("/trips/trip-1/media", {
        params: { objectKey: "trips/trip-1/photos/user-1/mine.jpg" },
      }),
    );
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(screen.queryByRole("button", { name: "Open mine.jpg" })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Open theirs.jpg" })).toBeInTheDocument();
  });

  it("explains a refusal in plain language and keeps the photo", async () => {
    mockUserId = "user-1";
    get.mockResolvedValue({ data: [photo("mine.jpg", "user-1")] });
    del.mockRejectedValue(httpError(403));
    renderPage();

    await openPhoto("mine.jpg");
    await userEvent.click(screen.getByRole("button", { name: "Delete mine.jpg" }));
    await userEvent.click(screen.getByRole("button", { name: "Yes, delete" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Only the person who added this photo can delete it.",
    );
    expect(screen.getByRole("dialog")).toBeInTheDocument();
  });
});
