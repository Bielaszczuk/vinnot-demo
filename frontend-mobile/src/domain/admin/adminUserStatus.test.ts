import { adminUserStatus, parseSuspensionReason } from "./adminUserStatus";

describe("adminUserStatus", () => {
  it("names a suspension first, then a disabled account, then a pending email", () => {
    expect(adminUserStatus({ locked: true, enabled: false, emailVerified: false })).toBe("locked");
    expect(adminUserStatus({ locked: false, enabled: false, emailVerified: true })).toBe("disabled");
    expect(adminUserStatus({ locked: false, enabled: true, emailVerified: false })).toBe("unverified");
    expect(adminUserStatus({ locked: false, enabled: true, emailVerified: true })).toBe("active");
  });

  it("keeps an account active when an older payload says nothing about the email", () => {
    expect(adminUserStatus({ locked: false, enabled: true })).toBe("active");
  });
});

describe("parseSuspensionReason", () => {
  it("splits the stored code from the administrator's detail", () => {
    expect(parseSuspensionReason("OTHER: Repeated chargebacks")).toEqual({ code: "OTHER", detail: "Repeated chargebacks" });
    expect(parseSuspensionReason("SPAM")).toEqual({ code: "SPAM", detail: null });
    expect(parseSuspensionReason("TERMS_VIOLATION: ")).toEqual({ code: "TERMS_VIOLATION", detail: null });
  });

  it("shows text without a known code as it is and nothing for an empty reason", () => {
    expect(parseSuspensionReason("Legacy note: kept")).toEqual({ code: null, detail: "Legacy note: kept" });
    expect(parseSuspensionReason("  ")).toBeNull();
    expect(parseSuspensionReason(null)).toBeNull();
  });
});
