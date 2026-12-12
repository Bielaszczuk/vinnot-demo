import React from "react";
import { afterAll, beforeAll, beforeEach, describe, expect, it, jest } from "@jest/globals";
import { fireEvent, render, screen, waitFor } from "@testing-library/react-native";
import i18n from "@/shared/i18n";
import VerifyEmailScreen from "../../../../../app/(auth)/verify-email";

const mockReplace = jest.fn();
const mockVerify = jest.fn<(token: string) => Promise<string>>();
const mockResend = jest.fn<(email: string) => Promise<string>>();
let mockParams: { token?: string } = { token: "first" };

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
    authService: {
      ...actual.authService,
      verifyEmail: (token: string) => mockVerify(token),
      resendVerification: (email: string) => mockResend(email),
    },
  };
});

describe("verify email route", () => {
  const previous = i18n.language;
  beforeAll(async () => {
    await i18n.changeLanguage("en-US");
  });
  afterAll(async () => {
    await i18n.changeLanguage(previous);
  });
  beforeEach(() => {
    jest.clearAllMocks();
    mockParams = { token: "first" };
  });

  it("verifies the token of the link that opened it and then offers sign-in", async () => {
    mockVerify.mockResolvedValue("Your email is verified.");
    render(<VerifyEmailScreen />);
    expect(mockVerify).toHaveBeenCalledWith("first");
    expect(screen.getByText("We are validating your account link.")).toBeTruthy();
    await waitFor(() => expect(screen.getByText("Your email is verified.")).toBeTruthy());
    expect(screen.queryByText("We are validating your account link.")).toBeNull();
    fireEvent.press(screen.getByText("Sign in"));
    expect(mockReplace).toHaveBeenCalledWith("/(auth)/login");
  });

  it("explains an invalid, used or expired link and resends the verification to the email entered", async () => {
    mockVerify.mockRejectedValue(new Error("authErrors.verificationTokenInvalid"));
    mockResend.mockResolvedValue("If the account exists, we sent a new link.");
    render(<VerifyEmailScreen />);
    await waitFor(() => expect(screen.getByText("We couldn't verify your email")).toBeTruthy());
    expect(screen.queryByText("We are validating your account link.")).toBeNull();

    fireEvent.press(screen.getByText("Resend verification email"));
    expect(mockResend).not.toHaveBeenCalled();
    fireEvent.changeText(screen.getByPlaceholderText("your@email.com"), " ana@vinnot.com ");
    fireEvent.press(screen.getByText("Resend verification email"));
    await waitFor(() => expect(screen.getByText("If the account exists, we sent a new link.")).toBeTruthy());
    expect(mockResend).toHaveBeenCalledWith("ana@vinnot.com");

    fireEvent.press(screen.getByText("Back to sign in"));
    expect(mockReplace).toHaveBeenCalledWith("/(auth)/login");
  });

  it("verifies a second link opened while the screen is open and ignores the first answer", async () => {
    const answers: Record<string, { done: (message: string) => void; fail: (error: Error) => void }> = {};
    mockVerify.mockImplementation(
      (token) => new Promise((done, fail) => { answers[token] = { done, fail }; }),
    );
    const view = render(<VerifyEmailScreen />);
    answers.first!.fail(new Error("authErrors.offline"));
    await waitFor(() => expect(screen.getByText("No connection. Check your internet.")).toBeTruthy());

    mockParams = { token: "second" };
    view.rerender(<VerifyEmailScreen />);
    expect(mockVerify).toHaveBeenLastCalledWith("second");
    expect(screen.queryByText("No connection. Check your internet.")).toBeNull();

    answers.second!.done("Your email is verified.");
    await waitFor(() => expect(screen.getByText("Your email is verified.")).toBeTruthy());
  });
});
