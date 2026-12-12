import type { ReactNode } from "react";
import { act, fireEvent, render, screen, waitFor } from "@testing-library/react-native";
import { ChangePasswordSheet } from "./ChangePasswordSheet";

type Options = { onSuccess?: () => void; onError?: (error: unknown) => void };
const mockMutate = jest.fn<void, [unknown, Options]>();
const mockShowSuccess = jest.fn();
const mockShowError = jest.fn();
const mockRestartSession = jest.fn(async () => undefined);
jest.mock("@/presentation/hooks/queries/user", () => ({
  useChangePassword: () => ({ mutate: mockMutate, isPending: false }),
}));
jest.mock("@/presentation/hooks/useSignOut", () => ({
  useSignOut: () => ({ restartSession: mockRestartSession }),
}));
jest.mock("@/presentation/providers/ToastProvider", () => ({
  useToast: () => ({ showSuccess: mockShowSuccess, showError: mockShowError }),
}));
jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key }) }));
jest.mock("@/presentation/components/ui/BottomSheet", () => {
  const { forwardRef, useImperativeHandle } = jest.requireActual("react");
  return {
    BottomSheetBackdrop: () => null,
    BottomSheetScrollView: ({ children }: { children: ReactNode }) => children,
    BottomSheetModal: forwardRef(({ children }: { children: ReactNode }, ref: unknown) => {
      useImperativeHandle(ref, () => ({ present: jest.fn(), dismiss: jest.fn() }));
      return children;
    }),
  };
});

beforeEach(() => jest.clearAllMocks());

async function submitWith(error: unknown) {
  render(<ChangePasswordSheet visible onClose={jest.fn()} />);
  fireEvent.changeText(screen.getByLabelText("profile.currentPassword"), "OldPassword1!");
  fireEvent.changeText(screen.getByLabelText("profile.newPassword"), "NewPassword2!x");
  fireEvent.changeText(screen.getByLabelText("profile.confirmNewPassword"), "NewPassword2!x");
  fireEvent.press(screen.getAllByText("profile.changePassword").at(-1)!);
  await waitFor(() => expect(mockMutate).toHaveBeenCalledTimes(1));
  await act(async () => mockMutate.mock.calls[0]![1].onError?.(error));
}

it("blames the current password only when the server says it is wrong", async () => {
  await submitWith({ status: 422, code: "E2001", message: "Current password is incorrect" });
  expect(screen.getByText("validation.user.currentPasswordIncorrect")).toBeTruthy();
  expect(mockShowError).toHaveBeenCalledWith("profile.toastCurrentPasswordIncorrect");
});

it("marks the new password for a weak password or a rejected field, never the current one", async () => {
  await submitWith({
    status: 400,
    code: "E1001",
    message: "Validation failed",
    details: [{ field: "newPassword", message: "New password must be between 8 and 100 characters" }],
  });
  expect(screen.getByText("validation.server.fieldInvalid")).toBeTruthy();
  expect(screen.queryByText("validation.user.currentPasswordIncorrect")).toBeNull();
  expect(mockShowError).toHaveBeenCalledWith("profile.toastPasswordError");
});

it("explains the password policy when the server finds the new password weak", async () => {
  await submitWith({ status: 422, code: "WEAK_PASSWORD", message: "Password must contain at least one digit" });
  expect(screen.getByText("validation.user.passwordWeak")).toBeTruthy();
  expect(mockShowError).toHaveBeenCalledWith("profile.toastPasswordError");
});

it("says the password changed and asks to sign in again, since the change ends every session", async () => {
  const onClose = jest.fn();
  render(<ChangePasswordSheet visible onClose={onClose} />);
  fireEvent.changeText(screen.getByLabelText("profile.currentPassword"), "OldPassword1!");
  fireEvent.changeText(screen.getByLabelText("profile.newPassword"), "NewPassword2!x");
  fireEvent.changeText(screen.getByLabelText("profile.confirmNewPassword"), "NewPassword2!x");
  fireEvent.press(screen.getAllByText("profile.changePassword").at(-1)!);
  await waitFor(() => expect(mockMutate).toHaveBeenCalledTimes(1));
  expect(mockMutate.mock.calls[0]![0]).toEqual({ current: "OldPassword1!", next: "NewPassword2!x" });
  await act(async () => mockMutate.mock.calls[0]![1].onSuccess?.());
  expect(mockShowSuccess).toHaveBeenCalledWith("profile.toastPasswordChanged");
  expect(onClose).toHaveBeenCalled();
  expect(mockRestartSession).toHaveBeenCalledTimes(1);
});
