# Lockhead SSO: Liquid Glass HTML mockups

Interactive static mockups of six Lockhead screens in the Liquid Glass style.
They are design references for the React and FreeMarker work; nothing here is built or shipped.

## Opening them

PatternFly CSS comes from the jsDelivr CDN, so a network connection is needed.
Serve the folder over HTTP so the scripts and the viewer iframe work:

```bash
cd lockhead/design/mockups && python3 -m http.server 8765 --bind 127.0.0.1
```

Then open <http://127.0.0.1:8765/index.html>.
The index has a gallery and a prototype bar with a screen picker, a state picker and viewport widths 360, 768, 1280, 1600, 1920 and "fit".
Each screen also works on its own, and a hash selects a state, for example `01-login.html#mh-05` or `04-clients.html#modal-modal-wizard`.

## Screens

| File | Requirements | What to try |
| --- | --- | --- |
| `01-login.html` | MH-01 to MH-05 | Empty submit, password `sai` or under 8 characters (5 times locks), Caps Lock, a username containing `ketoan` for the passkey step (the first attempt simulates a cancel), TOTP `246810` with paste and backspace, the vi/en/km switcher |
| `02-org-tree.html` | MH-26 | Tree expand and collapse (mouse, ArrowLeft/Right), search and filters, stat cards as filters, create unit or group, unit detail tabs, CSV export |
| `03-users.html` | MH-20, MH-21, MH-23 | Filters and stat cards, row kebab menu, create account with validation by account type, lock with mandatory reason |
| `04-clients.html` | MH-34, MH-27, MH-28, MH-29 | Catalog filters, 3-step wizard with per-step validation (OIDC and SAML), one-time secret with copy and a "stored in vault" check, `.env` sample, suspend with reason |
| `05-approvals.html` | Approval inbox, login alerts | Review dialog with a side-by-side JSON diff, approve or reject with a mandatory reason, four-eyes block on your own request, login alert tab |
| `06-account.html` | MH-18, MH-19 | Read-only profile, passkeys and methods (last method cannot be removed), new recovery codes after re-authentication, sessions with "Không phải tôi" and log out everywhere |

Screenshots at 1280 px are in [screenshots/](screenshots/).

## How they map to the code

* Admin screens (02 to 05) use the Keycloak admin console DOM with PatternFly v5 classes: masthead, `PageSidebar` with `NavGroup` sections, `ViewHeader`, `KeycloakDataTable` toolbars, and the Lockhead `StatCardRow`, `ReasonDialog` and `OneTimeSecret` components.
* `assets/css/lockhead-liquid-glass.css` is copied unchanged from `js/apps/admin-ui/src/lockhead/shared/` on branch `lh-liquid-glass`; `lockhead-liquid-glass-ext.css` holds what the mockups add on top and is the candidate for merging back.
* The login page uses the Keycloak login `template.ftl` DOM with PatternFly v6 classes (`pf-v6-c-login__*`, `kc-*` ids). `assets/css/lockhead-login.css` is the theme `lockhead.css` from the same branch, unchanged; `lockhead-login-ext.css` adds the MFA widgets (lock panel, passkey, six-box TOTP).
* The account page follows the account console (`js/apps/account-ui`, PatternFly v6) with `assets/css/lockhead-account.css`.
* `assets/js/lockhead-mockup.js` holds the shared behaviour (modals with focus trap and Esc, menus, tabs, copy, reason gating, tree table, filters, toasts, prototype states). Page scripts only render sample data and page logic.

## Decisions and assumptions

* The account screen uses PatternFly v6 because `account-ui` is on v6, not v5.
* The Lockhead navigation groups sit above the Keycloak "Quản lý" and "Cấu hình" groups; `PageNav.tsx` lists them last, so matching the mockup is a one-line change.
* The users screen has six stat cards as the wiki describes, not five.
* The font is the system stack instead of Red Hat Text, which renders Vietnamese diacritics unevenly.
* Approvals live under "Chính sách và phê duyệt" in the Bảo mật group.
* Khmer covers only the strings that exist in the theme bundles; mockup-only strings fall back to English.
* All names, codes and addresses are invented sample data.
