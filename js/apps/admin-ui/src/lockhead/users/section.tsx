import { lazy } from "react";
import type { LockheadSection } from "../shared/types";

const UsersPage = lazy(() => import("./UsersPage"));

const section: LockheadSection = {
  id: "users",
  group: "identity",
  order: 10,
  titleKey: "lockhead.section.users",
  roles: ["iam.admin", "iam.auditor", "iam.helpdesk"],
  routes: [{ path: "users", element: <UsersPage /> }],
  navPath: "users",
};

export default section;
