import type { ReactNode } from "react";

/** Realm roles that open the Lockhead area (LH-D06). */
export const LOCKHEAD_ROLES = [
  "iam.admin",
  "iam.auditor",
  "iam.helpdesk",
  "iam.approver",
] as const;

export type LockheadRole = (typeof LOCKHEAD_ROLES)[number];

/** Navigation groups of the Lockhead area (SRS §6.1), in display order. */
export const LOCKHEAD_GROUPS = [
  "identity",
  "applications",
  "security",
] as const;

export type LockheadGroup = (typeof LOCKHEAD_GROUPS)[number];

export type LockheadSectionRoute = {
  /** Path below `/:realm/lockhead/`, for example `users` or `users/:userId`. */
  path: string;
  element: ReactNode;
  /** Message key for the breadcrumb; defaults to the section title. */
  breadcrumbKey?: string;
};

/**
 * A Lockhead admin section. Each section lives in its own directory
 * `src/lockhead/<id>/` and default-exports this object from `section.tsx`;
 * the registry discovers it, so no shared file changes when a section is added.
 */
export type LockheadSection = {
  /** Must equal the directory name. */
  id: string;
  group: LockheadGroup;
  /** Sort order inside the group; lower comes first. */
  order: number;
  /** Message key of the section title, shown in the navigation and page header. */
  titleKey: string;
  /** The section is visible to an admin holding at least one of these roles. */
  roles: LockheadRole[];
  routes: LockheadSectionRoute[];
  /** Route path linked from the navigation; omit for pages reached from another page. */
  navPath?: string;
};
