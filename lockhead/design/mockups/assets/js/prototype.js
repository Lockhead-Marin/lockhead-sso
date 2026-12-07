/*
 * Prototype viewer for the Lockhead Liquid Glass mockups (index.html).
 * Not part of any theme: it only frames the screen pages in an iframe at a
 * chosen viewport width so their real media queries apply.
 */
(() => {
  "use strict";

  const SCREENS = [
    {
      id: "login",
      file: "01-login.html",
      code: "MH-01 · 02 · 03 · 04 · 05",
      title: "Đăng nhập, Passkey và TOTP",
      states: [
        ["mh-01", "MH-01 Đăng nhập"],
        ["mh-02", "MH-02 Sai mật khẩu"],
        ["mh-03", "MH-03 Tạm khóa"],
        ["mh-04", "MH-04 Passkey"],
        ["mh-05", "MH-05 Mã TOTP"],
      ],
    },
    {
      id: "groups",
      file: "02-org-tree.html",
      code: "MH-26",
      title: "Cây tổ chức và nhóm chức năng",
      states: [
        ["", "Danh sách cây"],
        ["modal-modal-create-unit", "Modal tạo đơn vị / nhóm"],
        ["modal-modal-unit-detail", "Panel chi tiết đơn vị"],
      ],
    },
    {
      id: "users",
      file: "03-users.html",
      code: "MH-20 · 21 · 23",
      title: "Người dùng và tài khoản thủ công",
      states: [
        ["", "Danh sách người dùng"],
        ["modal-modal-create-user", "MH-21 Tạo tài khoản"],
        ["modal-modal-lock-user", "MH-23 Khóa và đăng xuất"],
      ],
    },
    {
      id: "clients",
      file: "04-clients.html",
      code: "MH-34 · 27 · 28 · 29",
      title: "Ứng dụng kết nối OIDC/SAML",
      states: [
        ["", "Danh mục ứng dụng"],
        ["modal-modal-wizard", "MH-27 Wizard 3 bước"],
        ["secret", "MH-28 Khóa bí mật một lần"],
        ["modal-modal-suspend", "MH-29 Tạm ngưng (lý do)"],
      ],
    },
    {
      id: "approvals",
      file: "05-approvals.html",
      code: "MH-31 · 33 · LH-009",
      title: "Phê duyệt hai người",
      states: [
        ["", "Hộp phê duyệt"],
        ["modal-modal-review", "Xem diff và quyết định"],
        ["alerts", "Tab cảnh báo đăng nhập"],
      ],
    },
    {
      id: "account",
      file: "06-account.html",
      code: "MH-18 · 19",
      title: "Cổng tài khoản cá nhân",
      states: [
        ["", "MH-18 Thông tin cá nhân"],
        ["signin", "MH-18 Phương thức đăng nhập"],
        ["devices", "MH-19 Thiết bị và phiên"],
        ["modal-modal-recovery", "Tạo mã khôi phục (một lần)"],
        ["modal-modal-revoke", "Đăng xuất mọi thiết bị"],
      ],
    },
  ];
  const WIDTHS = [
    ["360", "360"],
    ["768", "768"],
    ["1280", "1280"],
    ["1600", "1600"],
    ["1920", "1920"],
    ["fit", "Vừa khung"],
  ];

  const $ = (s, r = document) => r.querySelector(s);
  const viewer = $("#lh-viewer");
  const gallery = $("#lh-gallery");
  const frame = $("#lh-frame");
  const stage = $("#lh-stage");
  const holder = $("#lh-frame-holder");
  const screenSel = $("#lh-screen");
  const stateSel = $("#lh-state");
  const widthGroup = $("#lh-widths");
  const open = $("#lh-open");
  const sizeOut = $("#lh-size");

  let current = { screen: SCREENS[0], width: "fit", state: "" };

  // gallery cards
  SCREENS.forEach((s, i) => {
    const opt = document.createElement("option");
    opt.value = s.id;
    opt.textContent = `${i + 1}. ${s.title}`;
    screenSel.appendChild(opt);

    const li = document.createElement("li");
    li.className = "lh-gallery__item";
    li.innerHTML = `<a class="lh-gallery__card" href="#view=${s.id}&w=1280">
        <span class="lh-gallery__num" aria-hidden="true">${String(i + 1).padStart(2, "0")}</span>
        <span class="lh-gallery__code">SSO-${s.code}</span>
        <span class="lh-gallery__title">${s.title}</span>
        <span class="lh-gallery__states">${s.states.map((st) => st[1]).join(" · ")}</span>
      </a>
      <a class="lh-gallery__raw" href="${s.file}">Mở trang riêng ↗</a>`;
    gallery.appendChild(li);
  });

  WIDTHS.forEach(([w, label]) => {
    const b = document.createElement("button");
    b.type = "button";
    b.className = "lh-proto__seg";
    b.dataset.w = w;
    b.textContent = label;
    b.setAttribute("aria-pressed", "false");
    b.addEventListener("click", () => go({ width: w }));
    widthGroup.appendChild(b);
  });

  function parse() {
    const p = new URLSearchParams(location.hash.replace(/^#/, ""));
    const screen = SCREENS.find((s) => s.id === p.get("view"));
    return screen ? { screen, width: p.get("w") || "fit", state: p.get("s") || "" } : null;
  }

  function go(patch) {
    const next = { ...current, ...patch };
    if (patch.screen) next.state = patch.state || "";
    const p = new URLSearchParams({ view: next.screen.id, w: next.width });
    if (next.state) p.set("s", next.state);
    location.hash = p.toString();
  }

  function layout() {
    const w = current.width;
    const avail = stage.clientWidth - 32;
    const availH = window.innerHeight - stage.getBoundingClientRect().top - 24;
    let px = w === "fit" ? avail : Number(w);
    const scale = px > avail ? avail / px : 1;
    frame.style.width = px + "px";
    frame.style.height = Math.max(560, availH / scale) + "px";
    frame.style.transform = scale < 1 ? `scale(${scale})` : "";
    holder.style.width = px * scale + "px";
    holder.style.height = Math.max(560, availH / scale) * scale + "px";
    sizeOut.textContent = `${Math.round(px)} px${scale < 1 ? ` · thu nhỏ ${Math.round(scale * 100)}%` : ""}`;
  }

  function render() {
    const parsed = parse();
    document.body.classList.toggle("lh-mode-view", !!parsed);
    viewer.hidden = !parsed;
    stage.hidden = !parsed;
    $("#lh-home").hidden = !!parsed;
    if (!parsed) {
      document.title = "Lockhead SSO · Liquid Glass mockups";
      return;
    }
    const prevScreen = current.screen;
    current = parsed;
    screenSel.value = current.screen.id;
    stateSel.innerHTML = "";
    current.screen.states.forEach(([v, label]) => {
      const o = document.createElement("option");
      o.value = v;
      o.textContent = label;
      stateSel.appendChild(o);
    });
    stateSel.value = current.state;
    widthGroup.querySelectorAll("button").forEach((b) => b.setAttribute("aria-pressed", String(b.dataset.w === current.width)));
    const src = current.screen.file + (current.state ? "#" + current.state : "");
    open.href = src;
    const loaded = frame.dataset.file === current.screen.file && prevScreen === current.screen;
    if (!loaded) {
      frame.dataset.file = current.screen.file;
      frame.src = src;
    } else {
      frame.contentWindow.postMessage({ lhState: current.state }, "*");
    }
    document.title = `${current.screen.title} · Lockhead mockups`;
    layout();
  }

  screenSel.addEventListener("change", () => go({ screen: SCREENS.find((s) => s.id === screenSel.value) }));
  stateSel.addEventListener("change", () => go({ state: stateSel.value }));
  window.addEventListener("hashchange", render);
  window.addEventListener("resize", () => parse() && layout());
  render();
})();
