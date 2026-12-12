import type { ReactNode } from "react";
import { render, screen } from "@testing-library/react-native";
import { LanguageSheet } from "./LanguageSheet";

jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key }) }));
jest.mock("@/presentation/components/ui/BottomSheet", () => {
  const { forwardRef, useImperativeHandle } = jest.requireActual("react");
  return {
    BottomSheetBackdrop: () => null,
    BottomSheetView: ({ children }: { children: ReactNode }) => children,
    BottomSheetScrollView: ({ children }: { children: ReactNode }) => children,
    BottomSheetModal: forwardRef(({ children }: { children: ReactNode }, ref: unknown) => {
      useImperativeHandle(ref, () => ({ present: jest.fn(), dismiss: jest.fn() }));
      return children;
    }),
  };
});

// QM4-8: screen readers announce which language is chosen ("checked"), as for any radio.
it("marks the current language as the checked radio", () => {
  render(<LanguageSheet visible language="es-AR" onSelect={jest.fn()} onClose={jest.fn()} />);
  const radios = screen.getAllByRole("radio");
  expect(radios.map((radio) => radio.props.accessibilityState?.checked)).toEqual([true, false]);
});
