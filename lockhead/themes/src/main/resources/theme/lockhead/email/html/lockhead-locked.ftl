<#import "template.ftl" as layout>
<@layout.emailLayout>
${kcSanitize(msg("lockheadLockedBodyHtml", (realmName)!'Lockhead SSO', (unlockTime)!(duration!'15m'), (referenceCode)!(reference!''), (resetLink)!(link!'')))?no_esc}
</@layout.emailLayout>
