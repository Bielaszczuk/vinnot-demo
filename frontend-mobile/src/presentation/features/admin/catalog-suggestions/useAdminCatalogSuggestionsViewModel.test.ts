import { act, renderHook } from "@testing-library/react-native";
import type { CatalogSuggestion } from "@/domain/admin/catalogSuggestion";
import { useAdminCatalogSuggestionsViewModel } from "./useAdminCatalogSuggestionsViewModel";

const mockApprove = { mutateAsync: jest.fn(), isPending: false };
const mockReject = { mutateAsync: jest.fn(), isPending: false };
const mockShowError = jest.fn();
const mockShowSuccess = jest.fn();
const mockPush = jest.fn();
const mockQuery = jest.fn();
const mockOpenLink = jest.fn();
jest.mock("react-i18next", () => ({
  useTranslation: () => ({ t: (key: string) => key, i18n: { language: "es-AR", resolvedLanguage: "es-AR" } }),
}));
jest.mock("expo-router", () => ({ useRouter: () => ({ push: mockPush }) }));
jest.mock("@/presentation/providers/ToastProvider", () => ({
  useToast: () => ({ showError: mockShowError, showSuccess: mockShowSuccess }),
}));
jest.mock("@/presentation/hooks/useExternalLink", () => ({ useExternalLink: () => mockOpenLink }));
jest.mock("@/presentation/store/api", () => ({
  useTypedQuery: (input: unknown) => mockQuery(input),
}));
jest.mock("@/presentation/store/mutationAdapter", () => ({
  ...jest.requireActual("@/presentation/store/mutationAdapter"),
  useOperationMutation: (factory: (arg: { id: string }) => { key: string }) =>
    factory({ id: "probe" }).key === "admin.catalogSuggestions.approve" ? mockApprove : mockReject,
}));

function suggestion(overrides: Partial<CatalogSuggestion>): CatalogSuggestion {
  return {
    id: "s1",
    wineId: "w1",
    wineName: "Gran Reserva",
    wineryName: "Famiglia Furfaro",
    field: "REGION",
    proposedValue: "Valle de Uco",
    proposedValues: ["Valle de Uco"],
    proposedComposition: null,
    proposedAltitude: null,
    sources: [{ url: "https://bodega.example/gran-reserva", title: null }],
    confidence: "HIGH",
    status: "PENDING",
    catalogMatch: { id: "r1", name: "Valle de Uco" },
    createdAt: "2026-11-17T10:00:00Z",
    reviewedAt: null,
    ...overrides,
  };
}

const matched = suggestion({});
const unmatched = suggestion({ id: "s2", field: "COUNTRY", proposedValue: "Argentina", proposedValues: [], catalogMatch: null });
const grapes = suggestion({ id: "s3", field: "GRAPES", proposedValue: "Malbec", proposedValues: ["Malbec"], catalogMatch: null });
const refused = (code: string) => Object.assign(new Error(code), { code });

function setList(items: CatalogSuggestion[], totalItems = items.length) {
  mockQuery.mockReturnValue({ currentData: { items, totalItems }, data: { items, totalItems }, refetch: jest.fn() });
}

beforeEach(() => {
  jest.clearAllMocks();
  mockApprove.mutateAsync.mockResolvedValue(undefined);
  mockReject.mutateAsync.mockResolvedValue(undefined);
  setList([matched, unmatched, grapes]);
});

it("pages the pending queue from the first page", () => {
  setList([matched], 45);
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  expect(mockQuery).toHaveBeenCalledWith({ key: "admin.catalogSuggestions.list", params: { page: 0, size: 20 } });
  expect(result.current.items).toEqual([matched]);
  expect(result.current.totalPages).toBe(3);
});

it("approves a matched suggestion at once and removes its row", async () => {
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  await act(async () => result.current.approve(matched));
  expect(mockApprove.mutateAsync).toHaveBeenCalledWith({ id: "s1", wineId: "w1", catalogId: null });
  expect(mockShowSuccess).toHaveBeenCalledWith("admin.catalogSuggestions.approved");
  expect(result.current.items.map((item) => item.id)).toEqual(["s2", "s3"]);
});

it("approves grapes without a catalog choice", async () => {
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  await act(async () => result.current.approve(grapes));
  expect(mockApprove.mutateAsync).toHaveBeenCalledWith({ id: "s3", wineId: "w1", catalogId: null });
  expect(result.current.picker.suggestion).toBeNull();
});

it("approves a vineyard altitude without a catalog choice", async () => {
  const altitude = suggestion({
    id: "s4",
    field: "ALTITUDE",
    proposedValue: "1100-1300",
    proposedValues: [],
    proposedAltitude: { minMeters: 1100, maxMeters: 1300 },
    catalogMatch: null,
  });
  setList([altitude]);
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  await act(async () => result.current.approve(altitude));
  expect(mockApprove.mutateAsync).toHaveBeenCalledWith({ id: "s4", wineId: "w1", catalogId: null });
  expect(result.current.picker.suggestion).toBeNull();
  expect(result.current.items).toEqual([]);
});

it("asks for a catalog entry before approving an unmatched country", async () => {
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  await act(async () => result.current.approve(unmatched));
  expect(mockApprove.mutateAsync).not.toHaveBeenCalled();
  expect(result.current.picker.suggestion?.id).toBe("s2");
  await act(async () => result.current.picker.confirm());
  expect(mockApprove.mutateAsync).not.toHaveBeenCalled();
  expect(result.current.picker.error).toBe("admin.catalogSuggestions.choiceRequired");
  act(() => result.current.picker.setChoice({ id: "c1", label: "Argentina" }));
  expect(result.current.picker.error).toBeNull();
  await act(async () => result.current.picker.confirm());
  expect(mockApprove.mutateAsync).toHaveBeenCalledWith({ id: "s2", wineId: "w1", catalogId: "c1" });
  expect(result.current.picker.suggestion).toBeNull();
  expect(result.current.items.map((item) => item.id)).toEqual(["s1", "s3"]);
});

it("clears the chosen region when the picker country changes, and starts clean on close", () => {
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  act(() => {
    void result.current.approve(suggestion({ id: "s4", catalogMatch: null }));
  });
  act(() => result.current.picker.setChoice({ id: "r9", label: "Tupungato" }));
  act(() => result.current.picker.setCountry({ id: "c1", label: "Argentina" }));
  expect(result.current.picker.country?.id).toBe("c1");
  expect(result.current.picker.choice).toBeNull();
  act(() => result.current.picker.close());
  expect(result.current.picker.suggestion).toBeNull();
  expect(result.current.picker.country).toBeNull();
});

it("rejects a suggestion and removes its row", async () => {
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  await act(async () => result.current.reject(matched));
  expect(mockReject.mutateAsync).toHaveBeenCalledWith({ id: "s1", wineId: "w1" });
  expect(mockShowSuccess).toHaveBeenCalledWith("admin.catalogSuggestions.rejected");
  expect(result.current.items.map((item) => item.id)).toEqual(["s2", "s3"]);
});

it("keeps an outdated suggestion, says the wine already has the data and offers only rejecting", async () => {
  mockApprove.mutateAsync.mockRejectedValueOnce(refused("CATALOG_SUGGESTION_OUTDATED"));
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  await act(async () => result.current.approve(matched));
  expect(mockShowError).toHaveBeenCalledWith("admin.catalogSuggestions.errors.outdated");
  expect(result.current.items.map((item) => item.id)).toContain("s1");
  expect(result.current.isOutdated("s1")).toBe(true);
  expect(result.current.isOutdated("s2")).toBe(false);
});

it("opens the picker when the backend cannot resolve the proposed entry", async () => {
  mockApprove.mutateAsync.mockRejectedValueOnce(refused("CATALOG_SUGGESTION_UNRESOLVED"));
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  await act(async () => result.current.approve(matched));
  expect(mockShowError).toHaveBeenCalledWith("admin.catalogSuggestions.errors.unresolved");
  expect(result.current.picker.suggestion?.id).toBe("s1");
  expect(result.current.picker.error).toBe("admin.catalogSuggestions.errors.unresolved");
});

it("shows an invalid choice under the picker and keeps it open", async () => {
  mockApprove.mutateAsync.mockRejectedValueOnce(refused("INVALID_CATALOG_SUGGESTION_CHOICE"));
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  act(() => {
    void result.current.approve(unmatched);
  });
  act(() => result.current.picker.setChoice({ id: "c9", label: "Chile" }));
  await act(async () => result.current.picker.confirm());
  expect(mockShowError).toHaveBeenCalledWith("admin.catalogSuggestions.errors.invalidChoice");
  expect(result.current.picker.suggestion?.id).toBe("s2");
  expect(result.current.picker.error).toBe("admin.catalogSuggestions.errors.invalidChoice");
});

it("drops a suggestion someone else already reviewed", async () => {
  mockReject.mutateAsync.mockRejectedValueOnce(refused("CATALOG_SUGGESTION_ALREADY_REVIEWED"));
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  await act(async () => result.current.reject(matched));
  expect(mockShowError).toHaveBeenCalledWith("admin.catalogSuggestions.errors.alreadyReviewed");
  expect(result.current.items.map((item) => item.id)).toEqual(["s2", "s3"]);
});

it("keeps the row and says so when the decision fails for another reason", async () => {
  mockReject.mutateAsync.mockRejectedValueOnce(new Error("offline"));
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  await act(async () => result.current.reject(matched));
  expect(mockShowError).toHaveBeenCalledWith("admin.catalogSuggestions.errors.generic");
  expect(result.current.items).toHaveLength(3);
});

it("goes back a page when the last row of a later page is decided", async () => {
  setList([matched], 21);
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  act(() => result.current.setPage(1));
  await act(async () => result.current.reject(matched));
  expect(result.current.page).toBe(0);
});

it("ignores a second decision while one is in flight", async () => {
  let finish: () => void = () => undefined;
  mockReject.mutateAsync.mockReturnValueOnce(new Promise<void>((resolve) => (finish = resolve)));
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  let first: Promise<void> = Promise.resolve();
  act(() => {
    first = result.current.reject(matched);
  });
  expect(result.current.busyId).toBe("s1");
  await act(async () => result.current.approve(grapes));
  expect(mockApprove.mutateAsync).not.toHaveBeenCalled();
  await act(async () => {
    finish();
    await first;
  });
  expect(result.current.busyId).toBeNull();
});

it("opens the wine of a suggestion", () => {
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  act(() => result.current.openWine(matched));
  expect(mockPush).toHaveBeenCalledWith({ pathname: "/(app)/(tabs)/wines/[id]", params: { id: "w1" } });
});

it("opens a verified source with the safe external link helper", async () => {
  mockOpenLink.mockResolvedValue(true);
  const { result } = renderHook(() => useAdminCatalogSuggestionsViewModel());
  await act(async () => {
    await result.current.openSource("https://bodega.example/gran-reserva");
  });
  expect(mockOpenLink).toHaveBeenCalledWith("https://bodega.example/gran-reserva");
});
