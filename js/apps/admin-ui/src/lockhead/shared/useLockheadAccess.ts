import { useEnvironment } from "@keycloak/keycloak-ui-shared";
import { useMemo } from "react";
import { useRealm } from "../../context/realm-context/RealmContext";
import { useServerInfo } from "../../context/server-info/ServerInfoProvider";
import type { Environment } from "../../environment-types";
import type { LockheadRole } from "./types";
import {
  hasAnyLockheadRole,
  resolveLockheadAccess,
  type LockheadAccess,
} from "./access";

export type UseLockheadAccess = LockheadAccess & {
  hasRole: (...roles: LockheadRole[]) => boolean;
};

/** Lockhead roles of the signed-in admin for the selected realm. */
export const useLockheadAccess = (): UseLockheadAccess => {
  const { keycloak, environment } = useEnvironment<Environment>();
  const { realm } = useRealm();
  const { providers } = useServerInfo();
  const token = keycloak.tokenParsed;

  return useMemo(() => {
    const access = resolveLockheadAccess({
      loginRealm: environment.realm,
      currentRealm: realm,
      token,
      providers,
    });
    return {
      ...access,
      hasRole: (...roles: LockheadRole[]) => hasAnyLockheadRole(access, roles),
    };
  }, [environment.realm, realm, token, providers]);
};
