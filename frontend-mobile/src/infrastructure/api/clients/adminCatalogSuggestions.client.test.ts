import { beforeEach, describe, expect, it, jest } from "@jest/globals";
import { http } from "@/infrastructure/api/http";
import { adminCatalogSuggestionsClient } from "./adminCatalogSuggestions.client";

jest.mock("@/infrastructure/api/http", () => ({ http: { get: jest.fn(), post: jest.fn() } }));

const httpMock = http as jest.Mocked<typeof http>;
const bare = <T,>(data: T) => ({ data }) as never;

describe("adminCatalogSuggestionsClient", () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it("pages the pending suggestions and normalizes the Spring page", async () => {
    httpMock.get.mockResolvedValue(bare({ content: [{ id: "s1" }], page: 1, size: 20, totalElements: 21, totalPages: 2 }));
    await expect(adminCatalogSuggestionsClient.list({ page: 1, size: 20 })).resolves.toEqual({
      items: [{ id: "s1" }],
      totalItems: 21,
    });
    expect(httpMock.get).toHaveBeenCalledWith("/admin/wine-catalog-suggestions", { params: { page: 1, size: 20 } });
  });

  it("approves with the chosen catalog entry, or with no body", async () => {
    httpMock.post.mockResolvedValue(bare({ id: "s 1", status: "APPROVED" }));
    await expect(adminCatalogSuggestionsClient.approve("s 1", { catalogId: "region-1" })).resolves.toEqual({
      id: "s 1",
      status: "APPROVED",
    });
    expect(httpMock.post).toHaveBeenLastCalledWith("/admin/wine-catalog-suggestions/s%201/approve", {
      catalogId: "region-1",
    });
    await adminCatalogSuggestionsClient.approve("s1");
    expect(httpMock.post).toHaveBeenLastCalledWith("/admin/wine-catalog-suggestions/s1/approve");
  });

  it("rejects a suggestion", async () => {
    httpMock.post.mockResolvedValue(bare({ id: "s1", status: "REJECTED" }));
    await expect(adminCatalogSuggestionsClient.reject("s1")).resolves.toEqual({ id: "s1", status: "REJECTED" });
    expect(httpMock.post).toHaveBeenCalledWith("/admin/wine-catalog-suggestions/s1/reject");
  });
});
