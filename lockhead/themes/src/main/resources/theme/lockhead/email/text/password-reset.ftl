<#ftl output_format="plainText">
<#assign expirationFormatted><#if linkExpirationFormatter??>${linkExpirationFormatter(linkExpiration!15)}<#else>${(linkExpiration!15)?c}</#if></#assign>
${msg("passwordResetBody", (link)!'', (linkExpiration!15)?c, (realmName)!'Lockhead SSO', expirationFormatted)}
