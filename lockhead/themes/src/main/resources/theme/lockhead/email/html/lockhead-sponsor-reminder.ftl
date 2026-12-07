<#import "template.ftl" as layout>
<@layout.emailLayout>
${kcSanitize(msg("lockheadSponsorReminderBodyHtml", (realmName)!'Lockhead SSO', (contractorUsername)!(username!''), (expiryDate)!(daysRemaining!'14'), (reason)!'expiry', (adminLink)!(link!'')))?no_esc}
</@layout.emailLayout>
