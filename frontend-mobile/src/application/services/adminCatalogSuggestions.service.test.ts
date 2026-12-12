import { beforeEach, describe, expect, it, jest } from "@jest/globals";
import { adminCatalogSuggestionsClient } from "@/infrastructure/api/clients/adminCatalogSuggestions.client";
import type { WineCatalogSuggestionDto } from "@/infrastructure/api/dto/adminCatalogSuggestions.dto";
import { adminCatalogSuggestionsService } from "./adminCatalogSuggestions.service";

jest.mock("@/infrastructure/api/clients/adminCatalogSuggestions.client", () => ({
  adminCatalogSuggestionsClient: { list: jest.fn(), approve: jest.fn(), reject: jest.fn() },
}));

const client = adminCatalogSuggestionsClient as jest.Mocked<typeof adminCatalogSuggestionsClient>;

const region: WineCatalogSuggestionDto = {
  id: "s1",
  wineId: "w1",
  wineName: "Gran Reserva",
  wineryName: "Famiglia Furfaro",
  field: "REGION",
  proposedValue: "Valle de Uco",
  proposedValues: ["Valle de Uco"],
  confidence: "HIGH",
  status: "PENDING",
  proposedComposition: null,
  proposedAltitude: null,
  sources: [{ url: "https://bodega.example/gran-reserva", title: "Gran Reserva" }],
  catalogMatch: { id: "r1", name: "Valle de Uco" },
  createdAt: "2026-11-17T10:00:00Z",
  reviewedAt: null,
};

describe("adminCatalogSuggestionsService", () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it("maps the pending page to domain suggestions", async () => {
    client.list.mockResolvedValue({ items: [region], totalItems: 1 });
    await expect(adminCatalogSuggestionsService.list(0, 20)).resolves.toEqual({ items: [region], totalItems: 1 });
    expect(client.list).toHaveBeenCalledWith({ page: 0, size: 20 });
  });

  it("fills missing optional fields with safe defaults", async () => {
    client.list.mockResolvedValue({
      items: [
        {
          ...region,
          field: "GRAPES",
          wineryName: undefined,
          proposedValue: "Malbec, Syrah",
          proposedValues: undefined,
          catalogMatch: undefined,
          reviewedAt: undefined,
          proposedComposition: undefined,
          proposedAltitude: undefined,
          sources: undefined,
        } as unknown as WineCatalogSuggestionDto,
      ],
      totalItems: 1,
    });
    const page = await adminCatalogSuggestionsService.list(0, 20);
    expect(page.items[0]).toMatchObject({
      wineryName: null,
      proposedValues: [],
      catalogMatch: null,
      reviewedAt: null,
      proposedComposition: null,
      proposedAltitude: null,
      sources: [],
    });
  });

  it("maps a blend with its shares, an altitude range and the verified sources", async () => {
    client.list.mockResolvedValue({
      items: [
        {
          ...region,
          id: "s2",
          field: "GRAPES",
          proposedValue: "Merlot, Pinot Noir",
          proposedValues: ["Merlot", "Pinot Noir"],
          proposedComposition: [{ grape: "Merlot", percent: 70 }, { grape: "Pinot Noir", percent: 30 }],
          sources: [
            { url: "https://patagoniawines.example/red-blend", title: " Red Blend " },
            { url: "https://vinos.example/piedra-parada", title: null },
          ],
          catalogMatch: null,
        },
        {
          ...region,
          id: "s3",
          field: "ALTITUDE",
          proposedValue: "1100-1300",
          proposedValues: [],
          proposedAltitude: { minMeters: 1100, maxMeters: 1300 },
          catalogMatch: null,
        },
      ],
      totalItems: 2,
    });
    const page = await adminCatalogSuggestionsService.list(0, 20);
    expect(page.items[0]).toMatchObject({
      field: "GRAPES",
      proposedComposition: [{ grape: "Merlot", percent: 70 }, { grape: "Pinot Noir", percent: 30 }],
      proposedAltitude: null,
      sources: [
        { url: "https://patagoniawines.example/red-blend", title: "Red Blend" },
        { url: "https://vinos.example/piedra-parada", title: null },
      ],
    });
    expect(page.items[1]).toMatchObject({
      field: "ALTITUDE",
      proposedComposition: null,
      proposedAltitude: { minMeters: 1100, maxMeters: 1300 },
    });
  });

  it("approves with the chosen catalog entry only when there is one", async () => {
    client.approve.mockResolvedValue({ ...region, status: "APPROVED" });
    await expect(adminCatalogSuggestionsService.approve("s1", "r2")).resolves.toMatchObject({ status: "APPROVED" });
    expect(client.approve).toHaveBeenLastCalledWith("s1", { catalogId: "r2" });
    await adminCatalogSuggestionsService.approve("s1", null);
    expect(client.approve).toHaveBeenLastCalledWith("s1", undefined);
  });

  it("rejects a suggestion", async () => {
    client.reject.mockResolvedValue({ ...region, status: "REJECTED" });
    await expect(adminCatalogSuggestionsService.reject("s1")).resolves.toMatchObject({ status: "REJECTED" });
    expect(client.reject).toHaveBeenCalledWith("s1");
  });
});
