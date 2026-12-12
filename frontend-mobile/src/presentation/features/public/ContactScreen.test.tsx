import { render, screen } from "@testing-library/react-native";
import { Image } from "expo-image";
import { ContactScreen } from "./ContactScreen";
import { illustrations } from "@/shared/illustrations";

let mockForm: Record<string, unknown> = {};
jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key, i18n: { language: "en" } }) }));
jest.mock("expo-router", () => ({ Link: ({ children }: { children: string }) => children }));
jest.mock("@/presentation/hooks/useAuth", () => ({ useAuth: () => ({ user: null }) }));
jest.mock("@/presentation/hooks/useSupportReference", () => ({
  useSupportReference: () => ({ reference: "", copy: jest.fn(), copyState: "idle" }),
}));
jest.mock("@/presentation/hooks/useSupportForm", () => ({ useSupportForm: () => mockForm }));
jest.mock("./PublicHeader", () => ({ PublicHeader: () => null }));
jest.mock("./PublicHero", () => ({ PublicHero: () => null }));

const base = {
  form: { name: "", email: "", subject: "support", message: "" },
  setForm: jest.fn(), sending: false, receipt: undefined, fieldErrors: [], retryBlocked: false, submit: jest.fn(),
};

it("draws a failed send with the illustration of the failure and keeps the alert", () => {
  mockForm = { ...base, error: "failed", failure: { status: 503 } };
  render(<ContactScreen />);
  expect(screen.UNSAFE_getByType(Image).props.source).toBe(illustrations.unavailable);
  expect(screen.getByRole("header", { name: "publicScreens.contact.failedTitle" })).toBeTruthy();
  expect(screen.getByRole("alert")).toHaveTextContent("publicScreens.contact.failed");
});

it("keeps an invalid form as a plain notice without art", () => {
  mockForm = { ...base, error: "invalid", failure: undefined };
  render(<ContactScreen />);
  expect(screen.UNSAFE_queryByType(Image)).toBeNull();
  expect(screen.getByRole("alert")).toHaveTextContent("publicScreens.contact.invalid");
});
