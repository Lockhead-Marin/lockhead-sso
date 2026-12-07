/* 04-clients.html: MH-34 catalog, MH-27 wizard, MH-28 one-time secret, MH-29 suspend (sample data only). */
(() => {
  "use strict";
  const { status, tag, icons, esc, fmt, setError, downloadCsv } = window.LHKit;
  const $ = (id) => document.getElementById(id);
  const ISSUER = "https://sso.congty.vn/realms/lockhead";

  // ---- StatCardRow ----
  const stats = [
    ["total", "Tổng ứng dụng", fmt(64), "default", "52 OIDC · 12 SAML", ""],
    ["active", "Đang hoạt động", fmt(57), "success", "Đăng nhập trong 24 giờ: 41", "state=active"],
    ["probe", "Back-channel lỗi", fmt(2), "danger", "HTTP 503 hoặc quá thời gian", "state=probe"],
    ["pending", "Chờ phê duyệt", fmt(3), "warning", "Người duyệt ≠ người đăng ký", "state=pending"],
    ["secret", "Secret sắp hết hạn", fmt(4), "warning", "Trong 30 ngày tới", "state=secret"],
  ];
  $("client-stats").innerHTML = stats
    .map(
      ([id, label, value, tone, cap, f]) =>
        `<div class="pf-v5-c-card pf-m-compact lh-stat-card lh-stat-card--${tone}" data-testid="lockhead-stat-${id}" ${f ? `data-filter-set="${f}" data-filter-set-table="clients-table" role="button" tabindex="0" aria-label="Lọc: ${label}"` : ""}>
      <div class="pf-v5-c-card__title"><h2 class="pf-v5-c-card__title-text">${label}</h2></div>
      <div class="pf-v5-c-card__body"><span class="lh-stat-card__value lh-stat-card__value--${tone}">${value}</span><div class="lh-stat-card__caption">${cap}</div></div>
    </div>`,
    )
    .join("");

  // ---- Catalog rows ----
  // name, client_id, protocol, env, acr, probe [code, text], state, owner, extra filter keys
  const ENV = { prod: "Production", uat: "UAT", dev: "Phát triển" };
  const ST = { active: ["success", "Hoạt động"], pending: ["warning", "Chờ phê duyệt"], suspended: ["neutral", "Tạm ngưng"] };
  const clients = [
    ["Cổng nhân sự nội bộ", "hr-portal-prod", "oidc", "prod", "lockhead-mfa", [200, "200 · 84 ms"], "active", "Khối Nhân sự", ""],
    ["Hệ thống kế toán tổng hợp", "erp-ketoan-prod", "saml", "prod", "lockhead-phr", [200, "200 · 132 ms"], "active", "Khối Tài chính - Kế toán", "secret"],
    ["Cổng thanh toán nhà cung cấp", "ap-payment-prod", "oidc", "prod", "lockhead-phr", [503, "503 · 3 lần liên tiếp"], "active", "Khối Tài chính - Kế toán", "probe"],
    ["Ứng dụng chấm công di động", "cham-cong-mobile", "oidc", "prod", "lockhead-mfa", [200, "200 · 61 ms"], "active", "Khối Nhân sự", ""],
    ["Trung tâm dịch vụ khách hàng", "cskh-console-prod", "oidc", "prod", "lockhead-mfa", [503, "Quá 5 giây"], "active", "Khối Vận hành", "probe secret"],
    ["Wiki kỹ thuật", "wiki-tech-prod", "oidc", "prod", "lockhead-mfa", [200, "200 · 45 ms"], "active", "Khối Công nghệ", ""],
    ["Hệ thống báo cáo quản trị", "bi-report-prod", "saml", "prod", "lockhead-mfa", [200, "200 · 97 ms"], "active", "Khối Công nghệ", "secret"],
    ["Cổng đào tạo trực tuyến", "lms-uat", "oidc", "uat", "lockhead-mfa", [0, "Chưa kiểm tra"], "pending", "Khối Nhân sự", ""],
    ["Quản lý tài sản CNTT", "itam-prod", "oidc", "prod", "lockhead-mfa", [0, "Chưa kiểm tra"], "pending", "Khối Công nghệ", ""],
    ["Kho dữ liệu khách hàng", "cdp-dev", "oidc", "dev", "lockhead-mfa", [200, "200 · 210 ms"], "active", "Khối Vận hành", "secret"],
    ["Cổng tuyển dụng cũ", "tuyen-dung-legacy", "saml", "prod", "lockhead-mfa", [0, "Không kiểm tra khi tạm ngưng"], "suspended", "Khối Nhân sự", ""],
  ];
  const body = $("clients-body");
  const menuItem = (act, i, text, extra = "") =>
    `<li class="pf-v5-c-menu__list-item" role="none"><button class="pf-v5-c-menu__item${act === "suspend" ? " pf-m-danger" : ""}" role="menuitem" type="button" data-act="${act}" data-i="${i}" ${extra}><span class="pf-v5-c-menu__item-main"><span class="pf-v5-c-menu__item-text">${text}</span></span></button></li>`;
  const probeCell = ([code, text]) =>
    code === 200 ? status("success", text) : code === 0 ? status("neutral", text) : status("danger", text);
  const rowHtml = (c, i) => {
    const [name, id, proto, env, acr, probe, state, owner, extra] = c;
    const keys = [state, extra].filter(Boolean).join(" ");
    return `<tr class="pf-v5-c-table__tr" data-protocol="${proto}" data-env="${env}" data-state="${keys}" data-index="${i}">
      <th class="pf-v5-c-table__th" data-label="Ứng dụng" scope="row"><a href="#" data-open-client="${i}"><strong>${esc(name)}</strong></a><span class="lh-sub"><code>${esc(id)}</code>${extra.includes("secret") ? ` · <span class="lh-warn-text">secret hết hạn 02/01/2027</span>` : ""}</span></th>
      <td class="pf-v5-c-table__td lh-nowrap" data-label="Giao thức · môi trường">${tag(proto === "oidc" ? "OIDC" : "SAML 2.0")}<span class="lh-sub">${ENV[env]}</span></td>
      <td class="pf-v5-c-table__td lh-nowrap" data-label="ACR tối thiểu"><code>${esc(acr)}</code></td>
      <td class="pf-v5-c-table__td lh-nowrap" data-label="Back-channel">${probeCell(probe)}</td>
      <td class="pf-v5-c-table__td" data-label="Trạng thái">${status(...ST[state])}</td>
      <td class="pf-v5-c-table__td lh-col-xl" data-label="Chủ sở hữu">${esc(owner)}</td>
      <td class="pf-v5-c-table__td pf-v5-c-table__action" data-label="Thao tác">
        <div class="pf-v5-c-dropdown" data-menu>
          <button class="pf-v5-c-menu-toggle pf-m-plain" type="button" aria-label="Thao tác cho ${esc(name)}" aria-expanded="false" aria-controls="menu-c${i}" data-menu-toggle>${icons.kebab}</button>
          <div class="pf-v5-c-menu lh-menu lh-menu--right" id="menu-c${i}" hidden><div class="pf-v5-c-menu__content"><ul class="pf-v5-c-menu__list" role="menu">
            ${menuItem("detail", i, "Xem cấu hình")}
            ${menuItem("probe", i, "Kiểm tra back-channel ngay", state === "suspended" ? "disabled" : "")}
            ${proto === "oidc" ? menuItem("rotate", i, "Xoay vòng khóa bí mật", state !== "active" ? "disabled" : "") : ""}
            ${state === "suspended" ? menuItem("resume", i, "Yêu cầu bật lại") : menuItem("suspend", i, "Tạm ngưng ứng dụng", state === "pending" ? "disabled" : "")}
          </ul></div></div>
        </div>
      </td>
    </tr>`;
  };
  const render = () => {
    body.innerHTML = clients.map(rowHtml).join("");
    const q = document.querySelector('[data-filter="q"]');
    if (q) q.dispatchEvent(new Event("input"));
  };
  render();

  // ---- Row actions ----
  let target = 2;
  const susSummary = (c) => {
    $("sus-summary").innerHTML = `<div><dt>Ứng dụng</dt><dd>${esc(c[0])}</dd></div><div><dt>client_id</dt><dd><code>${esc(c[1])}</code></dd></div><div><dt>Phiên đang hoạt động</dt><dd>${fmt(312)} phiên</dd></div><div><dt>Chủ sở hữu</dt><dd>${esc(c[7])}</dd></div>`;
  };
  document.addEventListener("click", (e) => {
    const open = e.target.closest("[data-open-client]");
    if (open) {
      e.preventDefault();
      window.LH.toast(`Mở cấu hình ứng dụng (Keycloak ClientDetails): ${clients[open.dataset.openClient][1]}`, "info");
      return;
    }
    const a = e.target.closest("[data-act]");
    if (!a || a.disabled || !a.closest("#clients-table")) return;
    const i = Number(a.dataset.i);
    const c = clients[i];
    if (a.dataset.act === "suspend") {
      target = i;
      susSummary(c);
      $("modal-suspend").dispatchEvent(new CustomEvent("lh:reset-reason"));
      window.LH.openModal("modal-suspend", a.closest("tr").querySelector("[data-menu-toggle]"));
    } else if (a.dataset.act === "probe") {
      const ok = c[5][0] !== 503;
      window.LH.toast(ok ? `${c[1]}: back-channel logout trả về 200` : `${c[1]}: vẫn lỗi 503, đã gửi cảnh báo cho chủ sở hữu`, ok ? "success" : "danger");
    } else if (a.dataset.act === "rotate") {
      window.LH.toast(`Xoay vòng khóa của ${c[1]} cần lý do và hiển thị khóa mới một lần (giống bước 3 của wizard)`, "info");
    } else if (a.dataset.act === "resume") {
      window.LH.toast(`Đã tạo yêu cầu bật lại ${c[1]}; chờ người thứ hai phê duyệt`);
    } else window.LH.toast(`Mở cấu hình ứng dụng: ${c[1]}`, "info");
  });
  $("modal-suspend").addEventListener("lh:open", (e) => {
    if (!e.detail.opener) {
      target = 2;
      susSummary(clients[2]);
    }
  });
  $("sus-confirm").addEventListener("click", () => {
    const c = clients[target];
    c[6] = "suspended";
    c[5] = [0, "Không kiểm tra khi tạm ngưng"];
    c[8] = c[8].replace("probe", "").trim();
    render();
    window.LH.closeModal($("modal-suspend"), { force: true });
    window.LH.toast(`Đã tạm ngưng ${c[1]}${$("sus-revoke").checked ? " và thu hồi token" : ""}; lý do đã được ghi nhật ký`);
  });

  $("filter-probe").addEventListener("click", (e) => {
    e.preventDefault();
    const sel = document.querySelector('[data-filter="state"]');
    sel.value = "probe";
    sel.dispatchEvent(new Event("change"));
    $("clients-table").scrollIntoView({ behavior: "smooth" });
  });
  $("export-clients").addEventListener("click", () => {
    const out = [["Tên", "client_id", "Giao thức", "Môi trường", "ACR", "Back-channel", "Trạng thái", "Chủ sở hữu"]];
    body.querySelectorAll("tr:not([hidden])").forEach((tr) => {
      const c = clients[tr.dataset.index];
      out.push([c[0], c[1], c[2].toUpperCase(), ENV[c[3]], c[4], c[5][1], ST[c[6]][1], c[7]]);
    });
    downloadCsv("lockhead-ung-dung.csv", out);
    window.LH.toast(`Đã xuất ${out.length - 1} ứng dụng, không kèm khóa bí mật`);
  });
  document.querySelectorAll(".lh-stat-card[role=button]").forEach((c) =>
    c.addEventListener("keydown", (e) => {
      if (e.key === "Enter" || e.key === " ") {
        e.preventDefault();
        c.click();
      }
    }),
  );

  // ---- Wizard (MH-27 / MH-28) ----
  const bd = $("modal-wizard");
  const STEPS = ["Thông tin ứng dụng", "Kết nối và phạm vi", "Khóa bí mật và cấu hình"];
  const navLinks = [...bd.querySelectorAll(".pf-v5-c-wizard__nav-link")];
  const next = $("wz-next");
  const back = $("wz-back");
  const cancel = $("wz-cancel");
  let step = 1;
  let created = false;
  let idTouched = false;
  const proto = () => bd.querySelector('input[name="protocol"]:checked').value;
  const slug = (s) =>
    s.normalize("NFD").replace(/[̀-ͯ]/g, "").replace(/đ/gi, "d").toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "").slice(0, 48);
  const TAKEN = ["hr-portal-prod", "erp-ketoan-prod", "ap-payment-prod", "wiki-tech-prod", "cham-cong-mobile"];

  const name = $("wz-name");
  const env = $("wz-env");
  const cid = $("wz-client-id");
  const owner = $("wz-owner");
  const contact = $("wz-contact");
  const autoId = () => {
    if (idTouched) return;
    cid.value = name.value.trim() ? `${slug(name.value)}-${env.value}` : "";
  };
  name.addEventListener("input", () => { autoId(); if (name.getAttribute("aria-invalid") === "true") vName(); dirty(); });
  env.addEventListener("change", () => { autoId(); if (cid.value) vId(); });
  cid.addEventListener("input", () => { idTouched = cid.value !== ""; vId(); dirty(); });
  owner.addEventListener("change", vOwner);
  contact.addEventListener("blur", vContact);

  function vName() { const v = name.value.trim(); return setError(name, v.length < 3 ? "Nhập tên hiển thị từ 3 ký tự." : ""); }
  function vId() {
    const v = cid.value.trim();
    if (!v) return setError(cid, "client_id là bắt buộc.");
    if (!/^[a-z0-9][a-z0-9-]{2,63}$/.test(v)) return setError(cid, "Chỉ chữ thường không dấu, số và dấu gạch ngang; 3–64 ký tự.");
    if (TAKEN.includes(v)) return setError(cid, `client_id “${v}” đã tồn tại.`);
    return setError(cid, "");
  }
  function vOwner() { return setError(owner, owner.value ? "" : "Chọn đơn vị chủ sở hữu."); }
  function vContact() {
    const v = contact.value.trim();
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(v)) return setError(contact, "Nhập email hợp lệ.");
    if (!/@congty\.vn$/i.test(v)) return setError(contact, "Chỉ chấp nhận email nội bộ @congty.vn.");
    return setError(contact, "");
  }
  const isProd = () => env.value === "prod";
  const urlErr = (u, label) => {
    let url;
    try { url = new URL(u); } catch { return `${label}: “${u}” không phải URL hợp lệ.`; }
    if (u.includes("*")) return `${label}: không cho phép ký tự đại diện (*).`;
    if (url.protocol !== "https:" && !(env.value === "dev" && url.hostname === "localhost")) return `${label}: phải dùng HTTPS${env.value === "dev" ? " (trừ localhost)" : ""}.`;
    if (isProd() && /localhost|127\.0\.0\.1/.test(url.hostname)) return `${label}: Production không chấp nhận localhost.`;
    return "";
  };
  function vRedirects() {
    const el = $("wz-redirects");
    const lines = el.value.split("\n").map((s) => s.trim()).filter(Boolean);
    if (!lines.length) return setError(el, "Cần ít nhất một Redirect URI.");
    if (lines.length > 10) return setError(el, "Tối đa 10 Redirect URI.");
    for (const l of lines) { const m = urlErr(l, "Redirect URI"); if (m) return setError(el, m); }
    return setError(el, "");
  }
  const vUrl = (id, label, required) => {
    const el = $(id);
    const v = el.value.trim();
    if (!v) return setError(el, required ? `${label} là bắt buộc.` : "");
    return setError(el, urlErr(v, label));
  };
  function vCcReason() {
    if (!$("wz-flow-cc").checked) return true;
    const el = $("wz-cc-reason");
    return setError(el, el.value.trim().length < 20 ? "Nêu lý do từ 20 ký tự." : "");
  }
  $("wz-flow-cc").addEventListener("change", (e) => {
    $("wz-cc-reason-group").hidden = !e.target.checked;
    if (e.target.checked) { $("wz-public").checked = false; }
  });
  $("wz-public").addEventListener("change", (e) => {
    if (e.target.checked) { $("wz-flow-cc").checked = false; $("wz-cc-reason-group").hidden = true; }
  });
  ["wz-redirects", "wz-logout", "wz-post-logout", "wz-entity", "wz-acs", "wz-slo", "wz-cc-reason"].forEach((id) =>
    $(id).addEventListener("input", (e) => { if (e.target.getAttribute("aria-invalid") === "true") validateStep(2, false); }),
  );
  bd.querySelectorAll('input[name="protocol"]').forEach((r) => r.addEventListener("change", syncProto));
  function syncProto() {
    const p = proto();
    bd.querySelectorAll("[data-proto]").forEach((el) => (el.hidden = el.dataset.proto !== p));
  }

  function validateStep(n, focus = true) {
    let checks = [];
    if (n === 1) checks = [vName, vId, vOwner, vContact].map((f) => [f, null]);
    if (n === 2) {
      checks = proto() === "oidc"
        ? [[vRedirects, "wz-redirects"], [() => vUrl("wz-logout", "Back-channel logout URL", true), "wz-logout"], [() => vUrl("wz-post-logout", "Post-logout URI", false), "wz-post-logout"], [vCcReason, "wz-cc-reason"]]
        : [[() => vUrl("wz-entity", "Entity ID", true), "wz-entity"], [() => vUrl("wz-acs", "ACS URL", true), "wz-acs"], [() => vUrl("wz-slo", "Single Logout URL", true), "wz-slo"]];
    }
    let first = null;
    checks.forEach(([f]) => {
      const ok = f();
      if (!ok && !first) first = bd.querySelector(`[data-wz-step="${n}"] [aria-invalid="true"]`);
    });
    if (first && focus) first.focus();
    return !first;
  }

  function show(n) {
    step = n;
    bd.querySelectorAll("[data-wz-step]").forEach((el) => (el.hidden = Number(el.dataset.wzStep) !== n));
    navLinks.forEach((l, i) => {
      const s = i + 1;
      l.classList.toggle("pf-m-current", s === n);
      l.classList.toggle("pf-m-done", s < n);
      if (s === n) l.setAttribute("aria-current", "step"); else l.removeAttribute("aria-current");
      // after creation the earlier steps are locked; before, only visited steps are reachable
      l.disabled = created ? s !== 3 : s > n;
    });
    $("wz-toggle-num").textContent = n;
    $("wz-toggle-name").textContent = STEPS[n - 1];
    back.disabled = n === 1 || created;
    next.textContent = n === 1 ? "Tiếp theo" : n === 2 ? "Tạo ứng dụng" : "Hoàn tất";
    next.classList.toggle("pf-m-danger", false);
    cancel.parentElement.hidden = created;
    if (n === 3) syncDone();
    else next.disabled = false;
    const h = bd.querySelector(`[data-wz-step="${n}"] h2`);
    setTimeout(() => h && h.focus(), 30);
    $("wz-nav").classList.remove("pf-m-expanded");
    $("wz-toggle").setAttribute("aria-expanded", "false");
  }
  const stored = () => (proto() === "oidc" && !$("wz-public").checked ? $("wz-stored") : $("wz-saml-loaded"));
  function syncDone() {
    next.disabled = !stored().checked;
    bd.dataset.confirmClose = stored().checked ? "false" : "true";
    bd.dataset.confirmCloseText = "Bạn chưa xác nhận đã lưu khóa bí mật. Đóng lại thì khóa không thể xem lại. Vẫn đóng?";
  }
  $("wz-stored").addEventListener("change", syncDone);
  $("wz-saml-loaded").addEventListener("change", syncDone);

  const randomSecret = () => {
    const a = new Uint8Array(24);
    crypto.getRandomValues(a);
    return btoa(String.fromCharCode(...a)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
  };
  function create() {
    created = true;
    const id = cid.value.trim();
    const p = proto();
    const pub = p === "oidc" && $("wz-public").checked;
    $("wz-done-id").textContent = id;
    $("wz-secret").value = randomSecret();
    $("wz-secret").type = "password";
    $("wz-secret-box").hidden = p !== "oidc" || pub;
    $("wz-saml-box").hidden = !(p === "saml" || pub);
    if (pub) $("wz-saml-box").querySelector("p").innerHTML = "<strong>Ứng dụng công khai không có khóa bí mật.</strong> PKCE bảo vệ luồng đăng nhập; không nhúng bất kỳ khóa nào vào mã nguồn phía trình duyệt.";
    if (pub) $("wz-saml-box").querySelector("label").textContent = "Tôi đã chuyển cấu hình cho nhóm ứng dụng";
    const eps = p === "oidc"
      ? [["ep-issuer", "Issuer", ISSUER], ["", "Discovery", `${ISSUER}/.well-known/openid-configuration`], ["", "Authorization", `${ISSUER}/protocol/openid-connect/auth`], ["", "Token", `${ISSUER}/protocol/openid-connect/token`], ["", "JWKS", `${ISSUER}/protocol/openid-connect/certs`], ["", "client_id", id]]
      : [["ep-issuer", "IdP Entity ID", ISSUER], ["", "Metadata", `${ISSUER}/protocol/saml/descriptor`], ["", "SSO / SLO", `${ISSUER}/protocol/saml`], ["", "SP Entity ID", $("wz-entity").value.trim()]];
    $("wz-endpoints").innerHTML = eps.map(([eid, k, v]) => `<div><dt>${k}</dt><dd${eid ? ` id="${eid}"` : ""}>${esc(v)}</dd></div>`).join("");
    $("wz-env-file").hidden = p !== "oidc";
    clients.unshift([name.value.trim(), id, p, env.value, $("wz-acr").value, [0, "Chưa kiểm tra"], "pending", owner.value.split(" / ")[0], ""]);
    render();
  }
  next.addEventListener("click", () => {
    if (step === 1) { if (validateStep(1)) { syncProto(); show(2); } return; }
    if (step === 2) {
      if (!validateStep(2)) return;
      next.disabled = true;
      next.classList.add("pf-m-progress", "pf-m-in-progress");
      setTimeout(() => {
        next.classList.remove("pf-m-progress", "pf-m-in-progress");
        create();
        show(3);
      }, 700);
      return;
    }
    window.LH.closeModal(bd, { force: true });
    window.LH.toast(`Đã gửi yêu cầu phê duyệt cho ${$("wz-done-id").textContent}; khóa bí mật đã bị xóa khỏi màn hình`);
  });
  back.addEventListener("click", () => step > 1 && show(step - 1));
  navLinks.forEach((l) => l.addEventListener("click", () => !l.disabled && show(Number(l.dataset.step))));
  $("wz-toggle").addEventListener("click", (e) => {
    const nav = $("wz-nav");
    const open = !nav.classList.contains("pf-m-expanded");
    nav.classList.toggle("pf-m-expanded", open);
    e.currentTarget.setAttribute("aria-expanded", String(open));
  });
  $("wz-env-file").addEventListener("click", () => {
    const id = $("wz-done-id").textContent;
    const txt = `# Lockhead SSO · ${id}\nOIDC_ISSUER=${ISSUER}\nOIDC_CLIENT_ID=${id}\n# Dán khóa bí mật từ kho bí mật, không commit tệp này\nOIDC_CLIENT_SECRET=\nOIDC_REDIRECT_URI=${($("wz-redirects").value.split("\n")[0] || "").trim()}\nOIDC_SCOPES=openid profile email\n`;
    const a = document.createElement("a");
    a.href = URL.createObjectURL(new Blob([txt], { type: "text/plain" }));
    a.download = `${id}.env.example`;
    document.body.appendChild(a);
    a.click();
    setTimeout(() => { URL.revokeObjectURL(a.href); a.remove(); }, 200);
    window.LH.toast("Đã tải tệp .env mẫu (không chứa khóa bí mật)");
  });

  function dirty() {
    if (!created) bd.dataset.confirmClose = name.value || $("wz-redirects").value ? "true" : "false";
    if (!created) bd.dataset.confirmCloseText = "Hủy đăng ký ứng dụng? Dữ liệu đã nhập sẽ mất.";
  }
  function reset() {
    created = false;
    idTouched = false;
    bd.querySelectorAll("form").forEach((f) => f.reset());
    bd.querySelectorAll("[aria-invalid]").forEach((el) => setError(el, null));
    bd.querySelectorAll(".pf-m-success").forEach((el) => el.classList.remove("pf-m-success"));
    $("wz-secret").value = "";
    $("wz-stored").checked = false;
    $("wz-saml-loaded").checked = false;
    $("wz-cc-reason-group").hidden = true;
    bd.dataset.confirmClose = "false";
    syncProto();
    show(1);
  }
  bd.addEventListener("lh:close", reset);
  bd.addEventListener("lh:open", () => { if (!created) show(1); });
  reset();

  // Prototype gallery deep link: #secret opens the wizard on step 3 with sample data
  function showSecretSample() {
    if (location.hash !== "#secret") return;
    window.LH.openModal("modal-wizard");
    name.value = "Cổng chấm công"; autoId();
    owner.selectedIndex = 1; contact.value = "nhom-ung-dung@congty.vn";
    $("wz-redirects").value = "https://cham-cong.congty.vn/auth/callback";
    $("wz-logout").value = "https://cham-cong.congty.vn/auth/backchannel-logout";
    create(); show(3);
  }
  // after lockhead-mockup.js applyState, which closes open modals on every hash change
  window.addEventListener("load", () => setTimeout(showSecretSample, 0));
  window.addEventListener("hashchange", () => setTimeout(showSecretSample, 0));
})();
