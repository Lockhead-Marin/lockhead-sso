import { lazy } from "react";
import type { LockheadSection } from "../shared/types";

const GroupsPage = lazy(() => import("./GroupsPage"));

const section: LockheadSection = {
  id: "groups",
  group: "identity",
  order: 40,
  titleKey: "lockhead.section.groups",
  roles: ["iam.admin"],
  routes: [{ path: "groups", element: <GroupsPage /> }],
  navPath: "groups",
};

export default section;
