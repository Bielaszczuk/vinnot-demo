import { useSyncExternalStore } from "react";
import { Keyboard } from "react-native";

function subscribe(onChange: () => void) {
  const shown = Keyboard.addListener("keyboardDidShow", onChange);
  const hidden = Keyboard.addListener("keyboardDidHide", onChange);
  return () => {
    shown.remove();
    hidden.remove();
  };
}

const isKeyboardVisible = () => Keyboard.isVisible();

/** Whether the software keyboard is up, as React Native last saw it shown or hidden. */
export function useKeyboardVisible(): boolean {
  return useSyncExternalStore(subscribe, isKeyboardVisible, isKeyboardVisible);
}
