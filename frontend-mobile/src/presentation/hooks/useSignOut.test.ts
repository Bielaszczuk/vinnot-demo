import { act, renderHook } from "@testing-library/react-native";
import { useSignOut } from "./useSignOut";

const mockReplace = jest.fn();
const mockLogout = jest.fn(async () => undefined);
const mockClearSession = jest.fn(async () => undefined);
const mockClearReturnPath = jest.fn();
jest.mock("expo-router", () => ({ useRouter: () => ({ replace: mockReplace }) }));
jest.mock("@/presentation/hooks/useAuth", () => ({
  useAuth: () => ({ logout: mockLogout, clearSession: mockClearSession, clearReturnPath: mockClearReturnPath }),
}));

beforeEach(() => jest.clearAllMocks());

it("signs out, forgets the remembered screen and lands on the public welcome", async () => {
  const { result } = renderHook(() => useSignOut());
  await act(() => result.current.signOut());
  expect(mockLogout).toHaveBeenCalledTimes(1);
  expect(mockClearReturnPath).toHaveBeenCalledTimes(1);
  expect(mockReplace).toHaveBeenCalledWith("/(onboarding)/welcome");
  expect(result.current.signingOut).toBe(false);
});

it("leaves a closed account the same way, without calling the sign-out endpoint again", async () => {
  const { result } = renderHook(() => useSignOut());
  await act(() => result.current.leaveClosedAccount());
  expect(mockClearSession).toHaveBeenCalledTimes(1);
  expect(mockLogout).not.toHaveBeenCalled();
  expect(mockReplace).toHaveBeenCalledWith("/(onboarding)/welcome");
});

it("restarts the session on the sign-in form and keeps the screen to return to", async () => {
  const { result } = renderHook(() => useSignOut());
  await act(() => result.current.restartSession());
  expect(mockClearSession).toHaveBeenCalledTimes(1);
  expect(mockClearReturnPath).not.toHaveBeenCalled();
  expect(mockReplace).toHaveBeenCalledWith("/(auth)/login");
});
