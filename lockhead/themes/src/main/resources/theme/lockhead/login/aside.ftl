<#-- Lockhead left intro column for the two-column desktop layout (all strings from message bundles) -->
<#macro content>
  <#local configuredBrand = (properties.lockheadBrandName)!''>
  <#local effectiveBrand = configuredBrand?has_content?then(configuredBrand, ((realm.displayNameHtml)!'')?has_content?then(realm.displayNameHtml, msg("lockheadBrandName")))>
  <#local logoUrl = (properties.lockheadBrandLogoUrl)!''>
  <div class="lockhead-aside">
    <div class="lockhead-aside__brand">
      <#if logoUrl?has_content>
        <img class="lockhead-aside__brand-logo" src="${logoUrl}" alt="${effectiveBrand}" />
      <#else>
        <span class="lockhead-aside__brand-icon" aria-hidden="true">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M12 2L4 5v6.09c0 5.05 3.41 9.76 8 10.91 4.59-1.15 8-5.86 8-10.91V5l-8-3z"/>
            <path d="M9 12l2 2 4-4"/>
          </svg>
        </span>
      </#if>
      <span class="lockhead-aside__brand-name">${kcSanitize(effectiveBrand)?no_esc}</span>
    </div>

    <div class="lockhead-aside__hero">
      <h2 class="lockhead-aside__title">${msg("lockheadIntroTitle")}</h2>
      <p class="lockhead-aside__subtitle">${msg("lockheadIntroSubtitle")}</p>
      <ul class="lockhead-aside__list">
        <li class="lockhead-aside__item">
          <span class="lockhead-aside__badge" aria-hidden="true">
            <svg viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M16.5 5.5L8.25 13.75 3.5 9"/>
            </svg>
          </span>
          <span>${msg("lockheadIntroPointSso")}</span>
        </li>
        <li class="lockhead-aside__item">
          <span class="lockhead-aside__badge" aria-hidden="true">
            <svg viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M10 2.5L4 5v4.6c0 3.8 2.55 7.3 6 8.15 3.45-.85 6-4.35 6-8.15V5l-6-2.5z"/>
            </svg>
          </span>
          <span>${msg("lockheadIntroPointMfa")}</span>
        </li>
        <li class="lockhead-aside__item">
          <span class="lockhead-aside__badge" aria-hidden="true">
            <svg viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="2">
              <circle cx="10" cy="10" r="7"/>
              <path d="M10 6.5v4l2.5 1.5"/>
            </svg>
          </span>
          <span>${msg("lockheadIntroPointDevice")}</span>
        </li>
      </ul>
    </div>

    <p class="lockhead-aside__policy">${msg("lockheadMfaPolicyNotice")}</p>
  </div>
</#macro>
