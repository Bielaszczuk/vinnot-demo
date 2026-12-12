import { fitContentSnapPoint } from "./useFitContentSnapPoint";

describe("fitContentSnapPoint", () => {
  it("keeps the declared height until the content is measured", () => {
    expect(fitContentSnapPoint({ fallback: 0.5, contentHeight: 0, windowHeight: 667 })).toBe("50%");
  });

  it("keeps the declared height while the content and the handle fit in it", () => {
    expect(fitContentSnapPoint({ fallback: 0.5, contentHeight: 300, windowHeight: 844 })).toBe("50%");
  });

  it("grows to the content plus the handle when the declared height would cut the last button", () => {
    // 50% of a 667-point iPhone SE is 333.5 points; 340 of content and the 24-point handle need 364.
    expect(fitContentSnapPoint({ fallback: 0.5, contentHeight: 340, windowHeight: 667 })).toBe(364);
  });

  it("never grows past 90% of the window, where the content scrolls instead", () => {
    expect(fitContentSnapPoint({ fallback: 0.56, contentHeight: 900, windowHeight: 667 })).toBe(600);
  });
});
