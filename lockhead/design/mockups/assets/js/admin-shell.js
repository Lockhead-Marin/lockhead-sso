/*
 * Admin console shell for the mockups: the DOM that KeycloakMasthead
 * (js/libs/ui-shared) and PageNav + LockheadNav (js/apps/admin-ui) render
 * with PatternFly v5. Injected so the four admin screens share one copy.
 * Usage: <div class="pf-v5-c-page" data-lh-admin="groups"> ... <main> </div>
 */
(() => {
  "use strict";
  const page = document.querySelector("[data-lh-admin]");
  if (!page) return;
  const active = page.dataset.lhAdmin;

  const icon = {
    bars: '<svg fill="currentColor" height="1em" width="1em" viewBox="0 0 448 512" aria-hidden="true"><path d="M16 132h416c8.837 0 16-7.163 16-16V76c0-8.837-7.163-16-16-16H16C7.163 60 0 67.163 0 76v40c0 8.837 7.163 16 16 16zm0 160h416c8.837 0 16-7.163 16-16v-40c0-8.837-7.163-16-16-16H16c-8.837 0-16 7.163-16 16v40c0 8.837 7.163 16 16 16zm0 160h416c8.837 0 16-7.163 16-16v-40c0-8.837-7.163-16-16-16H16c-8.837 0-16 7.163-16 16v40c0 8.837 7.163 16 16 16z"/></svg>',
    bell: '<svg fill="currentColor" height="1em" width="1em" viewBox="0 0 448 512" aria-hidden="true"><path d="M224 512c35.32 0 63.97-28.65 63.97-64H160.03c0 35.35 28.65 64 63.97 64zm215.39-149.71c-19.32-20.76-55.47-51.99-55.47-154.29 0-77.7-54.48-139.9-127.94-155.16V32c0-17.67-14.32-32-31.98-32s-31.98 14.33-31.98 32v20.84C118.56 68.1 64.08 130.3 64.08 208c0 102.3-36.15 133.53-55.47 154.29-6 6.45-8.66 14.16-8.61 21.71.11 16.4 12.98 32 32.1 32h383.8c19.12 0 32-15.6 32.1-32 .05-7.55-2.61-15.27-8.61-21.71z"/></svg>',
    help: '<svg fill="currentColor" height="1em" width="1em" viewBox="0 0 512 512" aria-hidden="true"><path d="M504 256c0 136.997-111.043 248-248 248S8 392.997 8 256C8 119.083 119.043 8 256 8s248 111.083 248 248zM262.655 90c-54.497 0-89.255 22.957-116.549 63.758-3.536 5.286-2.353 12.415 2.715 16.258l34.699 26.31c5.205 3.947 12.621 3.008 16.665-2.122 17.864-22.658 30.113-35.797 57.303-35.797 20.429 0 45.698 13.148 45.698 32.958 0 14.976-12.363 22.667-32.534 33.976C247.128 238.528 216 254.941 216 296v4c0 6.627 5.373 12 12 12h56c6.627 0 12-5.373 12-12v-1.333c0-28.462 83.186-29.647 83.186-106.667 0-58.002-60.165-102-116.531-102zM256 338c-25.365 0-46 20.635-46 46 0 25.364 20.635 46 46 46s46-20.636 46-46c0-25.365-20.635-46-46-46z"/></svg>',
    caret: '<svg fill="currentColor" height="1em" width="1em" viewBox="0 0 320 512" aria-hidden="true"><path d="M31.3 192h257.3c17.8 0 26.7 21.5 14.1 34.1L174.1 354.8c-7.8 7.8-20.5 7.8-28.3 0L17.2 226.1C4.6 213.5 13.5 192 31.3 192z"/></svg>',
    shield: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 2L4 5v6.09c0 5.05 3.41 9.76 8 10.91 4.59-1.15 8-5.86 8-10.91V5l-8-3z"/><path d="M9 12l2 2 4-4"/></svg>',
  };

  // LockheadNav groups (registry.ts order; titles from lockhead.nav.* / lockhead.section.*)
  const lockhead = [
    ["Định danh", [
      ["users", "Người dùng", "03-users.html"],
      ["offboarding", "Ngừng kích hoạt", null],
      ["groups", "Nhóm và cây tổ chức", "02-org-tree.html"],
    ]],
    ["Ứng dụng", [
      ["clients", "Ứng dụng kết nối", "04-clients.html"],
      ["service-accounts", "Tài khoản dịch vụ", null],
    ]],
    ["Bảo mật", [
      ["policy", "Chính sách và phê duyệt", "05-approvals.html"],
      ["idp", "Nhà cung cấp định danh ngoài", null],
      ["events", "Sự kiện và cảnh báo", null],
    ]],
  ];
  // Keycloak PageNav groups "manage" and "configure"
  const keycloak = [
    ["Quản lý", ["Ứng dụng khách (clients)", "Phạm vi client", "Vai trò realm", "Người dùng (Keycloak)", "Nhóm (Keycloak)", "Phiên", "Sự kiện"]],
    ["Cấu hình", ["Cài đặt realm", "Xác thực", "Nhà cung cấp định danh", "Liên kết người dùng"]],
  ];

  const navItem = ([id, label, href]) => {
    const current = id === active;
    return `<li class="pf-v5-c-nav__item"><a id="nav-item-lockhead-${id}" data-testid="nav-item-lockhead-${id}"
      class="pf-v5-c-nav__link${current ? " pf-m-current" : ""}" ${current ? 'aria-current="page"' : ""}
      href="${href || "#"}" ${href ? "" : 'aria-disabled="true"'}>${label}</a></li>`;
  };
  const group = (title, items, testid) => `<section class="pf-v5-c-nav__section" aria-label="${title}"${testid ? ` data-testid="${testid}"` : ""}>
      <h2 class="pf-v5-c-nav__section-title">${title}</h2>
      <ul class="pf-v5-c-nav__list" role="list">${items}</ul></section>`;

  const masthead = `
  <a class="pf-v5-c-skip-to-content pf-v5-c-button pf-m-primary" href="#kc-main-content-page-container">Bỏ qua tới nội dung</a>
  <header class="pf-v5-c-masthead pf-m-display-inline keycloak__pageheader">
    <span class="pf-v5-c-masthead__toggle">
      <button class="pf-v5-c-button pf-m-plain" type="button" aria-label="Điều hướng chính" aria-expanded="true" data-sidebar-toggle>${icon.bars}</button>
    </span>
    <div class="pf-v5-c-masthead__main">
      <a class="pf-v5-c-masthead__brand lh-brand" href="index.html" aria-label="Lockhead SSO, về danh sách mockup">
        <span class="lh-brand__mark">${icon.shield}</span>
        <span class="lh-brand__text"><strong>Lockhead SSO</strong><small>Bảng điều khiển quản trị</small></span>
      </a>
    </div>
    <div class="pf-v5-c-masthead__content">
      <div class="pf-v5-c-toolbar pf-m-full-height lh-masthead-toolbar">
        <div class="pf-v5-c-toolbar__content">
          <div class="pf-v5-c-toolbar__content-section">
            <div class="pf-v5-c-toolbar__group pf-m-align-right">
              <div class="pf-v5-c-toolbar__item lh-hide-sm">
                <span class="pf-v5-c-label pf-m-outline lh-realm-chip"><span class="pf-v5-c-label__content">Realm: lockhead</span></span>
              </div>
              <div class="pf-v5-c-toolbar__item">
                <a class="pf-v5-c-button pf-m-plain lh-bell" href="05-approvals.html" aria-label="Phê duyệt chờ xử lý: 7">${icon.bell}<span class="lh-bell__badge" aria-hidden="true">7</span></a>
              </div>
              <div class="pf-v5-c-toolbar__item lh-hide-sm">
                <button class="pf-v5-c-button pf-m-plain" type="button" aria-label="Trợ giúp">${icon.help}</button>
              </div>
              <div class="pf-v5-c-toolbar__item">
                <div class="pf-v5-c-dropdown" data-menu>
                  <button class="pf-v5-c-menu-toggle pf-m-plain lh-user-toggle" type="button" aria-label="Tài khoản: Quản trị viên" aria-expanded="false" aria-controls="lh-user-menu" data-menu-toggle>
                    <span class="pf-v5-c-avatar lh-avatar" aria-hidden="true">QT</span>
                    <span class="pf-v5-c-menu-toggle__text lh-hide-sm"><strong>Quản trị viên</strong><small>iam.admin</small></span>
                    <span class="pf-v5-c-menu-toggle__controls">${icon.caret}</span>
                  </button>
                  <div class="pf-v5-c-menu lh-menu lh-menu--right" id="lh-user-menu" hidden>
                    <div class="pf-v5-c-menu__content"><ul class="pf-v5-c-menu__list" role="menu">
                      <li class="pf-v5-c-menu__list-item" role="none"><a class="pf-v5-c-menu__item" role="menuitem" href="06-account.html"><span class="pf-v5-c-menu__item-main"><span class="pf-v5-c-menu__item-text">Quản lý tài khoản</span></span></a></li>
                      <li class="pf-v5-c-menu__list-item" role="none"><button class="pf-v5-c-menu__item" role="menuitem" type="button"><span class="pf-v5-c-menu__item-main"><span class="pf-v5-c-menu__item-text">Ẩn số realm</span></span></button></li>
                      <li class="pf-v5-c-menu__list-item" role="none"><a class="pf-v5-c-menu__item" role="menuitem" href="01-login.html"><span class="pf-v5-c-menu__item-main"><span class="pf-v5-c-menu__item-text">Đăng xuất</span></span></a></li>
                    </ul></div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </header>`;

  const sidebar = `
  <div class="pf-v5-c-page__sidebar keycloak__page_nav__nav lh-sidebar pf-m-expanded">
    <div class="pf-v5-c-page__sidebar-body">
      <nav class="pf-v5-c-nav" aria-label="Toàn cục">
        <h2 class="pf-v5-c-nav__section-title lh-realm-title" style="word-wrap: break-word">
          <span data-testid="currentRealm">Lockhead</span>
          <span class="pf-v5-c-label pf-m-blue pf-m-compact"><span class="pf-v5-c-label__content">Realm hiện tại</span></span>
        </h2>
        ${lockhead.map(([t, items], i) => group(t, items.map(navItem).join(""), `lockhead-nav-${["identity", "applications", "security"][i]}`)).join("")}
        ${keycloak.map(([t, items]) => group(t, items.map((l) => `<li class="pf-v5-c-nav__item"><a class="pf-v5-c-nav__link" href="#" aria-disabled="true">${l}</a></li>`).join(""))).join("")}
      </nav>
    </div>
    <div class="pf-v5-c-page__sidebar-body lh-sidebar__foot">
      <p>Lockhead SSO · phiên bản 26.x-lh</p>
    </div>
  </div>`;

  const main = page.querySelector("main");
  main.insertAdjacentHTML("beforebegin", masthead + sidebar);
  page.querySelectorAll('.pf-v5-c-nav__link[aria-disabled="true"]').forEach((a) =>
    a.addEventListener("click", (e) => {
      e.preventDefault();
      window.LH && window.LH.toast("Màn hình này ngoài phạm vi bộ mockup", "info");
    }),
  );
})();
