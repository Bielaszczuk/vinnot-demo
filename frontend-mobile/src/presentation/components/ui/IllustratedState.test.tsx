import { render, screen } from "@testing-library/react-native";
import { Image } from "expo-image";
import { View } from "react-native";
import { illustrations } from "@/shared/illustrations";
import { IllustratedState } from "./IllustratedState";

jest.mock("react-i18next", () => ({
  useTranslation: () => ({ t: (key: string) => key, i18n: { language: "en-US" } }),
}));

function decorativeWrapper() {
  return screen.UNSAFE_getAllByType(View).find((view) => view.props.importantForAccessibility === "no-hide-descendants");
}

it("shows the session state with its own art instead of no image", () => {
  render(<IllustratedState kind="session" />);
  expect(screen.UNSAFE_getByType(Image).props.source).toBe(illustrations.sessionExpired);
  expect(screen.getByRole("header", { name: "illustratedState.session.title" })).toBeTruthy();
  expect(screen.getByText("illustratedState.session.description")).toBeTruthy();
});

it("keeps the error art and its copy for the other states", () => {
  render(<IllustratedState kind="notFound" compact />);
  expect(screen.UNSAFE_getByType(Image).props.source).toBe(illustrations.notFound);
  expect(screen.getByRole("header", { name: "illustratedState.notFound.title" })).toBeTruthy();
});

it("hides the decorative illustration from screen readers", () => {
  render(<IllustratedState kind="server" />);
  const wrapper = decorativeWrapper();
  expect(wrapper?.props.accessible).toBe(false);
  expect(wrapper?.props.accessibilityElementsHidden).toBe(true);
});
