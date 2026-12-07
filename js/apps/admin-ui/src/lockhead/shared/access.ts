import type { ServerInfoRepresentation } from "@keycloak/keycloak-admin-client/lib/defs/serverInfoRepesentation";
import { LOCKHEAD_ROLES, type LockheadRole } from "./types";

/** Prefix of every SPI and provider id contributed by a Lockhead server module. */
export const LOCKHEAD_PROVIDER_PREFIX = "lockhead";

type ParsedToken = { realm_access?: { roles?: string[] } } | undefined;

/** The Lockhead roles in an access token. */
export function lockheadRolesFromToken(token: ParsedToken): LockheadRole[] {
  const roles = token?.realm_access?.roles ?? [];
  return LOCKHEAD_ROLES.filter((role) => roles.includes(role));
}

/** True when the server runs at least one Lockhead module (an SPI or provider whose id starts with `lockhead`). */
export function hasLockheadModules(
  providers: ServerInfoRepresentation["providers"],
): boolean {
  return Object.entries(providers ?? {}).some(
    ([spi, info]) =>
      spi.startsWith(LOCKHEAD_PROVIDER_PREFIX) ||
      Object.keys(info.providers).some((id) =>
        id.startsWith(LOCKHEAD_PROVIDER_PREFIX),
      ),
  );
}

export type LockheadAccess = {
  /** The Lockhead area is shown at all. */
  enabled: boolean;
  roles: LockheadRole[];
};

export type LockheadAccessInput = {
  /** Realm the admin signed in to. */
  loginRealm: string;
  /** Realm selected in the console. */
  currentRealm: string;
  token: ParsedToken;
  providers: ServerInfoRepresentation["providers"];
};

/**
 * The `iam.*` roles are realm roles of the managed realm, so they only count
 * when the admin signed in to that realm (not, for example, to master).
 */
export function resolveLockheadAccess({
  loginRealm,
  currentRealm,
  token,
  providers,
}: LockheadAccessInput): LockheadAccess {
  const roles =
    loginRealm === currentRealm ? lockheadRolesFromToken(token) : [];
  const enabled = roles.length > 0 && hasLockheadModules(providers);
  return { enabled, roles: enabled ? roles : [] };
}

/** True when access is enabled and holds at least one of `required`. */
export function hasAnyLockheadRole(
  access: LockheadAccess,
  required: LockheadRole[],
): boolean {
  return access.enabled && required.some((role) => access.roles.includes(role));
}
