import { formatCurrency } from "./cellarPresentation";

it("keeps the cents of a purchase price and shows whole prices without decimals", () => {
  expect(formatCurrency(1500.5, "es-AR")).toMatch(/1\.500,50/);
  expect(formatCurrency(1500, "es-AR")).toMatch(/1\.500$/);
  expect(formatCurrency(1500.5, "en-US")).toMatch(/1,500\.50/);
  expect(formatCurrency(null, "es-AR")).toBe("—");
  expect(formatCurrency(0, "es-AR")).toBe("—");
});
