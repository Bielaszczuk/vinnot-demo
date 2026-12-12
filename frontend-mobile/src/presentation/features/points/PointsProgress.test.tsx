import { render, screen } from "@testing-library/react-native";
import { PointsProgress } from "./PointsProgress";
import type { PointsSummary } from "@/domain/points/points.types";

jest.mock("react-i18next", () => ({
  useTranslation: () => ({
    t: (key: string, options?: Record<string, unknown>) => (options ? `${key} ${JSON.stringify(options)}` : key),
  }),
}));

// QM4-8: the bar says what it measures, not only "17%".
it("reads the progress bar as the points left to the next seal", () => {
  render(<PointsProgress summary={{ points: 10, tier: "BROTE", tierFloor: 0, nextTier: "PARRA", nextTierAt: 60 } as PointsSummary} />);
  const bar = screen.getByRole("progressbar");
  expect(bar.props.accessibilityLabel).toMatch(/^points\.toNext /);
  expect(screen.getByText(bar.props.accessibilityLabel)).toBeTruthy();
});
