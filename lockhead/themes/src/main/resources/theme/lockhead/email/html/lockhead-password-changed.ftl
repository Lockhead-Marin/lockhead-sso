<#import "template.ftl" as layout>
<@layout.emailLayout>
${kcSanitize(msg("lockheadPasswordChangedBodyHtml", (realmName)!'Lockhead SSO', (timestamp)!(time!''), (ipAddress)!(ip!''), (device)!''))?no_esc}
</@layout.emailLayout>
