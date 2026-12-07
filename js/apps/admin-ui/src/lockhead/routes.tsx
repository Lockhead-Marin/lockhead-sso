import type { AppRouteObject } from "../routes";
import { lockheadRoutePath, lockheadSections } from "./registry";
import { LockheadGuard } from "./shared/LockheadGuard";
import type { LockheadSection } from "./shared/types";

/**
 * Admin console routes of all Lockhead sections. The console's own access
 * types do not cover the `iam.*` realm roles, so the route is open to anyone
 * and the guard checks the section roles.
 */
export function sectionRoutes(sections: LockheadSection[]): AppRouteObject[] {
  return sections.flatMap((section) =>
    section.routes.map((route) => ({
      path: lockheadRoutePath(route.path),
      element: (
        <LockheadGuard roles={section.roles}>{route.element}</LockheadGuard>
      ),
      handle: {
        access: "anyone",
        breadcrumb: (t) => t(route.breadcrumbKey ?? section.titleKey),
      },
    })),
  );
}

const routes: AppRouteObject[] = sectionRoutes(lockheadSections);

export default routes;
