import { beforeEach, describe, expect, it, jest } from "@jest/globals";
import { act, renderHook } from "@testing-library/react-native";
import { useResendVerification } from "./useResendVerification";

const mockResend = jest.fn<(email: string) => Promise<string>>();

jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key }) }));
jest.mock("@/application/services/auth.service", () => {
  const actual = jest.requireActual<typeof import("@/application/services/auth.service")>(
    "@/application/services/auth.service",
  );
  return {
    ...actual,
    authService: { ...actual.authService, resendVerification: (email: string) => mockResend(email) },
  };
});

describe("useResendVerification", () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it("validates the typed email, never sends an invalid one, and sends the trimmed address", async () => {
    mockResend.mockResolvedValue("sent");
    const { result } = renderHook(() => useResendVerification());

    act(() => result.current.setEmail("qam1_a"));
    await act(() => result.current.resend());
    expect(mockResend).not.toHaveBeenCalled();
    expect(result.current.emailError).toBe("validation.user.emailInvalid");

    act(() => result.current.setEmail(" ana@vinnot.com "));
    await act(() => result.current.resend());
    expect(mockResend).toHaveBeenCalledWith("ana@vinnot.com");
    expect(result.current.emailError).toBeNull();
    expect(result.current.message).toBe("sent");
    expect(result.current.error).toBeNull();
    expect(result.current.isSending).toBe(false);
  });

  it("sends to the known email and ignores whatever was typed", async () => {
    mockResend.mockResolvedValue("sent");
    const { result } = renderHook(() => useResendVerification("known@vinnot.com"));

    act(() => result.current.setEmail("other@vinnot.com"));
    await act(() => result.current.resend());
    expect(mockResend).toHaveBeenCalledWith("known@vinnot.com");
  });

  it("exposes a failure as a message key, falling back to the generic account error", async () => {
    mockResend.mockRejectedValueOnce(new Error("authErrors.offline"));
    const { result } = renderHook(() => useResendVerification("ana@vinnot.com"));
    await act(() => result.current.resend());
    expect(result.current.error).toBe("authErrors.offline");
    expect(result.current.message).toBeNull();

    mockResend.mockRejectedValueOnce(new Error("socket hang up"));
    await act(() => result.current.resend());
    expect(result.current.error).toBe("auth.accountActionError");
  });

  it("sends once while a request is still running", async () => {
    let finish: (message: string) => void = () => undefined;
    mockResend.mockImplementation(() => new Promise((done) => { finish = done; }));
    const { result } = renderHook(() => useResendVerification("ana@vinnot.com"));

    let first: Promise<void> = Promise.resolve();
    act(() => { first = result.current.resend(); });
    expect(result.current.isSending).toBe(true);
    await act(() => result.current.resend());
    expect(mockResend).toHaveBeenCalledTimes(1);

    await act(async () => {
      finish("sent");
      await first;
    });
    expect(result.current.isSending).toBe(false);
    expect(result.current.message).toBe("sent");
  });
});
