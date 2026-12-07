<#import "template.ftl" as layout>
<@layout.emailLayout>
${kcSanitize(msg("lockheadAdminActionBodyHtml", (realmName)!'Lockhead SSO', (action)!'account update', (reason)!'', (timestamp)!(time!'')))?no_esc}
</@layout.emailLayout>
