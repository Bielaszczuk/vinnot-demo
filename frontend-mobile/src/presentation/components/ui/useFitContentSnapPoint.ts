import { useCallback, useMemo, useState } from "react";
import { useWindowDimensions } from "react-native";

/** Height of the shared sheet handle row: 10 points of padding on each side of a 4-point bar. */
export const SHEET_HANDLE_HEIGHT = 24;

/** Tallest a fitted sheet grows, as a share of the window; longer content scrolls inside it. */
const MAX_FIT_FRACTION = 0.9;

/**
 * The snap point of a short sheet: its declared share of the window, or the measured content
 * plus the handle when that share would cut the last button (a 667-point iPhone SE). Content
 * measured by the shared scroll already includes the bottom safe-area padding.
 */
export function fitContentSnapPoint({
  fallback,
  contentHeight,
  windowHeight,
}: {
  fallback: number;
  contentHeight: number;
  windowHeight: number;
}): string | number {
  const declared = `${Math.round(fallback * 100)}%`;
  if (contentHeight <= 0) return declared;
  const needed = Math.ceil(contentHeight + SHEET_HANDLE_HEIGHT);
  if (needed <= windowHeight * fallback) return declared;
  return Math.min(needed, Math.round(windowHeight * MAX_FIT_FRACTION));
}

/**
 * Snap points for a short sheet without Gorhom's dynamic sizing (it misplaces modals on iOS,
 * #405): pass `onContentSizeChange` to the sheet's scroll view and `snapPoints` to the sheet.
 */
export function useFitContentSnapPoint(fallback: number) {
  const { height: windowHeight } = useWindowDimensions();
  // A measurement belongs to the view it was taken in: a sheet that switches views (and so its
  // declared height) waits for the new content instead of reusing the previous view's height.
  const [measured, setMeasured] = useState({ fallback, height: 0 });
  const contentHeight = measured.fallback === fallback ? measured.height : 0;
  const snapPoints = useMemo(
    () => [fitContentSnapPoint({ fallback, contentHeight, windowHeight })],
    [fallback, contentHeight, windowHeight],
  );
  const onContentSizeChange = useCallback(
    (_width: number, height: number) => setMeasured({ fallback, height }),
    [fallback],
  );
  return { snapPoints, onContentSizeChange };
}
