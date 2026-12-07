# lockhead/password-policy

Owned by LH-006 (see [backlog](../wiki/backlog.md)).

## Password policy providers

The module contributes two realm password policy providers, enabled per realm like any built-in policy.

### `lockhead-not-name` (Not Contains Name)

Rejects passwords that contain the user's first name, last name, full name from the `full_name`/`fullName` attribute, or a full-name combination of first and last name.
Matching ignores case and Vietnamese diacritics (including `đ`/`Đ` folded to `d`) and ignores separators inside the name.
Name tokens shorter than two characters are skipped, so single-letter names do not reject everything.
Errors are reported with the message key `invalidPasswordNotContainsNameMessage`.

### `lockhead-breached-password` (Not in Breached Password List)

Rejects candidate passwords found in the packaged common-password lists (see below).
Lookups are case-insensitive, and Vietnamese diacritics are folded before lookup so `MậtKhẩu123` matches `matkhau123`.
Errors are reported with the message key `invalidPasswordBlacklistedMessage`.
The provider never logs candidate passwords.

## Live rule check endpoint

`POST /realms/{realm}/lockhead-password-policy/check` with body `{"password": "..."}` powers the live password checklist (MH-08) while the user types.
The response reports `valid` plus per-rule flags (`breached`, `containsName`, `containsUsername`, `containsEmail`, `lengthValid`, `historyMatch`) and the list of `failedRules` rule ids.
Length is valid between 12 and 128 code points.
The name, breached-list, history (when enabled in the realm policy), username and email rules are evaluated server side.
The endpoint answers `401` unless a valid login (authentication/user session, auth session cookie) or action session is resolvable for the caller.
It is rate limited per session and client IP with a sliding window of 30 requests per 60 seconds (configurable only in code), returning `429` with `Retry-After: 60`.
Responses carry `Cache-Control: no-store`.
The candidate password is never echoed in any response and the request payload's `toString` is redacted so it can never be logged.

## Common password lists

Both lists are plain-text classpath resources in this module, one lowercase password per line, `#` lines ignored.

`src/main/resources/common-passwords.txt` — about 100,000 global common passwords.
Derived from public frequency-ranked password-compromise compilations, principally the [SecLists](https://github.com/danielmiessler/SecLists) million-list (MIT licence), trimmed to the most frequent entries and re-normalised for this module.
Redistributed under this repository's licence alongside the upstream MIT licence.

`src/main/resources/common-passwords-vi.txt` — about 2,300 Vietnamese common passwords.
Curated for this project from Vietnamese password-choice patterns (`mật khẩu`, `anh yêu em`, …), stored without diacritics.
Project-owned content with no third-party licence.
