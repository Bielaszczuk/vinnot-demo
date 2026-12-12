import { useWindowDimensions } from "react-native";

/**
 * Tallest window, in points, that still counts as short: the 667-point iPhone SE and
 * the 736-point Plus models. A 812-point iPhone mini and taller phones are regular.
 */
export const SHORT_SCREEN_MAX_HEIGHT = 740;

export function isShortScreen(windowHeight: number): boolean {
  return windowHeight <= SHORT_SCREEN_MAX_HEIGHT;
}

/** True on short phones, where screens that share space with a form keep their art small. */
export function useShortScreen(): boolean {
  return isShortScreen(useWindowDimensions().height);
}
