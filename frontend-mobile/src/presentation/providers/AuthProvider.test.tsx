import { act, create, type ReactTestRenderer } from "react-test-renderer";
import { AuthProvider } from "./AuthProvider";
import { appStore } from "@/presentation/store";
import { initSession } from "@/presentation/store/authSlice";
import i18n from "@/shared/i18n";

jest.mock("@/infrastructure/api/http", () => ({ configureHttpAuth: jest.fn(), configureHttpLanguage: jest.fn() }));
jest.mock("@/presentation/store", () => ({ appStore: { getState: jest.fn(), dispatch: jest.fn() } }));
jest.mock("@/presentation/store/authSlice", () => ({ initSession: jest.fn(() => ({ type: "boot" })), refreshSession: jest.fn() }));
jest.mock("@/presentation/store/uiSlice", () => ({ hydrateUiState: jest.fn(() => ({ type: "ui" })) }));
jest.mock("@/shared/i18n", () => ({ __esModule: true, default: { language: "en" } }));
jest.mock("@/application/services/reauthentication.service", () => ({ reauthenticationService: { request: jest.fn() } }));
jest.mock("@/presentation/features/auth/ReauthenticationDialog", () => ({ ReauthenticationProvider: ({ children }: { children: React.ReactNode }) => children }));

it("restores once, retaining an in-flight or completed bootstrap across provider remounts", async () => {
  let auth = { isInitializing: true, pendingSessionRequest: undefined as string | undefined };
  jest.mocked(appStore.getState).mockImplementation(() => ({ auth }) as ReturnType<typeof appStore.getState>);
  jest.mocked(appStore.dispatch).mockImplementation(((action: { type: string }) => {
    if (action.type === "boot") auth = { isInitializing: true, pendingSessionRequest: "request" };
    return action;
  }) as typeof appStore.dispatch);
  let tree!: ReactTestRenderer;
  const mount = async () => { await act(async () => { tree = create(<AuthProvider>{null}</AuthProvider>); }); };
  const unmount = async () => { await act(async () => { tree.unmount(); }); };
  await mount(); await unmount();
  await mount(); await unmount();
  auth = { isInitializing: false, pendingSessionRequest: "request" };
  await mount(); await unmount();
  expect(initSession).toHaveBeenCalledTimes(1);
});

it("gives the HTTP transport the app language as es or en, read at request time", async () => {
  jest.mocked(appStore.getState).mockImplementation(
    () => ({ auth: { isInitializing: false } }) as ReturnType<typeof appStore.getState>,
  );
  let tree!: ReactTestRenderer;
  await act(async () => { tree = create(<AuthProvider>{null}</AuthProvider>); });
  const { configureHttpLanguage } = jest.requireMock<{ configureHttpLanguage: jest.Mock<void, [() => string]> }>(
    "@/infrastructure/api/http",
  );
  const getLanguage = configureHttpLanguage.mock.calls[0]![0];
  (i18n as { language: string }).language = "en-US";
  expect(getLanguage()).toBe("en");
  (i18n as { language: string }).language = "es-AR";
  expect(getLanguage()).toBe("es");
  await act(async () => { tree.unmount(); });
});
