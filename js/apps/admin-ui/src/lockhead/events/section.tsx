import { lazy } from "react";
import type { LockheadSection } from "../shared/types";

const EventsPage = lazy(() => import("./EventsPage"));

const section: LockheadSection = {
  id: "events",
  group: "security",
  order: 30,
  titleKey: "lockhead.section.events",
  roles: ["iam.admin", "iam.auditor"],
  routes: [{ path: "events", element: <EventsPage /> }],
  navPath: "events",
};

export default section;
