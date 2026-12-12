import { render, screen } from "@testing-library/react-native";
import { SearchFilterBar } from "./SearchFilterBar";
import { SearchField } from "./TextField";
import { SEARCH_MAX_LENGTH } from "@/shared/config/constants";

jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key }) }));

// The API rejects search text longer than 512 characters (`INVALID_SEARCH`), so no field accepts more.
it("caps every search field at the length the API accepts", () => {
  expect(SEARCH_MAX_LENGTH).toBe(512);
  render(
    <SearchFilterBar value="" onChangeText={jest.fn()} placeholder="Wines" onFilterPress={jest.fn()}
      filterAccessibilityLabel="filters" clearAccessibilityLabel="clear" />,
  );
  expect(screen.getByPlaceholderText("Wines").props.maxLength).toBe(512);

  render(<SearchField value="" onChangeText={jest.fn()} placeholder="Wineries" />);
  expect(screen.getByPlaceholderText("Wineries").props.maxLength).toBe(512);
});
