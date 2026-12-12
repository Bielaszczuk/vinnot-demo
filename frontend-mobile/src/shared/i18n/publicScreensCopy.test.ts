import { describe, expect, it } from "@jest/globals";
import i18next, { type TFunction } from "i18next";
import esAR from "./locales/es-AR.json";
import enUS from "./locales/en-US.json";

async function translator(lng: "es-AR" | "en-US"): Promise<TFunction> {
  const instance = i18next.createInstance();
  await instance.init({
    lng,
    fallbackLng: false,
    resources: { "es-AR": { translation: esAR }, "en-US": { translation: enUS } },
    interpolation: { escapeValue: false },
  });
  return instance.t;
}

function keys(value: unknown, prefix = ""): string[] {
  if (typeof value !== "object" || value === null) return [prefix];
  return Object.entries(value).flatMap(([key, child]) => keys(child, prefix ? `${prefix}.${key}` : key));
}

describe("legal and public screens copy", () => {
  it("has every public screen text in Spanish and English", () => {
    expect(keys(esAR.publicScreens).sort()).toEqual(keys(enUS.publicScreens).sort());
  });

  it("reads the terms acceptance with its version in each language", async () => {
    expect((await translator("es-AR"))("publicScreens.terms.acceptVersion", { version: "v3" }))
      .toBe("Acepto los Términos de Uso de Vinnot, versión v3.");
    expect((await translator("en-US"))("publicScreens.terms.acceptVersion", { version: "v3" }))
      .toBe("I accept the Vinnot Terms of Use, version v3.");
  });

  it("names every contact topic code in both languages", async () => {
    const es = await translator("es-AR");
    const en = await translator("en-US");
    expect(es("publicScreens.contact.topics.appeal")).toBe("Revisar una decisión");
    expect(en("publicScreens.contact.topics.appeal")).toBe("Review a decision");
    expect(en("publicScreens.contact.send")).toBe("Send enquiry");
  });
});
