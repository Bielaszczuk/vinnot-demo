import type { ReactNode } from "react";
import { fireEvent, render, screen } from "@testing-library/react-native";
import { findPublicPage } from "@/domain/public/public-content";
import { PublicDocumentScreen } from "./PublicDocumentScreen";

jest.mock("react-i18next", () => ({ useTranslation: () => ({ i18n: { language: "en" }, t: (key: string) => key }) }));
jest.mock("expo-router", () => ({ Link: ({ children }: { children: ReactNode }) => children }));
jest.mock("./PublicHeader", () => ({ PublicHeader: () => null }));
jest.mock("./PublicHero", () => ({ PublicHero: () => null }));
jest.mock("@/presentation/components/ui/KeyboardAwareScrollView", () => ({
  KeyboardAwareScrollView: jest.requireActual("react-native").ScrollView,
}));
jest.mock("@/presentation/components/ui/TextField", () => {
  const { TextInput } = jest.requireActual("react-native");
  return {
    TextField: ({ label, value, onChangeText }: { label: string; value: string; onChangeText: (v: string) => void }) => (
      <TextInput accessibilityLabel={label} value={value} onChangeText={onChangeText} />
    ),
  };
});
jest.mock("@/presentation/hooks/usePublicDocument", () => ({
  usePublicDocument: (slug: string) => ({
    page: jest.requireActual("@/domain/public/public-content").findPublicPage(slug),
    version: "1",
    termsUnconfirmed: false,
    retry: jest.fn(),
  }),
}));

it("hides the empty 'On this page' card when a help search finds nothing", () => {
  expect(findPublicPage("help")).toBeTruthy();
  render(<PublicDocumentScreen slug="help" />);
  expect(screen.getByText("On this page")).toBeTruthy();
  fireEvent.changeText(screen.getByLabelText("Search help"), "zzzz-no-match-zzzz");
  expect(screen.queryByText("On this page")).toBeNull();
  expect(screen.getByText("No answers found. Try another search or contact us.")).toBeTruthy();
});

it("draws a help search without answers with an illustration next to its heading", () => {
  const { Image } = jest.requireActual("expo-image");
  const { illustrations } = jest.requireActual("@/shared/illustrations");
  render(<PublicDocumentScreen slug="help" />);
  expect(screen.UNSAFE_queryByType(Image)).toBeNull();
  fireEvent.changeText(screen.getByLabelText("Search help"), "zzzz-no-match-zzzz");
  expect(screen.UNSAFE_getByType(Image).props.source).toBe(illustrations.notFound);
  expect(screen.getByRole("header", { name: "No answers found. Try another search or contact us." })).toBeTruthy();
});
