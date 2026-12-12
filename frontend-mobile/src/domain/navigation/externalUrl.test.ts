import { describe, expect, it } from "@jest/globals";
import { isSafeExternalUrl, mailtoUrl, mapsSearchUrl, telUrl } from "./externalUrl";

describe("external URL allow-list", () => {
  it.each([
    "https://bodega.example.com",
    "http://bodega.example.com/visitas?x=1",
    "HTTPS://Bodega.example.com",
    "https://wa.me/5491123456789?text=Hola",
    "https://api.whatsapp.com/send?phone=5491123456789",
    "mailto:contacto@bodega.example.com",
    "tel:+5491123456789",
  ])("allows %s", (url) => {
    expect(isSafeExternalUrl(url)).toBe(true);
  });

  it.each([
    null,
    undefined,
    42,
    "",
    "   ",
    "javascript:alert(1)",
    "JavaScript:alert(1)",
    " javascript:alert(1)",
    "java\nscript:alert(1)",
    "file:///etc/passwd",
    "intent://scan/#Intent;scheme=zxing;end",
    "whatsapp://send?phone=123",
    "vinnot://events/1",
    "data:text/html,<script>alert(1)</script>",
    "https:evil.example.com",
    "https://",
    "//evil.example.com",
    "bodega.example.com",
    "https://bodega.example.com/\u0000",
    "mailto:",
    "tel:",
    `https://${"a".repeat(5000)}.com`,
  ])("rejects %s", (url) => {
    expect(isSafeExternalUrl(url)).toBe(false);
  });
});

describe("contact links", () => {
  it("builds an openable phone link from a formatted number", () => {
    expect(telUrl("+54 (261) 555-12.34")).toBe("tel:+542615551234");
    expect(isSafeExternalUrl(telUrl("+54 261 555 1234"))).toBe(true);
  });

  it("builds an email link without spaces around the address", () => {
    expect(mailtoUrl("  hola@bodega.example ")).toBe("mailto:hola@bodega.example");
  });

  it("builds a maps search for a place or coordinates", () => {
    // iOS opens Apple Maps and other platforms the Google Maps app through its universal link, never the web page.
    expect(mapsSearchUrl("Bodega Norte, Mendoza", "ios")).toBe("https://maps.apple.com/?q=Bodega%20Norte%2C%20Mendoza");
    expect(mapsSearchUrl("Bodega Norte, Mendoza", "android"))
      .toBe("https://www.google.com/maps/search/?api=1&query=Bodega%20Norte%2C%20Mendoza");
    expect(isSafeExternalUrl(mapsSearchUrl("-32.9,-68.8"))).toBe(true);
  });
});
