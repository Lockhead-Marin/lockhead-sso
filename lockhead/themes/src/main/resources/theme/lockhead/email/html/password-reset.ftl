<#import "template.ftl" as layout>
<#assign expirationFormatted><#if linkExpirationFormatter??>${linkExpirationFormatter(linkExpiration!15)}<#else>${(linkExpiration!15)?c}</#if></#assign>
<@layout.emailLayout>
${kcSanitize(msg("passwordResetBodyHtml", (link)!'', (linkExpiration!15)?c, (realmName)!'Lockhead SSO', expirationFormatted))?no_esc}
</@layout.emailLayout>
