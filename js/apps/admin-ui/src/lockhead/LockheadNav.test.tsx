/**
 * @vitest-environment jsdom
 */
import { Nav } from "@patternfly/react-core";
import { cleanup, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { afterEach, describe, expect, it, vi } from "vitest";
import { hasAnyLockheadRole, type LockheadAccess } from "./shared/access";
import { LockheadNav } from "./LockheadNav";

let access: LockheadAccess = { enabled: false, roles: [] };

vi.mock("react-i18next", () => ({
  useTranslation: () => ({ t: (key: string) => key }),
}));
vi.mock("../context/realm-context/RealmContext", () => ({
  useRealm: () => ({ realm: "lockhead" }),
}));
vi.mock("./shared/useLockheadAccess", () => ({
  useLockheadAccess: () => ({
    ...access,
    hasRole: (...roles: LockheadAccess["roles"]) =>
      hasAnyLockheadRole(access, roles),
  }),
}));

const renderNav = () =>
  render(
    <MemoryRouter>
      <Nav>
        <LockheadNav />
      </Nav>
    </MemoryRouter>,
  );

describe("LockheadNav", () => {
  afterEach(cleanup);

  it("shows the three groups and the section links to iam.admin", () => {
    access = { enabled: true, roles: ["iam.admin"] };
    renderNav();

    for (const group of ["identity", "applications", "security"]) {
      expect(screen.getByTestId(`lockhead-nav-${group}`)).toBeTruthy();
    }
    // User details is reached from the user list, not from the navigation.
    expect(screen.getAllByRole("link")).toHaveLength(8);
    expect(
      screen.getByTestId("nav-item-lockhead-users").getAttribute("href"),
    ).toBe("/lockhead/lockhead/users");
  });

  it("shows nothing without Lockhead access", () => {
    access = { enabled: false, roles: [] };
    renderNav();
    expect(screen.queryAllByRole("link")).toHaveLength(0);
    expect(screen.queryByTestId("lockhead-nav-identity")).toBeNull();
  });
});
