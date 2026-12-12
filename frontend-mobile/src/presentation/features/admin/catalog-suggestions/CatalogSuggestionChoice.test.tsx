import { cleanup, render } from "@testing-library/react-native";
import { CatalogSuggestionChoice } from "./CatalogSuggestionChoice";

const mockPicker = jest.fn();
const mockRegions = jest.fn();
jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key, i18n: { language: "es-AR" } }) }));
jest.mock("@/presentation/components/forms/EntityPicker", () => ({
  EntityPicker: (props: unknown) => {
    mockPicker(props);
    return null;
  },
}));
jest.mock("@/presentation/hooks/queries/admin", () => ({
  useAdminCountries: () => ({ data: [{ id: "c1", code: "AR", name: "Argentina" }], isLoading: false }),
  useAdminRegions: (countryId: string | undefined) => mockRegions(countryId),
}));
afterEach(() => {
  cleanup();
  jest.clearAllMocks();
});
beforeEach(() => mockRegions.mockReturnValue({ data: [{ id: "r1", name: "Valle de Uco" }], isFetching: false }));

const handlers = { onCountryChange: jest.fn(), onChange: jest.fn() };

it("offers the catalog countries for a country suggestion", () => {
  render(<CatalogSuggestionChoice field="COUNTRY" country={null} value={null} error="required" {...handlers} />);
  expect(mockPicker).toHaveBeenCalledTimes(1);
  expect(mockPicker.mock.calls[0][0]).toMatchObject({
    label: "admin.catalogSuggestions.fields.COUNTRY",
    options: [{ id: "c1", label: "Argentina" }],
    error: "required",
  });
  expect(mockRegions).toHaveBeenCalledWith(undefined);
});

it("lists the regions of the chosen country, and waits for a country first", () => {
  render(<CatalogSuggestionChoice field="REGION" country={null} value={null} {...handlers} />);
  expect(mockPicker.mock.calls[1][0]).toMatchObject({
    placeholder: "admin.catalogSuggestions.chooseCountryFirst",
    disabled: true,
  });
  cleanup();
  mockPicker.mockClear();
  render(<CatalogSuggestionChoice field="REGION" country={{ id: "c1", label: "Argentina" }} value={null} {...handlers} />);
  expect(mockRegions).toHaveBeenLastCalledWith("c1");
  expect(mockPicker.mock.calls[1][0]).toMatchObject({
    placeholder: "admin.catalogSuggestions.chooseRegion",
    options: [{ id: "r1", label: "Valle de Uco" }],
    disabled: false,
  });
});
