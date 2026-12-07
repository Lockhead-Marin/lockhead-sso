/**
 * @vitest-environment jsdom
 */
import { cleanup, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { StatCardRow } from "./StatCardRow";

vi.mock("react-i18next", () => ({
  useTranslation: () => ({ t: (key: string) => key, i18n: { language: "en" } }),
}));

describe("StatCardRow", () => {
  afterEach(cleanup);

  it("formats numbers for the user's locale and keeps loading cards empty", () => {
    render(
      <StatCardRow
        stats={[
          { id: "active", labelKey: "lockhead.users.active", value: 1234 },
          { id: "pending", labelKey: "lockhead.users.pending" },
        ]}
      />,
    );

    expect(screen.getByTestId("lockhead-stat-active").textContent).toContain(
      "1,234",
    );
    expect(
      screen.getByTestId("lockhead-stat-pending").textContent,
    ).not.toContain("1,234");
  });

  it("colors the KPI number by tone and shows the translated caption", () => {
    render(
      <StatCardRow
        stats={[
          {
            id: "locked",
            labelKey: "lockhead.users.locked",
            value: 2,
            tone: "danger",
            captionKey: "lockhead.users.lockedCaption",
          },
          {
            id: "enabled",
            labelKey: "lockhead.users.enabled",
            value: 8,
            tone: "success",
          },
        ]}
      />,
    );

    expect(screen.getByTestId("lockhead-stat-locked").className).toContain(
      "lh-stat-card--danger",
    );
    expect(
      screen
        .getByTestId("lockhead-stat-locked")
        .querySelector(".lh-stat-card__value--danger"),
    ).not.toBeNull();
    expect(
      screen
        .getByTestId("lockhead-stat-locked")
        .querySelector(".lh-stat-card__caption")?.textContent,
    ).toBe("lockhead.users.lockedCaption");
    expect(screen.getByTestId("lockhead-stat-enabled").className).toContain(
      "lh-stat-card--success",
    );
  });
});
