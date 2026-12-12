import { act, renderHook } from "@testing-library/react-native";
import { useCheckoutReceipt } from "./useCheckoutReceipt";
import { eventTicketsService } from "@/application/services/eventTickets.service";
import type { PaymentReceiptStatus } from "@/domain/event/eventTicket";
jest.mock("@/application/services/eventTickets.service", () => ({
  eventTicketsService: { receipt: jest.fn() },
}));
const api = jest.mocked(eventTicketsService.receipt);
beforeEach(() => {
  jest.useFakeTimers();
  api.mockReset();
});
afterEach(() => jest.useRealTimers());
it("polls pending receipts then stops when the server confirms", async () => {
  api.mockResolvedValueOnce("PENDING").mockResolvedValueOnce("CONFIRMED");
  const { result, unmount } = renderHook(() => useCheckoutReceipt("opaque"));
  await act(async () => {});
  expect(result.current.status).toBe("PENDING");
  await act(async () => {
    jest.advanceTimersByTime(5000);
  });
  expect(result.current.status).toBe("CONFIRMED");
  await act(async () => {
    jest.advanceTimersByTime(30000);
  });
  expect(api).toHaveBeenCalledTimes(2);
  unmount();
});
it("bounds automatic polling to 24 reads and permits manual refresh", async () => {
  api.mockResolvedValue("PENDING");
  const { result, unmount } = renderHook(() => useCheckoutReceipt("opaque"));
  await act(async () => {});
  for (let i = 0; i < 30; i++)
    await act(async () => {
      jest.advanceTimersByTime(5000);
    });
  expect(api).toHaveBeenCalledTimes(24);
  api.mockResolvedValue("REFUNDED");
  await act(async () => result.current.refresh());
  expect(result.current.status).toBe("REFUNDED");
  unmount();
});
it("ignores late responses for an older token or unmounted screen", async () => {
  let resolve!: (value: PaymentReceiptStatus) => void;
  api
    .mockImplementationOnce(
      () =>
        new Promise((r) => {
          resolve = r;
        }),
    )
    .mockResolvedValue("NOT_COMPLETED");
  const { result, rerender, unmount } = renderHook(({ token }) => useCheckoutReceipt(token), {
    initialProps: { token: "old" },
  });
  await act(async () => rerender({ token: "new" }));
  await act(async () => resolve("CONFIRMED"));
  expect(result.current.status).toBe("NOT_COMPLETED");
  unmount();
});
it("never treats errors or absent tokens as a successful payment", async () => {
  api.mockRejectedValue(new Error("offline"));
  const { result, rerender, unmount } = renderHook(({ token }) => useCheckoutReceipt(token), {
    initialProps: { token: null as string | null },
  });
  // A link without a receipt can never be checked, so it reads as invalid rather than temporarily unavailable.
  expect(result.current.status).toBe("INVALID");
  expect(api).not.toHaveBeenCalled();
  await act(async () => rerender({ token: "opaque" }));
  expect(result.current.status).toBe("UNAVAILABLE");
  unmount();
});
it("reports a manual refresh as running until its answer arrives", async () => {
  api.mockResolvedValueOnce("NOT_COMPLETED");
  const { result, unmount } = renderHook(() => useCheckoutReceipt("opaque"));
  await act(async () => {});
  expect(result.current.refreshing).toBe(false);
  let resolve!: (value: PaymentReceiptStatus) => void;
  api.mockImplementationOnce(() => new Promise((r) => { resolve = r; }));
  await act(async () => result.current.refresh());
  expect(result.current.refreshing).toBe(true);
  await act(async () => resolve("CONFIRMED"));
  expect(result.current.refreshing).toBe(false);
  expect(result.current.status).toBe("CONFIRMED");
  unmount();
});

it("treats a receipt the server does not know as invalid, and a failed read as unavailable", async () => {
  api.mockRejectedValueOnce({ status: 404, code: "NOT_FOUND", message: "Receipt not found" });
  const unknown = renderHook(() => useCheckoutReceipt("unknown"));
  await act(async () => undefined);
  expect(unknown.result.current.status).toBe("INVALID");
  unknown.unmount();
  api.mockRejectedValueOnce({ status: 503, code: "UNAVAILABLE", message: "down" });
  const failed = renderHook(() => useCheckoutReceipt("opaque"));
  await act(async () => undefined);
  expect(failed.result.current.status).toBe("UNAVAILABLE");
  failed.unmount();
});
