/**
 * @vitest-environment jsdom
 */
import { cleanup, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { PlaceholderPage } from "./PlaceholderPage";

vi.mock("react-i18next", () => ({
  useTranslation: () => ({ t: (key: string) => key, i18n: { language: "en" } }),
}));

vi.mock("../../components/view-header/ViewHeader", () => ({
  ViewHeader: ({ titleKey, subKey }: { titleKey: string; subKey?: string }) => (
    <div>
      <span data-testid="view-header-title">{titleKey}</span>
      {subKey && <span data-testid="view-header-subkey">{subKey}</span>}
    </div>
  ),
}));

describe("PlaceholderPage", () => {
  afterEach(cleanup);

  it("shows the section title key and the subtitle key", () => {
    render(<PlaceholderPage titleKey="lockhead.section.users" />);

    expect(screen.getByTestId("view-header-title").textContent).toBe(
      "lockhead.section.users",
    );
    expect(screen.getByTestId("view-header-subkey").textContent).toBe(
      "lockhead.placeholder.subtitle",
    );
  });

  it("shows the notice alert and the empty state body key", () => {
    render(<PlaceholderPage titleKey="lockhead.section.users" />);

    expect(
      screen.getByTestId("lockhead-placeholder-notice").textContent,
    ).toContain("lockhead.placeholder.notice");
    expect(screen.getByTestId("lockhead-placeholder").textContent).toContain(
      "lockhead.placeholder.body",
    );
  });
});
