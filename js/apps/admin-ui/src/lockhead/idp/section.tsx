import { lazy } from "react";
import type { LockheadSection } from "../shared/types";

const IdpPage = lazy(() => import("./IdpPage"));

const section: LockheadSection = {
  id: "idp",
  group: "security",
  order: 20,
  titleKey: "lockhead.section.idp",
  roles: ["iam.admin"],
  routes: [{ path: "idp", element: <IdpPage /> }],
  navPath: "idp",
};

export default section;
