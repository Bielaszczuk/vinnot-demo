import type { ReactNode } from "react";
import { act, fireEvent, render, screen, waitFor } from "@testing-library/react-native";
import { EditProfileSheet } from "./EditProfileSheet";
import type { User } from "@/domain/user/user.types";

const mockMutate = jest.fn();
const mockShowError = jest.fn();
jest.mock("@/presentation/hooks/queries/user", () => ({
  useUpdateProfile: () => ({ mutate: mockMutate, isPending: false }),
}));
jest.mock("@/presentation/hooks/useAuth", () => ({ useAuth: () => ({ syncUser: jest.fn() }) }));
jest.mock("@/presentation/providers/ToastProvider", () => ({
  useToast: () => ({ showSuccess: jest.fn(), showError: mockShowError }),
}));
jest.mock("react-i18next", () => ({
  useTranslation: () => ({
    t: (key: string, options?: { count?: number; max?: number }) =>
      options?.max !== undefined ? `${options.count}/${options.max}` : key,
  }),
}));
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

const user = {
  id: "u-1",
  username: "ana",
  email: "ana@vinnot.com",
  firstName: "Ana",
  lastName: "Pérez",
  name: "Ana Pérez",
  phoneNumber: null,
  bio: "Malbec",
  cellarVisibility: "PUBLIC",
} as User;

function renderSheet(value: User = user) {
  return render(<EditProfileSheet visible user={value} onClose={jest.fn()} onUpdated={jest.fn()} />);
}

beforeEach(() => jest.clearAllMocks());

it("still saves the names and the phone as before", async () => {
  renderSheet({ ...user, bio: null, cellarVisibility: undefined });
  fireEvent.press(screen.getByText("common.save"));
  await waitFor(() => expect(mockMutate).toHaveBeenCalled());
  expect(mockMutate.mock.calls[0][0]).toMatchObject({
    username: "ana",
    firstName: "Ana",
    lastName: "Pérez",
    phoneNumber: "",
  });
});

it("edits the bio with a 160 character counter and sends it to PATCH /users/me", async () => {
  renderSheet();
  expect(screen.getByText("6/160")).toBeTruthy();
  const bio = screen.getByDisplayValue("Malbec");
  fireEvent.changeText(bio, "Malbec y montaña");
  expect(screen.getByText("16/160")).toBeTruthy();
  fireEvent.press(screen.getByText("common.save"));
  await waitFor(() => expect(mockMutate).toHaveBeenCalled());
  expect(mockMutate.mock.calls[0][0]).toMatchObject({ bio: "Malbec y montaña", cellarVisibility: "PUBLIC" });
});

it("chooses who sees the cellar with one tap", async () => {
  renderSheet();
  expect(screen.getByText("social.visibility.PUBLIC")).toBeTruthy();
  expect(screen.getByText("social.visibility.PRIVATE")).toBeTruthy();
  fireEvent.press(screen.getByText("social.visibility.FOLLOWERS"));
  fireEvent.press(screen.getByText("common.save"));
  await waitFor(() => expect(mockMutate).toHaveBeenCalled());
  expect(mockMutate.mock.calls[0][0]).toMatchObject({ cellarVisibility: "FOLLOWERS" });
});

async function failSaveWith(error: unknown) {
  renderSheet();
  fireEvent.press(screen.getByText("common.save"));
  await waitFor(() => expect(mockMutate).toHaveBeenCalled());
  await act(async () => mockMutate.mock.calls[0][1].onError(error));
}

it("says the username is taken and marks the username field", async () => {
  await failSaveWith({ status: 409, code: "USERNAME_ALREADY_EXISTS", message: "Username already exists" });
  expect(mockShowError).toHaveBeenCalledWith("authErrors.usernameAlreadyExists");
  expect(screen.getByText("authErrors.usernameAlreadyExists")).toBeTruthy();
});

it("marks the first name when the server refuses to clear it", async () => {
  await failSaveWith({ status: 400, code: "FIRST_NAME_REQUIRED", message: "First name cannot be blank" });
  expect(mockShowError).toHaveBeenCalledWith("validation.user.firstNameRequired");
  expect(screen.getByText("validation.user.firstNameRequired")).toBeTruthy();
});

it("marks every field the server validation names", async () => {
  await failSaveWith({
    status: 400,
    code: "E1001",
    message: "Validation failed",
    details: [{ field: "lastName", message: "size must be between 0 and 100" }],
  });
  expect(mockShowError).toHaveBeenCalledWith("forms.errors.invalid");
  expect(screen.getByText("validation.server.fieldInvalid")).toBeTruthy();
});

it("keeps the generic message for an unknown failure", async () => {
  await failSaveWith({ status: 500, code: "INTERNAL", message: "boom" });
  expect(mockShowError).toHaveBeenCalledWith("profile.updateError");
});

// QM4-13: the API counts characters, so 100 emoji are 100 of 160, never cut at 80.
it("counts and caps the bio in characters, as the API does", async () => {
  renderSheet();
  const bio = screen.getByDisplayValue("Malbec");
  fireEvent.changeText(bio, "🍷".repeat(100));
  expect(screen.getByText("100/160")).toBeTruthy();
  fireEvent.changeText(screen.getByDisplayValue("🍷".repeat(100)), "🍷".repeat(170));
  expect(screen.getByText("160/160")).toBeTruthy();
  fireEvent.press(screen.getByText("common.save"));
  await waitFor(() => expect(mockMutate).toHaveBeenCalled());
  expect(mockMutate.mock.calls[0][0]).toMatchObject({ bio: "🍷".repeat(160) });
});
