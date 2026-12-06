import { lazy } from "react";
import type { LockheadSection } from "../shared/types";

const PolicyPage = lazy(() => import("./PolicyPage"));

const section: LockheadSection = {
  id: "policy",
  group: "security",
  order: 10,
  titleKey: "lockhead.section.policy",
  roles: ["iam.admin", "iam.approver"],
  routes: [{ path: "policy", element: <PolicyPage /> }],
  navPath: "policy",
};

export default section;
