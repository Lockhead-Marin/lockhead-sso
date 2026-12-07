# lockhead/themes

Owned by LH-004, LH-016, LH-027, LH-037 (see [backlog](../wiki/backlog.md)).
LH-004 delivers the customer-neutral `lockhead` login and email theme skeleton (T-120, T-128, T-129); page cards add only page templates.

## Themes

The login theme `lockhead` (in `src/main/resources/theme/lockhead/login/`) extends the fork's `keycloak.v3` login theme and overrides the shared layout macros `header.ftl`, `aside.ftl`, `footer.ftl` and `language-selector.ftl`.
The desktop layout is two columns (left intro aside, right form card 420–460 px) and collapses to one column from 360 px (`resources/css/lockhead.css`).
Message bundles `messages_vi`, `messages_en`, `messages_km` hold all UI text; the Khmer bundle is machine-drafted and marked for native-speaker review.
The accessibility baseline is WCAG 2.1 AA contrast, labelled inputs and visible `:focus-visible` keyboard rings.

The email theme `lockhead` (in `src/main/resources/theme/lockhead/email/`) extends the `base` email theme with a shared HTML `template.ftl` layout and plain-text counterparts in `vi`, `en`, `km`.
Each template id `x-y` renders from `html/x-y.ftl` and `text/x-y.ftl` with the subject key `xYSubject`, following the `lockhead/common` convention fixed by LH-001.

## Brand tokens

Deployment branding is configurable without code changes: `lockheadBrandName`, `lockheadBrandLogoUrl`, `lockheadPrimaryColor`, `lockheadPrimaryHoverColor`, `lockheadAccentColor`, `lockheadFocusColor`, `lockheadSupportContact` and further colour tokens in both `theme.properties` files.
The token defaults resolve from `LOCKHEAD_BRAND_*` environment variables; no customer name or domain appears in any theme file.

## Language switcher

`LockheadLocaleUrls` (Java) and the `localeUrl` function in `language-selector.ftl` build switch URLs for `vi`, `en`, `km` that replace `kc_locale` while preserving every other query parameter, including `client_id`, `redirect_uri`, `state` and `code_challenge` (FR-SSO-01.10).
A small inline script merges the browser's current OIDC parameters into the switch links before navigation.

## Email templates (13)

| Template id | Purpose |
|---|---|
| `lockhead-activation` | Account created, activation link valid 72 h |
| `password-reset` | Reset link, valid 15 min (Keycloak flow) |
| `lockhead-password-changed` | Password changed or reset |
| `lockhead-credential-changed` | Sign-in method added, removed or alternative used |
| `lockhead-new-device` | Login from a new device or location, "Protect my account" link |
| `lockhead-locked` | Temporary lock or MFA lock |
| `lockhead-was-it-you` | Alert rules a, b, e |
| `lockhead-security-alert` | Alert to the security mailbox |
| `lockhead-admin-action` | Lock, force logout or MFA reset by an admin |
| `lockhead-sponsor-reminder` | Contractor expiry in 14 days or sponsor left |
| `lockhead-secret-expiry` | Client or service-account secret expires in 14 days |
| `lockhead-activation-complete` | Activation finished |
| `lockhead-approval-request` | Approval pending or decided |

Email content never includes passwords, codes or tokens ([notifications.md](../wiki/notifications.md)).

## Build and test

```bash
./mvnw -pl lockhead/themes test -Dskip.npm
./mvnw -Pspotless -pl lockhead/themes spotless:apply
```

`LockheadThemesTest` renders the layout macros and all 13 email templates in HTML and text across the three locales and scans theme files for customer branding.
After changing a theme, rebuild `quarkus/dist` (or re-run `kc.sh build`); themes are discovered at build time.
