import { lazy } from "react";
import type { LockheadSection } from "../shared/types";

const OffboardingPage = lazy(() => import("./OffboardingPage"));

const section: LockheadSection = {
  id: "offboarding",
  group: "identity",
  order: 30,
  titleKey: "lockhead.section.offboarding",
  roles: ["iam.admin"],
  routes: [{ path: "offboarding", element: <OffboardingPage /> }],
  navPath: "offboarding",
};

export default section;
