import { lazy } from "react";
import type { LockheadSection } from "../shared/types";

const ClientsPage = lazy(() => import("./ClientsPage"));

const section: LockheadSection = {
  id: "clients",
  group: "applications",
  order: 10,
  titleKey: "lockhead.section.clients",
  roles: ["iam.admin", "iam.auditor", "iam.approver"],
  routes: [{ path: "clients", element: <ClientsPage /> }],
  navPath: "clients",
};

export default section;
