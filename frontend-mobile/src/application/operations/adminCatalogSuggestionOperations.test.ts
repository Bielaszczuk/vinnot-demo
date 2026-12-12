import { beforeEach, describe, expect, it, jest } from "@jest/globals";
import { adminCatalogSuggestionsService } from "@/application/services/adminCatalogSuggestions.service";
import { executeMutationOperation } from "./mutationHandlers";
import { executeQueryOperation } from "./queryHandlers";
import { mutationTags, queryTags, type CacheTag } from "./types";

jest.mock("@/application/services/adminCatalogSuggestions.service", () => ({
  adminCatalogSuggestionsService: { list: jest.fn(), approve: jest.fn(), reject: jest.fn() },
}));

const service = adminCatalogSuggestionsService as jest.Mocked<typeof adminCatalogSuggestionsService>;

function intersects(provided: CacheTag[], invalidated: CacheTag[]) {
  return provided.some((p) =>
    invalidated.some((i) => typeof i !== "string" && typeof p !== "string" && p.type === i.type && p.id === i.id),
  );
}

describe("admin catalog suggestion operations", () => {
  beforeEach(() => {
    jest.clearAllMocks();
    for (const fn of Object.values(service)) (fn as jest.Mock).mockResolvedValue("result" as never);
  });

  it("routes the queue and both decisions to the service", async () => {
    await executeQueryOperation({ key: "admin.catalogSuggestions.list", params: { page: 2, size: 20 } });
    expect(service.list).toHaveBeenCalledWith(2, 20);
    await executeQueryOperation({ key: "admin.catalogSuggestions.list" });
    expect(service.list).toHaveBeenLastCalledWith(0, 20);
    await executeMutationOperation({ key: "admin.catalogSuggestions.approve", params: { id: "s1", catalogId: "r1" } });
    expect(service.approve).toHaveBeenCalledWith("s1", "r1");
    await executeMutationOperation({ key: "admin.catalogSuggestions.approve", params: { id: "s1" } });
    expect(service.approve).toHaveBeenLastCalledWith("s1", null);
    await executeMutationOperation({ key: "admin.catalogSuggestions.reject", params: { id: "s1" } });
    expect(service.reject).toHaveBeenCalledWith("s1");
  });

  it("refreshes the queue, the wine and the admin wine list after a decision", () => {
    const tags = mutationTags("admin.catalogSuggestions.approve", { wineId: "w1" });
    expect(intersects(queryTags("admin.catalogSuggestions.list"), tags)).toBe(true);
    expect(intersects(queryTags("wine.detail", { id: "w1" }), tags)).toBe(true);
    expect(intersects(queryTags("admin.wines"), tags)).toBe(true);
    expect(intersects(queryTags("admin.catalogSuggestions.list"), mutationTags("admin.catalogSuggestions.reject"))).toBe(
      true,
    );
  });
});
