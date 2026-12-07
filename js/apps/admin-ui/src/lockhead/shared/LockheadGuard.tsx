import { PageSection } from "@patternfly/react-core";
import type { PropsWithChildren } from "react";
import { useTranslation } from "react-i18next";
import { PageNotFoundSection } from "../../PageNotFoundSection";
import type { LockheadRole } from "./types";
import { useLockheadAccess } from "./useLockheadAccess";

type LockheadGuardProps = PropsWithChildren<{ roles: LockheadRole[] }>;

/**
 * Renders its children only for an admin holding one of `roles`.
 * Without any Lockhead access the area does not exist, so it shows "not found".
 */
export const LockheadGuard = ({ roles, children }: LockheadGuardProps) => {
  const { t } = useTranslation();
  const { enabled, hasRole } = useLockheadAccess();

  if (!enabled) {
    return <PageNotFoundSection />;
  }

  if (!hasRole(...roles)) {
    return (
      <PageSection data-testid="lockhead-forbidden">
        {t("lockhead.forbidden", { roles: roles.join(", ") })}
      </PageSection>
    );
  }

  return children;
};
