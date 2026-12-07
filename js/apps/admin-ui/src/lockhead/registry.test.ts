import { describe, expect, it } from "vitest";
import { lockheadSections, navGroups } from "./registry";
import { sectionRoutes } from "./routes";
import { hasAnyLockheadRole } from "./shared/access";
import type { LockheadRole } from "./shared/types";

const visibleFor = (...roles: LockheadRole[]) =>
  lockheadSections.filter((s) =>
    hasAnyLockheadRole({ enabled: true, roles }, s.roles),
  );

describe("Lockhead section registry", () => {
  it("discovers the nine sections from their directories", () => {
    expect(lockheadSections.map((s) => s.id)).toEqual([
      "users",
      "user-detail",
      "offboarding",
      "groups",
      "clients",
      "service-accounts",
      "policy",
      "idp",
      "events",
    ]);
  });

  it("shows the three groups and every section to iam.admin", () => {
    const visible = visibleFor("iam.admin");
    expect(visible).toHaveLength(9);
    expect(navGroups(visible).map((g) => g.group)).toEqual([
      "identity",
      "applications",
      "security",
    ]);
  });

  it("shows nothing without a Lockhead role", () => {
    expect(visibleFor()).toEqual([]);
    expect(navGroups(visibleFor())).toEqual([]);
  });

  it("limits iam.helpdesk to the user pages", () => {
    expect(visibleFor("iam.helpdesk").map((s) => s.id)).toEqual([
      "users",
      "user-detail",
    ]);
  });

  it("registers one route per section below /:realm/lockhead", () => {
    expect(sectionRoutes(lockheadSections).map((r) => r.path)).toEqual([
      "/:realm/lockhead/users",
      "/:realm/lockhead/users/:userId",
      "/:realm/lockhead/offboarding",
      "/:realm/lockhead/groups",
      "/:realm/lockhead/clients",
      "/:realm/lockhead/service-accounts",
      "/:realm/lockhead/policy",
      "/:realm/lockhead/idp",
      "/:realm/lockhead/events",
    ]);
  });
});
