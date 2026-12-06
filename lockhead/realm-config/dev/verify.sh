#!/usr/bin/env bash
# Checks the LH-002 acceptance criteria against a clean development server.
# Usage (from this directory): ./verify.sh
# Needs docker compose, curl, jq, openssl. Recreates the containers of compose.yaml.
set -euo pipefail
cd "$(dirname "$0")"

KC=http://localhost:8080
REALM=${LOCKHEAD_REALM:-lockhead}
CLIENT=lockhead-sample-app
SECRET=dev-sample-secret
REDIRECT=https://app.example.test/callback
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
fail=0
pass() { echo "PASS  $*"; }
bad() { echo "FAIL  $*"; fail=1; }

admin_token() {
  curl -sf -d grant_type=password -d client_id=admin-cli -d username=admin -d password=admin \
    "$KC/realms/master/protocol/openid-connect/token" | jq -r .access_token
}

snapshot() {
  local t; t=$(admin_token)
  { curl -sf -X POST -H "Authorization: Bearer $t" \
      "$KC/admin/realms/$REALM/partial-export?exportClients=true&exportGroupsAndRoles=true"
    curl -sf -H "Authorization: Bearer $t" "$KC/admin/realms/$REALM/users/profile"
  } | jq -S . > "$1"
}

echo "== Clean server, import twice"
docker compose down -v --remove-orphans >/dev/null 2>&1
docker compose up -d --wait keycloak mailpit >/dev/null 2>&1
docker compose run --rm -e IMPORT_CACHE_ENABLED=false realm-import >"$WORK/import1.log" 2>&1 || { cat "$WORK/import1.log"; exit 1; }
snapshot "$WORK/a.json"
docker compose run --rm -e IMPORT_CACHE_ENABLED=false realm-import >"$WORK/import2.log" 2>&1 || { cat "$WORK/import2.log"; exit 1; }
snapshot "$WORK/b.json"
if diff -u "$WORK/a.json" "$WORK/b.json" >"$WORK/diff.txt"; then
  pass "second import leaves the configuration unchanged"
else
  bad "second import changed the configuration:"; cat "$WORK/diff.txt"
fi

echo "== Session and token lifetimes (realm-design.md)"
T=$(admin_token)
# clientSession* = 0 means the refresh token follows the SSO session (30 min idle, 10 h max).
actual=$(curl -sf -H "Authorization: Bearer $T" "$KC/admin/realms/$REALM" | jq -c '{ssoSessionIdleTimeout,ssoSessionMaxLifespan,clientSessionIdleTimeout,clientSessionMaxLifespan,revokeRefreshToken,refreshTokenMaxReuse,accessTokenLifespan,accessCodeLifespan}')
expected='{"ssoSessionIdleTimeout":1800,"ssoSessionMaxLifespan":36000,"clientSessionIdleTimeout":0,"clientSessionMaxLifespan":0,"revokeRefreshToken":true,"refreshTokenMaxReuse":0,"accessTokenLifespan":300,"accessCodeLifespan":60}'
[ "$actual" = "$expected" ] && pass "realm lifetimes $actual" || bad "realm lifetimes $actual"

# PKCE pair for the authorization requests below.
VERIFIER=$(openssl rand -hex 32)
CHALLENGE=$(printf %s "$VERIFIER" | openssl dgst -sha256 -binary | openssl base64 -A | tr '+/' '-_' | tr -d '=')
AUTH="$KC/realms/$REALM/protocol/openid-connect/auth?client_id=$CLIENT&response_type=code&scope=openid&state=s1&nonce=n1"

echo "== FR-SSO-01.01 authorization request checks"
# Refused means no code is issued. With an unregistered redirect URI Keycloak shows an error page;
# with the exactly registered one it returns an OAuth error to that URI (RFC 6749 4.1.2.1, LH-D08).
check_refused() { # $1 label, $2 url
  local out code loc
  out=$(curl -s -o "$WORK/page.html" -w '%{http_code} %{redirect_url}' "$2")
  code=${out%% *}; loc=${out#* }
  if [ -z "$loc" ] && [ "$code" -ge 400 ]; then
    pass "$1: HTTP $code error page, no redirect"
  elif [[ "$loc" == "$REDIRECT"[?#]*error=* && "$loc" != *code=* ]]; then
    pass "$1: OAuth error '$(sed -n 's/.*error=\([^&]*\).*/\1/p' <<<"$loc")' to the registered redirect URI, no code"
  else
    bad "$1: HTTP $code, redirect '$loc'"
  fi
}
check_refused "no PKCE" "$AUTH&redirect_uri=$REDIRECT"
check_refused "plain PKCE" "$AUTH&redirect_uri=$REDIRECT&code_challenge=$VERIFIER&code_challenge_method=plain"
check_refused "redirect URI one character longer" "$AUTH&redirect_uri=${REDIRECT}s&code_challenge=$CHALLENGE&code_challenge_method=S256"
check_refused "redirect URI one character changed" "$AUTH&redirect_uri=${REDIRECT%k}x&code_challenge=$CHALLENGE&code_challenge_method=S256"
check_refused "implicit response type" "${AUTH/response_type=code/response_type=token}&redirect_uri=$REDIRECT&code_challenge=$CHALLENGE&code_challenge_method=S256"
code=$(curl -s -o /dev/null -w '%{http_code}' "$AUTH&redirect_uri=$REDIRECT&code_challenge=$CHALLENGE&code_challenge_method=S256")
[ "$code" = 200 ] && pass "valid request shows the login page" || bad "valid request: HTTP $code"
acct=$(curl -s -L -o /dev/null -w '%{http_code} %{url_effective}' "$KC/realms/$REALM/account")
case "$acct" in 200\ *) pass "account console still loads";; *) bad "account console: $acct";; esac

code=$(curl -s -o "$WORK/reg.json" -w '%{http_code}' -H "Authorization: Bearer $T" -H 'Content-Type: application/json' "$KC/admin/realms/$REALM/clients" \
  -d '{"clientId":"verify-wildcard","redirectUris":["https://app.example.test/*"]}')
[ "$code" = 400 ] && pass "client with a wildcard redirect URI refused: $(cat "$WORK/reg.json")" || bad "wildcard client: HTTP $code"
code=$(curl -s -o "$WORK/ropc.json" -w '%{http_code}' -u "$CLIENT:$SECRET" -d grant_type=password -d username=x -d password=y "$KC/realms/$REALM/protocol/openid-connect/token")
[ "$code" -ge 400 ] && pass "password grant refused: $(cat "$WORK/ropc.json")" || bad "password grant: HTTP $code"

echo "== FR-SSO-01.07 authorization code reuse"
UNAME=verify.$(openssl rand -hex 3)
PASSWORD="Verify-$(openssl rand -hex 8)"
curl -sf -o /dev/null -H "Authorization: Bearer $T" -H 'Content-Type: application/json' "$KC/admin/realms/$REALM/users" -d @- <<EOF
{"username":"$UNAME","email":"$UNAME@example.test","emailVerified":true,"firstName":"Verify","lastName":"User","enabled":true,
 "attributes":{"employee_id":["V$RANDOM"],"org_unit_code":["TEST"],"account_type":["employee"],"source":["manual"]},
 "credentials":[{"type":"password","value":"$PASSWORD","temporary":false}]}
EOF
JAR="$WORK/cookies"
form=$(curl -s -c "$JAR" -b "$JAR" "$AUTH&redirect_uri=$REDIRECT&code_challenge=$CHALLENGE&code_challenge_method=S256")
action=$(printf %s "$form" | grep -o 'action="[^"]*login-actions/authenticate[^"]*"' | head -1 | sed -e 's/^action="//' -e 's/"$//' -e 's/&amp;/\&/g')
loc=$(curl -s -c "$JAR" -b "$JAR" -o /dev/null -w '%{redirect_url}' --data-urlencode "username=$(tr a-z A-Z <<<"$UNAME")" --data-urlencode "password=$PASSWORD" "$action")
CODE=$(printf %s "$loc" | sed -n 's/.*[?&]code=\([^&]*\).*/\1/p')
if [ -z "$CODE" ]; then bad "login did not return a code (redirect '$loc')"; else
  exchange() { curl -s -u "$CLIENT:$SECRET" -d grant_type=authorization_code -d "code=$CODE" -d "redirect_uri=$REDIRECT" -d "code_verifier=$VERIFIER" "$KC/realms/$REALM/protocol/openid-connect/token"; }
  first=$(exchange)
  [ "$(jq -r .expires_in <<<"$first")" = 300 ] && pass "first exchange: access token expires_in 300" || bad "first exchange: $first"
  [ "$(jq -r .refresh_expires_in <<<"$first")" = 1800 ] && pass "refresh token expires_in 1800" || bad "refresh_expires_in $(jq -r .refresh_expires_in <<<"$first")"
  second=$(exchange)
  [ "$(jq -r .error <<<"$second")" = invalid_grant ] && pass "reused code refused: $second" || bad "reused code: $second"
  events=$(curl -sf -H "Authorization: Bearer $(admin_token)" "$KC/admin/realms/$REALM/events?type=CODE_TO_TOKEN_ERROR&client=$CLIENT")
  [ "$(jq length <<<"$events")" -ge 1 ] && pass "CODE_TO_TOKEN_ERROR event recorded" || bad "no CODE_TO_TOKEN_ERROR event"
fi

echo "== LH-D01 no customer name"
if grep -rniE 'm[r]c|mira[c]le' .. >/dev/null; then bad "customer name found:"; grep -rniE 'm[r]c|mira[c]le' ..; else pass "no customer name in lockhead/realm-config"; fi

exit $fail
