<#-- Lockhead login brand header with configurable logo and product name -->
<#macro content brandName=(realm.displayNameHtml)!''>
  <#local configuredBrand = (properties.lockheadBrandName)!''>
  <#local effectiveBrand = configuredBrand?has_content?then(configuredBrand, brandName?has_content?then(brandName, msg("lockheadBrandName")))>
  <#local logoUrl = (properties.lockheadBrandLogoUrl)!''>
  <div id="kc-header-wrapper" class="${properties.kcLoginBrand!} lockhead-brand"
       style="--lockhead-brand-primary: ${(properties.lockheadPrimaryColor)!'#0f4c81'}; --lockhead-brand-primary-hover: ${(properties.lockheadPrimaryHoverColor)!'#0a355c'}; --lockhead-brand-accent: ${(properties.lockheadAccentColor)!'#1d70b8'}; --lockhead-focus-ring: ${(properties.lockheadFocusColor)!'#0f4c81'};">
    <#if logoUrl?has_content>
      <img class="lockhead-brand__logo" src="${logoUrl}" alt="${effectiveBrand}" />
    <#else>
      <svg class="lockhead-brand__shield" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true" role="img">
        <path d="M12 2L4 5v6.09c0 5.05 3.41 9.76 8 10.91 4.59-1.15 8-5.86 8-10.91V5l-8-3z"/>
        <path d="M9 12l2 2 4-4"/>
      </svg>
    </#if>
    <span class="lockhead-brand__title">${kcSanitize(effectiveBrand)?no_esc}</span>
  </div>
</#macro>
