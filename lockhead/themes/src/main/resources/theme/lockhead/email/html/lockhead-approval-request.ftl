<#import "template.ftl" as layout>
<@layout.emailLayout>
${kcSanitize(msg("lockheadApprovalRequestBodyHtml", (realmName)!'Lockhead SSO', (requestType)!(target!''), (status)!'PENDING', (requester)!(actor!''), (reason)!(note!''), (approvalLink)!(link!'')))?no_esc}
</@layout.emailLayout>
