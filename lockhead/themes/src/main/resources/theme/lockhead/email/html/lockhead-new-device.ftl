<#import "template.ftl" as layout>
<@layout.emailLayout>
${kcSanitize(msg("lockheadNewDeviceBodyHtml", (realmName)!'Lockhead SSO', (device)!'', (location)!'', (ipAddress)!(ip!''), (timestamp)!(time!''), (protectLink)!(link!'')))?no_esc}
</@layout.emailLayout>
