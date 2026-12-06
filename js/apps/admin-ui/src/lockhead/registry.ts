import {
  LOCKHEAD_GROUPS,
  type LockheadGroup,
  type LockheadSection,
} from "./shared/types";

/** Base path of the Lockhead area below the realm. */
export const LOCKHEAD_BASE_PATH = "lockhead";

// Every `src/lockhead/<id>/section.tsx` registers itself here; see README.md.
const modules = import.meta.glob<LockheadSection>("./*/section.tsx", {
  eager: true,
  import: "default",
});

export function sortSections(sections: LockheadSection[]): LockheadSection[] {
  return [...sections].sort(
    (a, b) =>
      LOCKHEAD_GROUPS.indexOf(a.group) - LOCKHEAD_GROUPS.indexOf(b.group) ||
      a.order - b.order ||
      a.id.localeCompare(b.id),
  );
}

export const lockheadSections: LockheadSection[] = sortSections(
  Object.values(modules),
);

/** Sections with a navigation entry, grouped in display order; empty groups are left out. */
export function navGroups(
  sections: LockheadSection[],
): { group: LockheadGroup; sections: LockheadSection[] }[] {
  return LOCKHEAD_GROUPS.map((group) => ({
    group,
    sections: sortSections(
      sections.filter((s) => s.group === group && s.navPath !== undefined),
    ),
  })).filter(({ sections }) => sections.length > 0);
}

/** Full route path of a section path, for example `/:realm/lockhead/users`. */
export const lockheadRoutePath = (path: string) =>
  `/:realm/${LOCKHEAD_BASE_PATH}/${path}`;

/** Link target below a realm, for example `/master/lockhead/users`. */
export const toLockhead = (realm: string, path: string) =>
  `/${encodeURIComponent(realm)}/${LOCKHEAD_BASE_PATH}/${path}`;
