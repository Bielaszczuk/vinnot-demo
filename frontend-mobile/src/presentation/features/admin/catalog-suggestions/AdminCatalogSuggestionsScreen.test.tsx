import { cleanup, fireEvent, render } from "@testing-library/react-native";
import type { CatalogSuggestion } from "@/domain/admin/catalogSuggestion";
import { AdminCatalogSuggestionsScreen } from "./AdminCatalogSuggestionsScreen";

const mockViewModel = jest.fn();
jest.mock("./useAdminCatalogSuggestionsViewModel", () => ({
  useAdminCatalogSuggestionsViewModel: () => mockViewModel(),
}));
const mockT = (key: string, options?: Record<string, unknown>) => (options?.name ? `${key}:${options.name}` : key);
jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: mockT, i18n: { language: "es-AR" } }) }));
jest.mock("expo-router", () => ({ useRouter: () => ({ back: jest.fn() }) }));
jest.mock("react-native-safe-area-context", () => ({ useSafeAreaInsets: () => ({ top: 0, bottom: 0 }) }));
jest.mock("@/presentation/components/layout", () => ({ AppHeader: () => null }));
jest.mock("../AdminPageHero", () => ({ AdminPageHero: () => null }));
jest.mock("../AdminPaginationBar", () => ({ AdminPaginationBar: () => null }));
jest.mock("./CatalogSuggestionChoice", () => ({
  CatalogSuggestionChoice: ({ error }: { error?: string }) => {
    const { Text } = jest.requireActual("react-native");
    return <Text>{`choice-picker${error ? `:${error}` : ""}`}</Text>;
  },
}));
afterEach(cleanup);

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

function viewModel(overrides: Record<string, unknown> = {}) {
  const items = (overrides.items as CatalogSuggestion[] | undefined) ?? [];
  return {
    t: mockT,
    page: 0,
    setPage: jest.fn(),
    totalPages: 1,
    list: { currentData: { items, totalItems: items.length }, refetch: jest.fn() },
    items,
    busyId: null,
    isOutdated: () => false,
    approve: jest.fn(),
    reject: jest.fn(),
    openWine: jest.fn(),
    openSource: jest.fn(),
    formatDate: () => "17/11/2026",
    picker: {
      suggestion: null,
      choice: null,
      setChoice: jest.fn(),
      country: null,
      setCountry: jest.fn(),
      error: null,
      busy: false,
      close: jest.fn(),
      confirm: jest.fn(),
    },
    ...overrides,
  };
}

const region = suggestion({});
const grapes = suggestion({
  id: "s2",
  field: "GRAPES",
  wineryName: null,
  proposedValue: "Malbec, Syrah",
  proposedValues: ["Malbec", "Syrah"],
  confidence: "MEDIUM",
  catalogMatch: null,
});
const country = suggestion({ id: "s3", field: "COUNTRY", proposedValue: "Argentina", proposedValues: [], catalogMatch: null });

it("lists each pending suggestion with its wine, field, values, confidence, date and catalog match", () => {
  mockViewModel.mockReturnValue(viewModel({ items: [region, grapes, country] }));
  const view = render(<AdminCatalogSuggestionsScreen />);
  expect(view.getAllByText("Gran Reserva")).toHaveLength(3);
  expect(view.getAllByText("Famiglia Furfaro")).toHaveLength(2);
  expect(view.getByText("admin.catalogSuggestions.noWinery")).toBeTruthy();
  expect(view.getByText("admin.catalogSuggestions.fields.REGION")).toBeTruthy();
  expect(view.getByText("Malbec, Syrah")).toBeTruthy();
  expect(view.getAllByText("admin.catalogSuggestions.confidence.HIGH · 17/11/2026")).toHaveLength(2);
  expect(view.getByText("admin.catalogSuggestions.confidence.MEDIUM · 17/11/2026")).toBeTruthy();
  expect(view.getByText("admin.catalogSuggestions.matched:Valle de Uco")).toBeTruthy();
  expect(view.getByText("admin.catalogSuggestions.noMatch")).toBeTruthy();
  expect(view.getByText("admin.catalogSuggestions.chooseAndApprove")).toBeTruthy();
});

it("shows a blend with each share, an altitude range with its label, and every verified source as a link", () => {
  const blend = suggestion({
    id: "s4",
    field: "GRAPES",
    proposedValue: "Merlot, Pinot Noir",
    proposedValues: ["Merlot", "Pinot Noir"],
    proposedComposition: [{ grape: "Merlot", percent: 70 }, { grape: "Pinot Noir", percent: 30 }],
    sources: [
      { url: "https://patagoniawines.example/red-blend", title: "Piedra Parada Red Blend" },
      { url: "https://www.vinos.example/piedra-parada", title: null },
    ],
    catalogMatch: null,
  });
  const altitude = suggestion({
    id: "s5",
    field: "ALTITUDE",
    proposedValue: "1100-1300",
    proposedValues: [],
    proposedAltitude: { minMeters: 1100, maxMeters: 1300 },
    catalogMatch: null,
  });
  const vm = viewModel({ items: [blend, altitude] });
  mockViewModel.mockReturnValue(vm);
  const view = render(<AdminCatalogSuggestionsScreen />);
  expect(view.getByText("70% Merlot · 30% Pinot Noir")).toBeTruthy();
  expect(view.getByText("admin.catalogSuggestions.fields.ALTITUDE")).toBeTruthy();
  expect(view.getByText("1.100–1.300 m")).toBeTruthy();
  expect(view.queryByText("admin.catalogSuggestions.noMatch")).toBeNull();
  expect(view.queryByText("admin.catalogSuggestions.chooseAndApprove")).toBeNull();
  expect(view.getAllByText("admin.catalogSuggestions.sources")).toHaveLength(2);
  fireEvent.press(view.getByRole("link", { name: "Piedra Parada Red Blend" }));
  expect(vm.openSource).toHaveBeenCalledWith("https://patagoniawines.example/red-blend");
  fireEvent.press(view.getByRole("link", { name: "vinos.example" }));
  expect(vm.openSource).toHaveBeenLastCalledWith("https://www.vinos.example/piedra-parada");
  fireEvent.press(view.getAllByText("admin.catalogSuggestions.approve")[1]!);
  expect(vm.approve).toHaveBeenCalledWith(altitude);
});

it("opens the wine, approves and rejects from the row", () => {
  const vm = viewModel({ items: [region] });
  mockViewModel.mockReturnValue(vm);
  const view = render(<AdminCatalogSuggestionsScreen />);
  fireEvent.press(view.getByLabelText("admin.catalogSuggestions.openWine: Gran Reserva"));
  expect(vm.openWine).toHaveBeenCalledWith(region);
  fireEvent.press(view.getByText("admin.catalogSuggestions.approve"));
  expect(vm.approve).toHaveBeenCalledWith(region);
  fireEvent.press(view.getByText("admin.catalogSuggestions.reject"));
  expect(vm.reject).toHaveBeenCalledWith(region);
});

it("tells that an outdated suggestion can only be rejected", () => {
  const vm = viewModel({ items: [region], isOutdated: (id: string) => id === "s1" });
  mockViewModel.mockReturnValue(vm);
  const view = render(<AdminCatalogSuggestionsScreen />);
  expect(view.getByText("admin.catalogSuggestions.outdatedNotice")).toBeTruthy();
  fireEvent.press(view.getByText("admin.catalogSuggestions.approve"));
  expect(vm.approve).not.toHaveBeenCalled();
});

it("asks for a catalog entry in a sheet and approves with it", () => {
  const vm = viewModel({
    items: [country],
    picker: { ...viewModel().picker, suggestion: country, error: "admin.catalogSuggestions.choiceRequired" },
  });
  mockViewModel.mockReturnValue(vm);
  const view = render(<AdminCatalogSuggestionsScreen />);
  expect(view.getByText("admin.catalogSuggestions.pickerTitle")).toBeTruthy();
  expect(view.getByText("admin.catalogSuggestions.proposed:Argentina")).toBeTruthy();
  expect(view.getByText("choice-picker:admin.catalogSuggestions.choiceRequired")).toBeTruthy();
  fireEvent.press(view.getByText("admin.catalogSuggestions.approveWithChoice"));
  expect(vm.picker.confirm).toHaveBeenCalled();
});

it("shows the empty queue and a failed queue", () => {
  const { Image } = jest.requireActual("expo-image");
  const { illustrations } = jest.requireActual("@/shared/illustrations");
  mockViewModel.mockReturnValue(viewModel());
  const empty = render(<AdminCatalogSuggestionsScreen />);
  expect(empty.getByText("admin.catalogSuggestions.emptyTitle")).toBeTruthy();
  empty.unmount();
  mockViewModel.mockReturnValue(viewModel({ list: { isError: true, error: { status: 503 }, refetch: jest.fn() } }));
  const failed = render(<AdminCatalogSuggestionsScreen />);
  expect(failed.UNSAFE_getByType(Image).props.source).toBe(illustrations.unavailable);
});
