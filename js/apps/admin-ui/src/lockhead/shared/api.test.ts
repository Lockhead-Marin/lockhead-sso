import { describe, expect, it } from "vitest";
import { lockheadUrl } from "./api";

describe("lockheadUrl", () => {
  it("builds the realm admin path", () => {
    expect(
      lockheadUrl("https://sso.example/", "my realm", "lifecycle", "/users"),
    ).toBe(
      "https://sso.example/admin/realms/my%20realm/lockhead-lifecycle/users",
    );
  });

  it("drops undefined query values and caps max", () => {
    expect(
      lockheadUrl("https://sso.example", "r", "lifecycle", "users", {
        q: "an",
        org: undefined,
        first: 0,
        max: 500,
      }),
    ).toBe(
      "https://sso.example/admin/realms/r/lockhead-lifecycle/users?q=an&first=0&max=100",
    );
  });
});
