import React from "react";
import { expect, it, jest } from "@jest/globals";
import { render, screen } from "@testing-library/react-native";
import { Image } from "expo-image";
import { useForm } from "react-hook-form";
import { illustrations } from "@/shared/illustrations";
import type { EmailActionInput, ResetPasswordInput } from "@/domain/user/user.validators";
import {
  ForgotPasswordScreenView,
  ResetPasswordScreenView,
  VerificationStatusScreenView,
} from "../AccountActionViews";

jest.mock("expo-router", () => ({ Link: ({ children }: { children: React.ReactNode }) => children, useRouter: () => ({}) }));
jest.mock("react-native-safe-area-context", () => ({
  useSafeAreaInsets: () => ({ top: 0, bottom: 0, left: 0, right: 0 }),
}));
jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key }) }));

const sources = () => screen.UNSAFE_queryAllByType(Image).map((image) => image.props.source);

function Forgot() {
  const { control } = useForm<EmailActionInput>({ defaultValues: { email: "" } });
  return (
    <ForgotPasswordScreenView control={control} errors={{}} isSubmitting={false} message={null} error={null}
      onSubmit={() => undefined} onBack={() => undefined} />
  );
}

function Reset({ message = null, linkUnavailable = false }: { message?: string | null; linkUnavailable?: boolean }) {
  const { control } = useForm<ResetPasswordInput>({ defaultValues: { password: "", confirmPassword: "" } });
  return (
    <ResetPasswordScreenView control={control} errors={{}} passwordValue="" isSubmitting={false} message={message}
      error={null} linkUnavailable={linkUnavailable} onSubmit={() => undefined} onRequestNewLink={() => undefined}
      onBack={() => undefined} />
  );
}

it("draws the letter illustration on the email action pages", () => {
  render(<Forgot />);
  expect(sources()).toEqual([illustrations.emailLetter]);
  screen.unmount();
  render(<VerificationStatusScreenView title="Verify" description="Check your inbox" primaryLabel="Resend" onPrimary={() => undefined} />);
  expect(sources()).toEqual([illustrations.emailLetter]);
  let node = screen.UNSAFE_getByType(Image).parent;
  while (node && node.props.importantForAccessibility !== "no-hide-descendants") node = node.parent;
  expect(node?.props.accessibilityElementsHidden).toBe(true);
});

it("draws the letter illustration once the password is reset or the link is gone, never over the form", () => {
  render(<Reset />);
  expect(sources()).toEqual([]);
  screen.unmount();
  render(<Reset message="authMessages.passwordReset" />);
  expect(sources()).toEqual([illustrations.emailLetter]);
  screen.unmount();
  render(<Reset linkUnavailable />);
  expect(sources()).toEqual([illustrations.emailLetter]);
});
