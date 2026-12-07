<#-- Lockhead language switcher for vi, en, km that preserves all request query parameters (FR-SSO-01.10) -->
<#function localeUrl baseUrl langTag>
  <#local raw = (baseUrl!'')>
  <#local fragment = ''>
  <#if raw?contains('#')>
    <#local fragment = '#' + raw?keep_after('#')>
    <#local raw = raw?keep_before('#')>
  </#if>
  <#if raw?contains('?')>
    <#local path = raw?keep_before('?')>
    <#local query = raw?keep_after('?')>
    <#local parts = []>
    <#local replaced = false>
    <#list query?split('&') as param>
      <#if param?has_content>
        <#local name = param?contains('=')?then(param?keep_before('='), param)>
        <#if name == 'kc_locale'>
          <#if !replaced>
            <#local parts = parts + ['kc_locale=' + langTag]>
            <#local replaced = true>
          </#if>
        <#else>
          <#local parts = parts + [param]>
        </#if>
      </#if>
    </#list>
    <#if !replaced>
      <#local parts = parts + ['kc_locale=' + langTag]>
    </#if>
    <#return path + '?' + parts?join('&') + fragment>
  <#else>
    <#return raw + '?kc_locale=' + langTag + fragment>
  </#if>
</#function>

<#macro select>
  <#local currentTag = (locale.currentLanguageTag)!(lang!'vi')>
  <#local baseRequestUrl = (requestUri)!(url.loginRestartFlowUrl)!''>
  <div class="lockhead-language-switcher" role="navigation" aria-label="${msg("languages")}">
    <span class="lockhead-language-switcher__globe" aria-hidden="true">
      <svg viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="1.6">
        <circle cx="10" cy="10" r="7.5"/>
        <path d="M2.8 10h14.4M10 2.5c2.2 2.1 3.4 4.7 3.4 7.5s-1.2 5.4-3.4 7.5c-2.2-2.1-3.4-4.7-3.4-7.5S7.8 4.6 10 2.5z"/>
      </svg>
    </span>
    <#if (locale.supported)?? && (locale.supported?size gt 0)>
      <ul class="lockhead-locale-links">
        <#list locale.supported as l>
          <#local targetHref = baseRequestUrl?has_content?then(localeUrl(baseRequestUrl, l.languageTag), localeUrl(l.url, l.languageTag))>
          <li>
            <a class="lockhead-locale-link"
               data-locale="${l.languageTag}"
               lang="${l.languageTag}"
               href="${targetHref}"
               <#if l.languageTag == currentTag>aria-current="true"</#if>>${l.label}</a>
          </li>
        </#list>
      </ul>
    <#else>
      <ul class="lockhead-locale-links">
        <#list ["vi", "en", "km"] as tag>
          <#local targetHref = localeUrl(baseRequestUrl, tag)>
          <li>
            <a class="lockhead-locale-link"
               data-locale="${tag}"
               lang="${tag}"
               href="${targetHref}"
               <#if tag == currentTag>aria-current="true"</#if>>${msg("locale_" + tag)}</a>
          </li>
        </#list>
      </ul>
    </#if>
    <script type="module">
      const currentParams = new URLSearchParams(window.location.search);
      const preservedKeys = ["client_id", "redirect_uri", "state", "code_challenge", "code_challenge_method", "response_type", "scope", "nonce", "tab_id", "client_data", "execution"];
      function mergePreservedParams(rawHref, forcedLocale) {
        try {
          const target = new URL(rawHref, window.location.origin);
          for (const key of preservedKeys) {
            if (currentParams.has(key) && !target.searchParams.has(key)) {
              target.searchParams.set(key, currentParams.get(key));
            }
          }
          if (forcedLocale) {
            target.searchParams.set("kc_locale", forcedLocale);
          }
          return target.pathname + target.search + target.hash;
        } catch (err) {
          return rawHref;
        }
      }
      document.querySelectorAll(".lockhead-locale-link[data-locale]").forEach((link) => {
        link.setAttribute("href", mergePreservedParams(link.getAttribute("href"), link.dataset.locale));
      });
    </script>
  </div>
</#macro>
