<#-- Lockhead left intro column for the two-column desktop layout (all strings from message bundles) -->
<#macro content>
  <div class="lockhead-aside">
    <h2 class="lockhead-aside__title">${msg("lockheadIntroTitle")}</h2>
    <p class="lockhead-aside__subtitle">${msg("lockheadIntroSubtitle")}</p>
    <ul class="lockhead-aside__list">
      <li class="lockhead-aside__item">
        <span class="lockhead-aside__badge" aria-hidden="true"></span>
        <span>${msg("lockheadIntroPointSso")}</span>
      </li>
      <li class="lockhead-aside__item">
        <span class="lockhead-aside__badge" aria-hidden="true"></span>
        <span>${msg("lockheadIntroPointMfa")}</span>
      </li>
      <li class="lockhead-aside__item">
        <span class="lockhead-aside__badge" aria-hidden="true"></span>
        <span>${msg("lockheadIntroPointDevice")}</span>
      </li>
    </ul>
    <p class="lockhead-aside__policy">${msg("lockheadMfaPolicyNotice")}</p>
  </div>
</#macro>
