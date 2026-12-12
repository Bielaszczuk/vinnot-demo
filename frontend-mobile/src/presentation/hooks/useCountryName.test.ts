import { act, renderHook } from "@testing-library/react-native";
import i18n from "@/shared/i18n";
import { useCountryName, useSortByCountryName } from "./useCountryName";

describe("useCountryName", () => {
  const previous = i18n.language;

  beforeEach(async () => {
    await act(async () => {
      await i18n.changeLanguage("es-AR");
    });
  });

  afterEach(async () => {
    await act(async () => {
      await i18n.changeLanguage(previous);
    });
  });

  it("follows the active UI language", async () => {
    const { result, rerender } = renderHook(() => useCountryName());
    expect(result.current("Estados Unidos")).toBe("Estados Unidos");

    await act(async () => {
      await i18n.changeLanguage("en-US");
    });
    rerender({});
    expect(result.current("Estados Unidos")).toBe("United States");
    expect(result.current(null)).toBe("");
  });
});

describe("useSortByCountryName", () => {
  const previous = i18n.language;
  afterEach(async () => {
    await act(async () => {
      await i18n.changeLanguage(previous);
    });
  });

  it("orders countries by the name shown in the active language", async () => {
    const countries = [{ name: "Estados Unidos" }, { name: "Alemania" }, { name: "Sudáfrica" }];
    await act(async () => {
      await i18n.changeLanguage("en-US");
    });
    const english = renderHook(() => useSortByCountryName());
    expect(english.result.current(countries, (country) => country.name).map((country) => country.name))
      .toEqual(["Alemania", "Sudáfrica", "Estados Unidos"]);
    await act(async () => {
      await i18n.changeLanguage("es-AR");
    });
    const spanish = renderHook(() => useSortByCountryName());
    expect(spanish.result.current(countries, (country) => country.name).map((country) => country.name))
      .toEqual(["Alemania", "Estados Unidos", "Sudáfrica"]);
  });
});
