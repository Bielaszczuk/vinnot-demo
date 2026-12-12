import React from "react";
import { afterAll, beforeAll, beforeEach, describe, expect, it, jest } from "@jest/globals";
import { fireEvent, render, screen, waitFor } from "@testing-library/react-native";
import i18n from "@/shared/i18n";
import RegistrationPendingScreen from "../../../../../app/(auth)/register-success";

const mockReplace = jest.fn();
const mockResend = jest.fn<(email: string) => Promise<string>>();
let mockParams: { email?: string } = {};

jest.mock("expo-router", () => ({
  useRouter: () => ({ replace: mockReplace }),
  useLocalSearchParams: () => mockParams,
}));
jest.mock("react-native-safe-area-context", () => ({
  useSafeAreaInsets: () => ({ top: 0, bottom: 0, left: 0, right: 0 }),
}));
jest.mock("@/application/services/auth.service", () => {
  const actual = jest.requireActual<typeof import("@/application/services/auth.service")>(
    "@/application/services/auth.service",
  );
  return {
    ...actual,
    authService: { ...actual.authService, resendVerification: (email: string) => mockResend(email) },
  };
});

describe("registration pending route", () => {
  const previous = i18n.language;
  beforeAll(async () => {
    await i18n.changeLanguage("en-US");
  });
  afterAll(async () => {
    await i18n.changeLanguage(previous);
  });
  beforeEach(() => {
    jest.clearAllMocks();
    mockResend.mockResolvedValue("If the account exists, we sent a new link.");
  });

  it("resends the link to the email it was opened with", async () => {
    mockParams = { email: "ana@vinnot.com" };
    render(<RegistrationPendingScreen />);
    expect(screen.getByText("We sent a verification link to ana@vinnot.com.")).toBeTruthy();
    expect(screen.queryByPlaceholderText("your@email.com")).toBeNull();
    fireEvent.press(screen.getByText("Resend verification email"));
    await waitFor(() => expect(screen.getByText("If the account exists, we sent a new link.")).toBeTruthy());
    expect(mockResend).toHaveBeenCalledWith("ana@vinnot.com");
  });

  it("asks for the account email when sign-in used a username, and never sends the username", async () => {
    mockParams = {};
    render(<RegistrationPendingScreen />);
    expect(screen.getByText("Verify your email")).toBeTruthy();
    expect(screen.queryByText(/We sent a verification link/)).toBeNull();

    fireEvent.changeText(screen.getByPlaceholderText("your@email.com"), "qam1_a");
    fireEvent.press(screen.getByText("Resend verification email"));
    expect(mockResend).not.toHaveBeenCalled();
    expect(screen.getByText("Enter a valid email address.")).toBeTruthy();

    fireEvent.changeText(screen.getByPlaceholderText("your@email.com"), " ana@vinnot.com ");
    fireEvent.press(screen.getByText("Resend verification email"));
    await waitFor(() => expect(screen.getByText("If the account exists, we sent a new link.")).toBeTruthy());
    expect(mockResend).toHaveBeenCalledWith("ana@vinnot.com");
  });
});
