import { describe, expect, it } from "vitest";
import {
  hasAnyLockheadRole,
  hasLockheadModules,
  lockheadRolesFromToken,
  resolveLockheadAccess,
} from "./access";

const spi = (...ids: string[]) => ({
  internal: false,
  providers: Object.fromEntries(ids.map((id) => [id, { order: 0 }])),
});

const withModules = { "lockhead-events": spi("default") };
const withoutModules = { "login-protocol": spi("openid-connect", "saml") };

const token = (...roles: string[]) => ({ realm_access: { roles } });

describe("lockheadRolesFromToken", () => {
  it("keeps only Lockhead roles", () => {
    expect(
      lockheadRolesFromToken(token("staff", "iam.auditor", "iam.admin")),
    ).toEqual(["iam.admin", "iam.auditor"]);
  });

  it("handles a missing token or claim", () => {
    expect(lockheadRolesFromToken(undefined)).toEqual([]);
    expect(lockheadRolesFromToken({})).toEqual([]);
  });
});

describe("hasLockheadModules", () => {
  it("detects a Lockhead SPI", () => {
    expect(hasLockheadModules(withModules)).toBe(true);
  });

  it("detects a Lockhead provider of a core SPI", () => {
    expect(
      hasLockheadModules({ eventsListener: spi("jboss-logging", "lockhead") }),
    ).toBe(true);
  });

  it("is false without Lockhead modules", () => {
    expect(hasLockheadModules(withoutModules)).toBe(false);
    expect(hasLockheadModules(undefined)).toBe(false);
  });
});

describe("resolveLockheadAccess", () => {
  const base = {
    loginRealm: "lockhead",
    currentRealm: "lockhead",
    token: token("iam.admin"),
    providers: withModules,
  };

  it("enables the area for an iam.admin of the selected realm", () => {
    expect(resolveLockheadAccess(base)).toEqual({
      enabled: true,
      roles: ["iam.admin"],
    });
  });

  it("hides the area for a user without Lockhead roles", () => {
    expect(resolveLockheadAccess({ ...base, token: token("staff") })).toEqual({
      enabled: false,
      roles: [],
    });
  });

  it("hides the area when the server has no Lockhead modules", () => {
    expect(
      resolveLockheadAccess({ ...base, providers: withoutModules }).enabled,
    ).toBe(false);
  });

  it("ignores roles from another realm's token", () => {
    expect(
      resolveLockheadAccess({ ...base, loginRealm: "master" }).enabled,
    ).toBe(false);
  });
});

describe("hasAnyLockheadRole", () => {
  it("requires one of the roles", () => {
    const access = { enabled: true, roles: ["iam.helpdesk" as const] };
    expect(hasAnyLockheadRole(access, ["iam.admin", "iam.helpdesk"])).toBe(
      true,
    );
    expect(hasAnyLockheadRole(access, ["iam.admin"])).toBe(false);
    expect(
      hasAnyLockheadRole({ ...access, enabled: false }, ["iam.helpdesk"]),
    ).toBe(false);
  });
});
