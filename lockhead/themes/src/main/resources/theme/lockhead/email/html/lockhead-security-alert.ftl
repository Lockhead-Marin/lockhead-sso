<#import "template.ftl" as layout>
<@layout.emailLayout>
${kcSanitize(msg("lockheadSecurityAlertBodyHtml", (realmName)!'Lockhead SSO', (severity)!'HIGH', (rule)!(alertType!''), (targetUser)!(username!''), (ipAddress)!(ip!''), (timestamp)!(time!''), (alertLink)!(link!'')))?no_esc}
</@layout.emailLayout>
