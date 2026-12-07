<#import "template.ftl" as layout>
<@layout.emailLayout>
${kcSanitize(msg("lockheadWasItYouBodyHtml", (realmName)!'Lockhead SSO', (rule)!(eventSummary!''), (device)!'', (ipAddress)!(ip!''), (timestamp)!(time!''), (protectLink)!(link!'')))?no_esc}
</@layout.emailLayout>
