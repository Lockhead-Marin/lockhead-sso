import { describe, expect, it } from "vitest";
import { lockheadUrl } from "./api";

describe("lockheadUrl", () => {
  it("builds the realm admin path", () => {
    expect(lockheadUrl("https://sso.example/", "my realm", "/users")).toBe(
      "https://sso.example/admin/realms/my%20realm/lockhead/users",
    );
  });

  it("drops undefined query values and caps max", () => {
    expect(
      lockheadUrl("https://sso.example", "r", "users", {
        q: "an",
        org: undefined,
        first: 0,
        max: 500,
      }),
    ).toBe(
      "https://sso.example/admin/realms/r/lockhead/users?q=an&first=0&max=100",
    );
  });
});
