<#import "template.ftl" as layout>
<@layout.emailLayout>
${kcSanitize(msg("lockheadCredentialChangedBodyHtml", (realmName)!'Lockhead SSO', (credentialType)!(method!'MFA'), (action)!'updated', (timestamp)!(time!'')))?no_esc}
</@layout.emailLayout>
