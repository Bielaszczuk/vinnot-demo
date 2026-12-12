import React from "react";
import { TextInput } from "react-native";
import { fireEvent, render, screen } from "@testing-library/react-native";
import { useForm } from "react-hook-form";
import { LoginScreenView } from "../LoginScreenView";
import { RegisterScreenView } from "../RegisterScreenView";
import type { LoginUserInput, RegisterUserInput } from "@/domain/user/user.validators";

jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key }) }));
jest.mock("expo-router", () => ({ Link: ({ children }: { children: React.ReactNode }) => children }));
jest.mock("../AuthLayout", () => ({ AuthLayout: ({ children }: { children: React.ReactNode }) => children }));
jest.mock("../AuthSocialButtons", () => ({ AuthSocialButtons: () => null }));

let focused: string[] = [];
beforeEach(() => {
  focused = [];
  jest.spyOn(TextInput.prototype, "focus").mockImplementation(function (this: { props: { placeholder?: string; accessibilityLabel?: string } }) {
    focused.push(String(this.props.placeholder));
  });
});

function Login() {
  const { control } = useForm<LoginUserInput>({ defaultValues: { email: "", password: "" } });
  return <LoginScreenView control={control} errors={{}} isSubmitting={false} busyProvider={null} serverError={null}
    onSubmit={jest.fn()} onSocial={jest.fn()} onForgotPassword={jest.fn()} />;
}

it("moves from the sign-in identifier to the password with keyboard Next", () => {
  render(<Login />);
  // The identifier says it takes an email or a username, since sign-in accepts both.
  expect(screen.getByText("auth.emailOrUsername")).toBeTruthy();
  fireEvent(screen.getByPlaceholderText("auth.emailOrUsernamePlaceholder"), "submitEditing");
  expect(focused).toEqual(["••••••••"]);
});

function Register() {
  const { control } = useForm<RegisterUserInput>({
    defaultValues: { username: "", email: "", firstName: "", lastName: "", password: "", confirmPassword: "" },
  });
  return <RegisterScreenView terms={null} termsReady control={control} errors={{}} isSubmitting={false} busyProvider={null}
    serverError={null} passwordValue="" onSubmit={jest.fn()} onSocial={jest.fn()} />;
}

it("moves through the registration fields with keyboard Next", () => {
  render(<Register />);
  fireEvent(screen.getByPlaceholderText("auth.usernamePlaceholder"), "submitEditing");
  fireEvent(screen.getByPlaceholderText("auth.emailPlaceholderExample"), "submitEditing");
  fireEvent(screen.getByPlaceholderText("auth.firstNamePlaceholder"), "submitEditing");
  fireEvent(screen.getByPlaceholderText("auth.lastNamePlaceholder"), "submitEditing");
  fireEvent(screen.getAllByPlaceholderText("••••••••")[0]!, "submitEditing");
  expect(focused).toEqual([
    "auth.emailPlaceholderExample",
    "auth.firstNamePlaceholder",
    "auth.lastNamePlaceholder",
    "••••••••",
    "••••••••",
  ]);
});
