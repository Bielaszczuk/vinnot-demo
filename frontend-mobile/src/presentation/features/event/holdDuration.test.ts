import { createInstance } from "i18next";
import en from "@/shared/i18n/locales/en-US.json";
import es from "@/shared/i18n/locales/es-AR.json";
import { formatHoldDuration } from "./holdDuration";

async function translator(lng: string, translation: object) {
  const i18n = createInstance();
  await i18n.init({ lng, resources: { [lng]: { translation } }, interpolation: { escapeValue: false } });
  return i18n.t.bind(i18n) as (key: string, options?: Record<string, unknown>) => string;
}

it("says 1440 minutes as one day instead of raw minutes", async () => {
  const t = await translator("en-US", en);
  expect(formatHoldDuration(1440, t)).toBe("1 day");
  expect(formatHoldDuration(90, t)).toBe("1 hour and 30 minutes");
  expect(formatHoldDuration(10080, t)).toBe("7 days");
  expect(formatHoldDuration(5, t)).toBe("5 minutes");
  expect(formatHoldDuration(1500, t)).toBe("1 day and 1 hour");
});

it("speaks Spanish in the Spanish app", async () => {
  const t = await translator("es-AR", es);
  expect(formatHoldDuration(2880, t)).toBe("2 días");
  expect(formatHoldDuration(61, t)).toBe("1 hora y 1 minuto");
});
