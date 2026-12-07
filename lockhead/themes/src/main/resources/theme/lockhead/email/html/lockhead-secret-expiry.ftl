<#import "template.ftl" as layout>
<@layout.emailLayout>
${kcSanitize(msg("lockheadSecretExpiryBodyHtml", (realmName)!'Lockhead SSO', (clientId)!(serviceAccount!''), (expiryDate)!(daysRemaining!'14'), (rotateLink)!(link!'')))?no_esc}
</@layout.emailLayout>
