import { lazy } from "react";
import type { LockheadSection } from "../shared/types";

const UserDetailPage = lazy(() => import("./UserDetailPage"));

const section: LockheadSection = {
  id: "user-detail",
  group: "identity",
  order: 20,
  titleKey: "lockhead.section.user-detail",
  roles: ["iam.admin", "iam.auditor", "iam.helpdesk"],
  routes: [{ path: "users/:userId", element: <UserDetailPage /> }],
};

export default section;
