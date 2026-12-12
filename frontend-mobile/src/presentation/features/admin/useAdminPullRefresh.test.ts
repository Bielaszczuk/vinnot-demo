import { act, renderHook } from "@testing-library/react-native";
import { useAdminPullRefresh } from "./useAdminPullRefresh";

it("refetches every list of the screen and spins until all of them settle, failures included", async () => {
  let finishList!: () => void;
  const list = jest.fn(() => new Promise<void>((resolve) => { finishList = resolve; }));
  const counts = jest.fn(() => Promise.reject(new Error("offline")));
  const { result } = renderHook(() => useAdminPullRefresh(list, counts));
  expect(result.current.refreshing).toBe(false);
  act(() => result.current.onRefresh());
  expect(result.current.refreshing).toBe(true);
  await act(async () => { await Promise.resolve(); });
  expect(list).toHaveBeenCalledTimes(1);
  expect(counts).toHaveBeenCalledTimes(1);
  expect(result.current.refreshing).toBe(true);
  await act(async () => { finishList(); });
  expect(result.current.refreshing).toBe(false);
});
