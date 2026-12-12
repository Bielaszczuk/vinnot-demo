import React from "react";
import { afterAll, afterEach, beforeAll, describe, expect, it, jest } from "@jest/globals";
import { render, screen } from "@testing-library/react-native";
import { StyleSheet } from "react-native";
import { Image } from "expo-image";
import { useForm } from "react-hook-form";
import i18n from "@/shared/i18n";
import { illustrations } from "@/shared/illustrations";
import { AUTH_ERROR_MESSAGES } from "@/domain/user/auth.messages";
import type { LoginUserInput } from "@/domain/user/user.validators";
import { LoginScreenView } from "../LoginScreenView";

jest.mock("expo-router", () => ({ Link: ({ children }: { children: React.ReactNode }) => children }));
let mockWindowHeight = 844;
jest.mock("react-native/Libraries/Utilities/useWindowDimensions", () => ({
  __esModule: true,
  default: () => ({ width: 375, height: mockWindowHeight, scale: 2, fontScale: 1 }),
}));
jest.mock("react-native-safe-area-context", () => ({
  useSafeAreaInsets: () => ({ top: 0, bottom: 0, left: 0, right: 0 }),
}));

function Harness({
  serverError = null,
  sessionExpired = false,
  destinationNotice = null,
}: {
  serverError?: string | null;
  sessionExpired?: boolean;
  destinationNotice?: string | null;
}) {
  const { control } = useForm<LoginUserInput>({ defaultValues: { email: "", password: "" } });
  return (
    <LoginScreenView
      control={control}
      errors={{}}
      isSubmitting={false}
      busyProvider={null}
      serverError={serverError}
      sessionExpired={sessionExpired}
      destinationNotice={destinationNotice}
      onSubmit={() => undefined}
      onSocial={() => undefined}
      onForgotPassword={() => undefined}
    />
  );
}

const previous = i18n.language;
beforeAll(async () => {
  await i18n.changeLanguage("en-US");
});
afterAll(async () => {
  await i18n.changeLanguage(previous);
});

const art = () => screen.UNSAFE_queryAllByType(Image).map((image) => image.props.source);

it("draws an expired session with its illustration and heading", () => {
  render(<Harness sessionExpired />);
  expect(art()).toContain(illustrations.sessionExpired);
  expect(screen.getByRole("header", { name: "Your session expired" })).toBeTruthy();
  expect(screen.getByText("Sign in again to pick up where you left off.")).toBeTruthy();
});

it.each([
  [AUTH_ERROR_MESSAGES.accountLocked, illustrations.forbidden, "Account suspended"],
  [AUTH_ERROR_MESSAGES.temporarilyLocked, illustrations.rateLimit, "Sign-in paused"],
])("draws a blocked sign-in (%s) with its illustration and keeps the alert", (serverError, source, heading) => {
  render(<Harness serverError={serverError} sessionExpired />);
  expect(art()).toEqual(expect.arrayContaining([source]));
  expect(art()).not.toContain(illustrations.sessionExpired);
  expect(screen.getByRole("header", { name: heading })).toBeTruthy();
  expect(screen.getByRole("alert")).toBeTruthy();
});

it("keeps other sign-in errors as a plain notice without art", () => {
  render(<Harness serverError={AUTH_ERROR_MESSAGES.invalidCredentials} />);
  expect(art()).toEqual([]);
  expect(screen.getByText("Invalid email or password.")).toBeTruthy();
});

it("says once why sign-in is needed when the session expired on the way to a protected screen", () => {
  render(<Harness sessionExpired destinationNotice="Sign in to continue where you were headed." />);
  expect(screen.getByText("Sign in again to pick up where you left off.")).toBeTruthy();
  expect(screen.queryByText("Sign in to continue where you were headed.")).toBeNull();
});

it("keeps the destination notice when the session did not expire", () => {
  render(<Harness destinationNotice="Sign in to continue where you were headed." />);
  expect(screen.getByText("Sign in to continue where you were headed.")).toBeTruthy();
});

describe("on a short screen like the iPhone SE", () => {
  const windowSize = (height: number) => {
    mockWindowHeight = height;
  };
  const artHeight = () => StyleSheet.flatten(screen.UNSAFE_getByType(Image).props.style).height as number;

  afterEach(() => windowSize(844));

  // Walks up from a host element to the closest ancestor whose flattened style matches.
  type Host = { props: { style?: unknown }; parent: Host | null };
  const closestStyle = (from: Host, matches: (style: Record<string, unknown>) => boolean) => {
    for (let node = from.parent; node; node = node.parent) {
      const style = StyleSheet.flatten(node.props.style as never) as Record<string, unknown> | undefined;
      if (style && matches(style)) return style;
    }
    throw new Error("no matching ancestor");
  };
  const noticeStyle = () => closestStyle(screen.getByRole("alert") as unknown as Host, (style) => style.borderWidth === 1);
  const fieldsGap = () =>
    closestStyle(screen.getByRole("alert") as unknown as Host, (style) => style.gap !== undefined && style.borderWidth === undefined)
      .gap;

  it("draws an expired session with a small art beside its heading so the form and Sign in stay visible", () => {
    windowSize(667);
    render(<Harness sessionExpired />);
    expect(artHeight()).toBe(64);
    expect(screen.getByText("Sign in")).toBeTruthy();
  });

  it.each([
    ["a suspended account", AUTH_ERROR_MESSAGES.accountLocked],
    ["a paused sign-in", AUTH_ERROR_MESSAGES.temporarilyLocked],
  ])("fits %s, its alert and Sign in on a 667-point window", (_label, serverError) => {
    windowSize(667);
    render(<Harness serverError={serverError} />);
    // A heading without a description only needs a heading-high art beside it.
    expect(artHeight()).toBe(48);
    expect(noticeStyle()).toEqual(expect.objectContaining({ paddingVertical: 10, paddingHorizontal: 12 }));
    expect(fieldsGap()).toBe(12);
    expect(screen.getByText("Sign in")).toBeTruthy();
  });

  it("says in two short sentences when a paused sign-in can be retried", () => {
    windowSize(667);
    render(<Harness serverError={AUTH_ERROR_MESSAGES.temporarilyLocked} />);
    expect(screen.getByText("Too many attempts. Wait a few minutes or reset your password.")).toBeTruthy();
  });

  it("keeps the regular spacing and notice padding for a blocked sign-in on taller screens", () => {
    windowSize(844);
    render(<Harness serverError={AUTH_ERROR_MESSAGES.temporarilyLocked} />);
    expect(artHeight()).toBe(120);
    expect(noticeStyle()).toEqual(expect.objectContaining({ padding: 16 }));
    expect(noticeStyle().paddingVertical).toBeUndefined();
    expect(fieldsGap()).toBe(17);
  });

  it("keeps the regular spacing on a short screen when the error does not block the account", () => {
    windowSize(667);
    render(<Harness serverError={AUTH_ERROR_MESSAGES.invalidCredentials} />);
    expect(noticeStyle().paddingVertical).toBeUndefined();
    expect(fieldsGap()).toBe(17);
  });

  it("keeps the regular compact art on taller screens", () => {
    windowSize(844);
    render(<Harness sessionExpired />);
    expect(artHeight()).toBe(120);
  });
});
