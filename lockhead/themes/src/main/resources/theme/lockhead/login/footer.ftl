<#-- Lockhead shared login footer (all strings from message bundles) -->
<#macro content>
  <div class="lockhead-footer" role="contentinfo">
    <p class="lockhead-footer__security">${msg("lockheadFooterSecurityNote")}</p>
    <#if (properties.lockheadSupportContact)?has_content>
      <p class="lockhead-footer__support">${msg("lockheadFooterSupport", properties.lockheadSupportContact)}</p>
    <#else>
      <p class="lockhead-footer__support">${msg("lockheadFooterSupportDefault")}</p>
    </#if>
  </div>
</#macro>
