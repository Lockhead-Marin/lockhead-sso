import { lazy } from "react";
import type { LockheadSection } from "../shared/types";

const ServiceAccountsPage = lazy(() => import("./ServiceAccountsPage"));

const section: LockheadSection = {
  id: "service-accounts",
  group: "applications",
  order: 20,
  titleKey: "lockhead.section.service-accounts",
  roles: ["iam.admin"],
  routes: [{ path: "service-accounts", element: <ServiceAccountsPage /> }],
  navPath: "service-accounts",
};

export default section;
