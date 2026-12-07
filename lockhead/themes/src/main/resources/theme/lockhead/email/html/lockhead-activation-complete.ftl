<#import "template.ftl" as layout>
<@layout.emailLayout>
${kcSanitize(msg("lockheadActivationCompleteBodyHtml", (realmName)!'Lockhead SSO', (user.username)!(username!''), (timestamp)!(time!''), (accountLink)!(link!'')))?no_esc}
</@layout.emailLayout>
