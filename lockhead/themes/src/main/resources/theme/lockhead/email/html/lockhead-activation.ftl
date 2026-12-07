<#import "template.ftl" as layout>
<@layout.emailLayout>
${kcSanitize(msg("lockheadActivationBodyHtml", (user.username)!(username!''), (realmName)!'Lockhead SSO', (link)!(activationLink!''), (expirationHours!72)?c))?no_esc}
</@layout.emailLayout>
