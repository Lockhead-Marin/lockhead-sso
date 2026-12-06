import type KeycloakAdminClient from "@keycloak/keycloak-admin-client";
import { fetchWithError } from "@keycloak/keycloak-admin-client";
import { getAuthorizationHeaders } from "../../utils/getAuthorizationHeaders";
import { joinPath } from "../../utils/joinPath";

/** Page size cap of the Lockhead admin API (`?first=&max=`, max 100). */
export const LOCKHEAD_MAX_PAGE_SIZE = 100;

export type LockheadQuery = Record<
  string,
  string | number | boolean | undefined
>;

export type LockheadRequest = {
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
  query?: LockheadQuery;
  body?: unknown;
};

/**
 * Builds `<base>/admin/realms/<realm>/lockhead-<module>/<path>?<query>`
 * (the `lockhead-<module>` admin resource of a Lockhead module, LH-001);
 * drops undefined query values and caps `max`.
 */
export function lockheadUrl(
  baseUrl: string,
  realm: string,
  module: string,
  path: string,
  query: LockheadQuery = {},
): string {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query)) {
    if (value === undefined) continue;
    const capped =
      key === "max" ? Math.min(Number(value), LOCKHEAD_MAX_PAGE_SIZE) : value;
    params.append(key, String(capped));
  }
  const url = joinPath(
    baseUrl,
    "admin/realms",
    encodeURIComponent(realm),
    `lockhead-${module}`,
    path,
  );
  const search = params.toString();
  return search ? `${url}?${search}` : url;
}

/**
 * Calls an admin endpoint of Lockhead module `module` (for example `lifecycle`)
 * in the selected realm with the admin token.
 * Errors (RFC 9457 Problem Details) are thrown as `NetworkError`.
 * Returns `undefined` for an empty response body.
 */
export async function lockheadFetch<T>(
  adminClient: KeycloakAdminClient,
  module: string,
  path: string,
  { method = "GET", query, body }: LockheadRequest = {},
): Promise<T | undefined> {
  const accessToken = await adminClient.getAccessToken();
  const headers = new Headers([
    ...new Headers(adminClient.getRequestOptions()?.headers).entries(),
    ...Object.entries(getAuthorizationHeaders(accessToken)),
  ]);
  if (body !== undefined) {
    headers.set("Content-Type", "application/json");
  }

  const response = await fetchWithError(
    lockheadUrl(
      adminClient.baseUrl,
      adminClient.realmName,
      module,
      path,
      query,
    ),
    {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    },
  );

  const text = await response.text();
  return text ? (JSON.parse(text) as T) : undefined;
}
