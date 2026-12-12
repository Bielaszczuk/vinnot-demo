import { act, renderHook } from "@testing-library/react-native";
import { Keyboard } from "react-native";
import { useKeyboardVisible } from "./useKeyboardVisible";

it("follows the keyboard as it shows and hides, and stops listening on unmount", () => {
  const listeners: Record<string, () => void> = {};
  const remove = jest.fn();
  let visible = false;
  jest.spyOn(Keyboard, "isVisible").mockImplementation(() => visible);
  jest.spyOn(Keyboard, "addListener").mockImplementation(((event: string, listener: () => void) => {
    listeners[event] = listener;
    return { remove } as never;
  }) as never);

  const { result, unmount } = renderHook(() => useKeyboardVisible());
  expect(result.current).toBe(false);
  visible = true;
  act(() => listeners.keyboardDidShow!());
  expect(result.current).toBe(true);
  visible = false;
  act(() => listeners.keyboardDidHide!());
  expect(result.current).toBe(false);
  unmount();
  expect(remove).toHaveBeenCalledTimes(2);
});
