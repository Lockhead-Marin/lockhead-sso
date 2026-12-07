/* 06-account.html: MH-18 account info and sign-in methods, MH-19 devices and sessions (sample data only). */
(() => {
  "use strict";
  const $ = (id) => document.getElementById(id);
  const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" })[c]);
  const label = (tone, text, plain) => `<span class="lockhead-label lockhead-label--${tone}${plain ? " lockhead-label--plain" : ""}">${esc(text)}</span>`;
  const toast = (m, v) => window.LH.toast(m, v);
  const LOCK = '<svg viewBox="0 0 448 512" fill="currentColor" aria-hidden="true"><path d="M144 144v48h160v-48a80 80 0 0 0-160 0zm-64 48v-48a144 144 0 0 1 288 0v48h16a64 64 0 0 1 64 64v192a64 64 0 0 1-64 64H64a64 64 0 0 1-64-64V256a64 64 0 0 1 64-64z"/></svg>';
  const KEY = '<svg viewBox="0 0 640 512" fill="currentColor"><path d="M224 256a128 128 0 1 0 0-256 128 128 0 0 0 0 256zm-45 48C80 304 0 384 0 482c0 17 13 30 30 30h388c17 0 30-13 30-30 0-98-80-178-178-178zm427-38a80 80 0 1 0-126 66v130l40 40 40-40-24-24 24-24-20-20a80 80 0 0 0 66-128zm-62-24a20 20 0 1 1 0 40 20 20 0 0 1 0-40z"/></svg>';
  const USB = '<svg viewBox="0 0 640 512" fill="currentColor"><path d="M641 254c0-5-3-9-7-11l-90-54c-8-5-18 1-18 10v35H237c22-34 43-74 70-99 14-12 26-15 36-15h30a48 48 0 1 0 0-32h-30c-23 0-43 9-58 23-38 34-67 99-86 123H122a64 64 0 1 0 0 64h40c19 24 48 89 86 123 15 14 35 23 58 23h37v34c0 13 11 24 24 24h80c13 0 24-11 24-24v-80c0-13-11-24-24-24h-80c-13 0-24 11-24 24v14h-37c-10 0-22-3-36-15-27-25-48-65-70-99h289v35c0 9 10 15 18 10l90-54c4-2 7-6 7-11z"/></svg>';
  const DEV = {
    laptop: '<svg viewBox="0 0 640 512" fill="currentColor" aria-hidden="true"><path d="M128 32C93 32 64 61 64 96v256h64V96h384v256h64V96c0-35-29-64-64-64zM19 384c-11 0-19 8-19 19 0 42 34 77 77 77h486c43 0 77-35 77-77 0-11-8-19-19-19z"/></svg>',
    phone: '<svg viewBox="0 0 384 512" fill="currentColor" aria-hidden="true"><path d="M80 0C44 0 16 28 16 64v384c0 36 28 64 64 64h224c36 0 64-28 64-64V64c0-36-28-64-64-64zm112 432a32 32 0 1 1 0-64 32 32 0 0 1 0 64z"/></svg>',
  };

  // ---- MH-18 personal info (read-only, A02) ----
  const profile = [
    ["Họ và tên", "Nguyễn Văn An"], ["employee_id", "NV-10234"], ["Email công việc", "an.nguyen@congty.vn"],
    ["Đơn vị", "Khối Công nghệ / Phòng Ứng dụng nội bộ"], ["Chức danh", "Chuyên viên phát triển"], ["Quản lý trực tiếp", "Trần Quốc Việt"],
    ["Điện thoại công việc", "024 3xxx 1234 (máy lẻ 512)"],
  ];
  $("ro-list").innerHTML = profile.map(([k, v]) => `<div><dt>${LOCK}${esc(k)}</dt><dd>${esc(v)}</dd></div>`).join("");
  $("request-change").addEventListener("click", () => toast("Đã mở phiếu yêu cầu sửa thông tin gửi phòng Nhân sự (mẫu)", "info"));
  const prefDefault = { lang: "vi", tz: 0 };
  const lang = $("pref-lang"), tz = $("pref-tz"), save = $("pref-save"), undo = $("pref-reset");
  const prefSync = () => {
    const dirty = lang.value !== prefDefault.lang || tz.selectedIndex !== prefDefault.tz;
    save.disabled = !dirty;
    undo.disabled = !dirty;
  };
  lang.addEventListener("change", prefSync);
  tz.addEventListener("change", prefSync);
  undo.addEventListener("click", () => { lang.value = prefDefault.lang; tz.selectedIndex = prefDefault.tz; prefSync(); });
  $("pref-form").addEventListener("submit", () => {
    prefDefault.lang = lang.value;
    prefDefault.tz = tz.selectedIndex;
    prefSync();
    toast("Đã lưu ngôn ngữ và múi giờ; áp dụng từ lần đăng nhập sau");
  });

  // ---- MH-18 methods ----
  // id, kind, name, added, lastUsed
  const passkeys = [
    ["pk1", "passkey", "MacBook Pro (Touch ID)", "02/03/2026", "Hôm nay 08:02"],
    ["pk2", "key", "YubiKey 5C NFC (dự phòng)", "02/03/2026", "18/11/2026"],
  ];
  let totp = true;
  let codesLeft = 3;
  const renderKpis = () => {
    const methods = passkeys.length + (totp ? 1 : 0);
    $("mfa-kpis").innerHTML = [
      ["Phương thức MFA", methods, methods >= 2 ? "success" : "danger", methods >= 2 ? "Đủ dự phòng" : "Nên thêm phương thức dự phòng"],
      ["Passkey / khóa bảo mật", passkeys.length, passkeys.length ? "success" : "danger", "Chống giả mạo trang đăng nhập"],
      ["Mã khôi phục còn lại", `${codesLeft}/10`, codesLeft <= 3 ? "warning" : "success", codesLeft <= 3 ? "Sắp hết, nên tạo bộ mới" : "Đủ dùng"],
      ["Phiên đang mở", sessions.length, "", "Trên " + new Set(sessions.map((s) => s[1])).size + " thiết bị"],
    ]
      .map(([l, v, tone, cap]) => `<div class="lockhead-kpi"><span class="lockhead-kpi__label">${l}</span><span class="lockhead-kpi__value${tone ? ` lockhead-kpi__value--${tone}` : ""}">${v}</span><span class="lockhead-kpi__cap">${cap}</span></div>`)
      .join("");
    $("codes-left-inline").textContent = codesLeft;
    $("recovery-warn").hidden = codesLeft > 3;
    $("codes-label").className = `lockhead-label lockhead-label--${codesLeft <= 3 ? "warning" : "success"}`;
    $("codes-label").textContent = `Còn ${codesLeft}/10`;
  };
  const renderPasskeys = () => {
    $("passkey-list").innerHTML = passkeys.length
      ? passkeys
          .map(([id, kind, name, added, last]) => `<div class="lockhead-method">
        <span class="lockhead-method__icon" aria-hidden="true">${kind === "key" ? USB : KEY}</span>
        <div><div class="lockhead-method__title">${esc(name)} ${kind === "key" ? label("info", "Khóa bảo mật", true) : label("success", "Passkey", true)}</div><div class="lockhead-method__meta">Thêm ${added} · dùng gần nhất ${esc(last)}</div></div>
        <div class="lockhead-method__actions"><button class="pf-v6-c-button pf-m-link" type="button" data-rename="${id}">Đổi tên</button><button class="pf-v6-c-button pf-m-link pf-m-danger" type="button" data-remove="${id}">Gỡ bỏ</button></div>
      </div>`)
          .join("")
      : `<div class="lockhead-strip lockhead-strip--danger"><span>Chưa có Passkey. Thêm ít nhất một Passkey để đăng nhập không cần mã.</span></div>`;
    renderKpis();
  };

  // add passkey (MH-10 flow, simulated)
  $("add-passkey").addEventListener("click", (e) => {
    const b = e.currentTarget;
    b.disabled = true;
    b.textContent = "Đang chờ thiết bị…";
    setTimeout(() => {
      passkeys.push([`pk${Date.now()}`, "passkey", "iPhone của An (Face ID)", "07/12/2026", "Vừa xong"]);
      renderPasskeys();
      b.disabled = false;
      b.textContent = "Thêm Passkey";
      toast("Đã thêm Passkey; email thông báo đã gửi tới an.nguyen@congty.vn");
    }, 1200);
  });

  // remove (blocked for the last qualifying method)
  let removeTarget = null;
  document.addEventListener("click", (e) => {
    const rn = e.target.closest("[data-rename]");
    if (rn) {
      const pk = passkeys.find((p) => p[0] === rn.dataset.rename);
      const v = window.prompt("Tên mới cho thiết bị", pk[2]);
      if (v && v.trim()) { pk[2] = v.trim().slice(0, 60); renderPasskeys(); toast("Đã đổi tên"); }
      return;
    }
    const rm = e.target.closest("[data-remove]");
    if (!rm) return;
    removeTarget = rm.dataset.remove;
    const isTotp = removeTarget === "totp";
    const pk = passkeys.find((p) => p[0] === removeTarget);
    const remaining = passkeys.length + (totp ? 1 : 0) - 1;
    $("rm-text").textContent = isTotp
      ? "Gỡ ứng dụng xác thực trên iPhone của An. Mã từ ứng dụng sẽ không còn dùng được."
      : `Gỡ “${pk[2]}”. Thiết bị này sẽ không dùng để đăng nhập được nữa.`;
    const blocked = remaining < 1;
    $("rm-blocked").hidden = !blocked;
    $("rm-blocked-text").textContent = "Đây là phương thức xác thực hai yếu tố cuối cùng. Hãy thêm phương thức khác trước khi gỡ.";
    $("rm-confirm").disabled = blocked;
    window.LH.openModal("modal-remove", rm);
  });
  $("rm-confirm").addEventListener("click", () => {
    if (removeTarget === "totp") {
      totp = false;
      const row = document.querySelector('[data-remove="totp"]').closest(".lockhead-method");
      row.querySelector(".lockhead-method__title").innerHTML = `Ứng dụng xác thực (TOTP) ${label("neutral", "Chưa bật")}`;
      row.querySelector(".lockhead-method__meta").textContent = "Không có thiết bị";
      row.querySelector(".lockhead-method__actions").innerHTML = '<button class="pf-v6-c-button pf-m-secondary" type="button" id="setup-totp">Thiết lập</button>';
    } else {
      const i = passkeys.findIndex((p) => p[0] === removeTarget);
      passkeys.splice(i, 1);
    }
    renderPasskeys();
    window.LH.closeModal($("modal-remove"), { force: true });
    toast("Đã gỡ phương thức; sự kiện đã ghi nhật ký và email thông báo đã gửi");
  });
  document.addEventListener("click", (e) => {
    if (e.target.closest("#setup-totp")) toast("Mở luồng thiết lập TOTP (quét mã QR, MH-11)", "info");
  });
  $("change-password").addEventListener("click", () => toast("Mở trang đổi mật khẩu: nhập mật khẩu hiện tại và xác thực lại bằng Passkey (MH-15)", "info"));
  $("unlink-idp").addEventListener("click", () => toast("Hủy liên kết cần xác thực lại; bạn vẫn đăng nhập được bằng mật khẩu và MFA", "info"));

  // ---- recovery codes (re-auth, shown once) ----
  const rc = $("modal-recovery");
  const rcSaved = $("rc-saved");
  const rcDone = $("rc-done");
  const newCodes = () =>
    Array.from({ length: 10 }, () => {
      const a = new Uint32Array(2);
      crypto.getRandomValues(a);
      const s = (a[0].toString(36) + a[1].toString(36)).replace(/[^a-z0-9]/g, "").toUpperCase().padEnd(8, "7").slice(0, 8);
      return `${s.slice(0, 4)}-${s.slice(4)}`;
    });
  const rcReset = () => {
    $("rc-step-auth").hidden = false;
    $("rc-step-codes").hidden = true;
    $("rc-reauth").disabled = false;
    $("rc-reauth").textContent = "Xác thực bằng Passkey";
    $("rc-glyph").classList.remove("is-waiting");
    rcSaved.checked = false;
    rcDone.disabled = true;
    $("rc-codes").innerHTML = "";
    $("rc-codes-text").value = "";
    rc.dataset.confirmClose = "false";
  };
  rc.addEventListener("lh:open", rcReset);
  rc.addEventListener("lh:close", rcReset);
  $("rc-reauth").addEventListener("click", (e) => {
    const b = e.currentTarget;
    b.disabled = true;
    b.textContent = "Đang chờ thiết bị…";
    $("rc-glyph").classList.add("is-waiting");
    setTimeout(() => {
      const codes = newCodes();
      $("rc-codes").innerHTML = codes.map((c) => `<li>${c}</li>`).join("");
      $("rc-codes-text").value = codes.join("\n");
      $("rc-step-auth").hidden = true;
      $("rc-step-codes").hidden = false;
      rc.dataset.confirmClose = "true";
      codesLeft = 10;
      $("codes-meta").textContent = "Tạo ngày 07/12/2026 · mỗi mã dùng một lần";
      renderKpis();
      rcSaved.focus();
    }, 1100);
  });
  rcSaved.addEventListener("change", () => {
    rcDone.disabled = !rcSaved.checked;
    rc.dataset.confirmClose = rcSaved.checked ? "false" : "true";
  });
  rcDone.addEventListener("click", () => {
    window.LH.closeModal(rc, { force: true });
    toast("Đã tạo bộ mã khôi phục mới; bộ mã cũ hết hiệu lực");
  });
  $("rc-download").addEventListener("click", () => {
    const a = document.createElement("a");
    a.href = URL.createObjectURL(new Blob([`Lockhead SSO - mã khôi phục của NV-10234\nTạo ngày 07/12/2026. Mỗi mã dùng một lần.\n\n${$("rc-codes-text").value}\n`], { type: "text/plain" }));
    a.download = "lockhead-ma-khoi-phuc.txt";
    document.body.appendChild(a);
    a.click();
    setTimeout(() => { URL.revokeObjectURL(a.href); a.remove(); }, 200);
  });

  // ---- security activity ----
  const activity = [
    ["Hôm nay 08:41", "Đăng nhập từ thiết bị mới", "Windows · Edge · Singapore", ["warning", "Cần xem lại"]],
    ["Hôm nay 08:02", "Đăng nhập bằng Passkey", "MacBook Pro · Chrome · Hà Nội", ["success", "Thành công"]],
    ["02/12 19:20", "Sai mã TOTP", "iPhone · Safari · Hà Nội", ["danger", "Thất bại"]],
    ["18/11 09:05", "Dùng mã khôi phục", "MacBook Pro · Chrome · Hà Nội", ["info", "Còn 3 mã"]],
    ["12/10 10:30", "Đổi mật khẩu", "MacBook Pro · Chrome · Hà Nội", ["success", "Thành công"]],
  ];
  $("activity-body").innerHTML = activity
    .map(([t, ev, dev, [tone, res]]) => `<tr><td data-label="Thời điểm">${t}</td><td data-label="Sự kiện">${esc(ev)}</td><td data-label="Thiết bị">${esc(dev)}</td><td data-label="Kết quả">${label(tone, res)}</td></tr>`)
    .join("");

  // ---- MH-19 sessions ----
  // id, deviceKey, device, browser, location, ip, started, last, apps, flags
  const sessions = [
    ["s1", "mac", "MacBook Pro", "Chrome 131 · macOS", "Hà Nội, Việt Nam", "113.190.xxx.xxx", "Hôm nay 08:02", "Đang hoạt động", ["Cổng nhân sự nội bộ", "Wiki kỹ thuật"], "current"],
    ["s2", "iphone", "iPhone của An", "Ứng dụng chấm công · iOS 19", "Hà Nội, Việt Nam", "27.72.xxx.xxx", "05/12 07:58", "Hôm nay 07:45", ["Ứng dụng chấm công di động"], ""],
    ["s3", "win", "Máy Windows", "Edge 131 · Windows 11", "Singapore", "103.21.xxx.xxx", "Hôm nay 08:41", "Hôm nay 08:52", ["Cổng nhân sự nội bộ"], "suspicious"],
    ["s4", "mac", "MacBook Pro", "Safari 19 · macOS", "Hà Nội, Việt Nam", "113.190.xxx.xxx", "04/12 13:10", "06/12 17:30", ["Hệ thống báo cáo quản trị"], ""],
  ];
  const remembered = [
    ["mac", "MacBook Pro · Chrome", "02/03/2026", "Hôm nay"],
    ["iphone", "iPhone của An", "02/03/2026", "Hôm nay"],
    ["oldwin", "Máy bàn phòng họp tầng 5 · Chrome", "10/06/2026", "21/08/2026"],
  ];
  const renderSessions = () => {
    $("session-count").textContent = sessions.length;
    $("suspicious-strip").hidden = !sessions.some((s) => s[9] === "suspicious");
    $("session-list").innerHTML = sessions
      .map(([id, dk, dev, br, loc, ip, start, last, apps, flag]) => {
        const icon = dk === "iphone" ? DEV.phone : DEV.laptop;
        return `<article class="lockhead-session${flag === "current" ? " is-current" : ""}${flag === "suspicious" ? " is-suspicious" : ""}" aria-label="${esc(dev)}, ${esc(br)}">
        <div class="lockhead-session__head">${icon}<div><div class="lockhead-session__title">${esc(dev)} ${flag === "current" ? label("success", "Phiên hiện tại") : flag === "suspicious" ? label("warning", "Thiết bị mới") : ""}</div><div style="font-size:13px;color:var(--lh-ink-soft)">${esc(br)}</div></div></div>
        <dl><dt>Vị trí</dt><dd>${esc(loc)} · IP ${ip}</dd><dt>Bắt đầu</dt><dd>${start}</dd><dt>Hoạt động</dt><dd>${last}</dd><dt>Ứng dụng</dt><dd>${apps.map(esc).join(", ")}</dd></dl>
        ${flag === "current" ? "" : `<div class="lockhead-session__actions"><button class="pf-v6-c-button pf-m-secondary" type="button" data-revoke="${id}">Đăng xuất</button>${flag === "suspicious" ? `<button class="pf-v6-c-button pf-m-danger" type="button" data-revoke="${id}" data-notme>Không phải tôi</button>` : ""}</div>`}
      </article>`;
      })
      .join("");
    $("remembered-list").innerHTML = remembered
      .map(([id, name, first, last]) => `<li><span><strong>${esc(name)}</strong><br><span style="color:var(--lh-ink-soft);font-size:12.5px">Lần đầu ${first} · gần nhất ${last}</span></span><button class="pf-v6-c-button pf-m-link pf-m-danger" type="button" data-forget="${id}">Quên thiết bị</button></li>`)
      .join("") || '<li>Không có thiết bị nào được ghi nhớ.</li>';
    renderKpis();
  };
  const history = [
    ["Hôm nay 08:52", "Cổng nhân sự nội bộ", "Mật khẩu + TOTP", "Singapore", ["warning", "Thành công · thiết bị mới"]],
    ["Hôm nay 08:02", "Cổng nhân sự nội bộ", "Passkey", "Hà Nội", ["success", "Thành công"]],
    ["06/12 17:30", "Hệ thống báo cáo quản trị", "Phiên SSO", "Hà Nội", ["success", "Thành công"]],
    ["05/12 07:58", "Ứng dụng chấm công di động", "Passkey", "Hà Nội", ["success", "Thành công"]],
    ["02/12 19:20", "Wiki kỹ thuật", "Mật khẩu + TOTP", "Hà Nội", ["danger", "Sai mã TOTP"]],
  ];
  $("history-body").innerHTML = history
    .map(([t, app, m, loc, [tone, res]]) => `<tr><td data-label="Thời điểm">${t}</td><td data-label="Ứng dụng">${esc(app)}</td><td data-label="Phương thức">${esc(m)}</td><td data-label="Vị trí">${esc(loc)}</td><td data-label="Kết quả">${label(tone, res)}</td></tr>`)
    .join("");
  const apps = [
    ["Cổng nhân sự nội bộ", "Họ tên, email, employee_id, đơn vị", "Hôm nay 08:52"],
    ["Wiki kỹ thuật", "Họ tên, email", "Hôm nay 08:10"],
    ["Ứng dụng chấm công di động", "Họ tên, employee_id", "Hôm nay 07:45"],
    ["Hệ thống báo cáo quản trị", "Họ tên, email, nhóm chức năng", "06/12 17:30"],
  ];
  $("apps-body").innerHTML = apps.map(([a, d, t]) => `<tr><td data-label="Ứng dụng"><strong>${esc(a)}</strong></td><td data-label="Thông tin">${esc(d)}</td><td data-label="Gần nhất">${t}</td></tr>`).join("");

  // ---- revoke dialog ----
  const rk = $("modal-revoke");
  let revokeMode = "all";
  function prepareRevoke(mode, notMe) {
    revokeMode = mode;
    const s = sessions.find((x) => x[0] === mode);
    const others = sessions.filter((x) => x[9] !== "current");
    $("rk-notme").hidden = !notMe;
    $("rk-forget-row").hidden = !s;
    if (s) {
      $("rk-title-text").textContent = notMe ? "Không phải tôi: chặn phiên này" : "Đăng xuất thiết bị";
      $("rk-desc").textContent = notMe ? "Phiên bị đăng xuất ngay và bạn nên đổi mật khẩu." : "Chỉ phiên này bị đăng xuất; các thiết bị khác giữ nguyên.";
      $("rk-summary").innerHTML = `<div><dt>Thiết bị</dt><dd>${esc(s[2])} · ${esc(s[3])}</dd></div><div><dt>Vị trí</dt><dd>${esc(s[4])}</dd></div><div><dt>Ứng dụng bị đăng xuất</dt><dd>${s[8].map(esc).join(", ")}</dd></div>`;
      $("rk-confirm").textContent = notMe ? "Đăng xuất và báo cáo" : "Đăng xuất thiết bị";
    } else if (mode === "others") {
      $("rk-title-text").textContent = "Đăng xuất thiết bị khác";
      $("rk-desc").textContent = "Giữ phiên hiện tại trên MacBook Pro · Chrome.";
      $("rk-summary").innerHTML = `<div><dt>Số phiên bị đăng xuất</dt><dd>${others.length}</dd></div><div><dt>Ứng dụng bị ảnh hưởng</dt><dd>${[...new Set(others.flatMap((x) => x[8]))].map(esc).join(", ") || "Không có"}</dd></div>`;
      $("rk-confirm").textContent = `Đăng xuất ${others.length} phiên`;
    } else {
      $("rk-title-text").textContent = "Đăng xuất khỏi mọi thiết bị";
      $("rk-desc").textContent = "Bao gồm cả phiên hiện tại; bạn sẽ quay về trang đăng nhập.";
      $("rk-summary").innerHTML = `<div><dt>Số phiên bị đăng xuất</dt><dd>${sessions.length}</dd></div><div><dt>Ứng dụng bị ảnh hưởng</dt><dd>${[...new Set(sessions.flatMap((x) => x[8]))].map(esc).join(", ")}</dd></div>`;
      $("rk-confirm").textContent = "Đăng xuất tất cả";
    }
    $("rk-confirm").disabled = mode === "others" && !others.length;
  }
  document.addEventListener("click", (e) => {
    const b = e.target.closest("[data-revoke]");
    if (b) {
      prepareRevoke(b.dataset.revoke, b.hasAttribute("data-notme"));
      window.LH.openModal("modal-revoke", b);
      return;
    }
    const f = e.target.closest("[data-forget]");
    if (f) {
      const i = remembered.findIndex((r) => r[0] === f.dataset.forget);
      const [, name] = remembered.splice(i, 1)[0];
      renderSessions();
      toast(`Đã quên thiết bị: ${name}`);
    }
  });
  rk.addEventListener("lh:open", (e) => { if (!e.detail.opener) prepareRevoke("all", false); });
  $("rk-confirm").addEventListener("click", () => {
    const notMe = !$("rk-notme").hidden;
    window.LH.closeModal(rk, { force: true });
    if (revokeMode === "all") {
      toast("Đã đăng xuất khỏi mọi thiết bị; đang chuyển về trang đăng nhập…");
      setTimeout(() => (window.location.href = "01-login.html"), 1500);
      return;
    }
    if (revokeMode === "others") {
      for (let i = sessions.length - 1; i >= 0; i--) if (sessions[i][9] !== "current") sessions.splice(i, 1);
      renderSessions();
      toast("Đã đăng xuất các thiết bị khác");
      return;
    }
    const i = sessions.findIndex((x) => x[0] === revokeMode);
    const s = sessions.splice(i, 1)[0];
    if (!$("rk-forget-row").hidden && $("rk-forget").checked) {
      const r = remembered.findIndex((x) => x[1].startsWith(s[2]));
      if (r >= 0 && s[9] !== "current") remembered.splice(r, 1);
    }
    renderSessions();
    toast(notMe
      ? `Đã đăng xuất phiên tại ${s[4]}${$("rk-report").checked ? " và báo cho CNTT" : ""}${$("rk-password").checked ? "; mời bạn đổi mật khẩu" : ""}`
      : `Đã đăng xuất ${s[2]} · ${s[3]}`);
    if (notMe && $("rk-password").checked) setTimeout(() => (location.hash = "signin"), 400);
  });

  // ---- navigation (sections by hash, like the account-ui router) ----
  const sidebar = $("account-sidebar");
  const burger = $("nav-toggle");
  document.addEventListener("lh:state", (e) => {
    document.querySelectorAll("[data-nav]").forEach((a) => {
      const on = a.dataset.nav === e.detail.state;
      a.classList.toggle("pf-m-current", on);
      if (on) a.setAttribute("aria-current", "page"); else a.removeAttribute("aria-current");
    });
    const titles = { personal: "Thông tin cá nhân", signin: "Phương thức đăng nhập", devices: "Thiết bị và phiên", apps: "Ứng dụng đã dùng" };
    document.title = `${titles[e.detail.state] || "Tài khoản"} · Lockhead SSO`;
    sidebar.classList.remove("pf-m-expanded");
    burger.setAttribute("aria-expanded", "false");
    if (e.detail.state !== "personal" || location.hash) {
      const h = document.querySelector(`[data-state="${e.detail.state}"] h1`);
      if (h && location.hash) setTimeout(() => h.focus({ preventScroll: true }), 30);
    }
  });
  burger.addEventListener("click", () => {
    const open = !sidebar.classList.contains("pf-m-expanded");
    sidebar.classList.toggle("pf-m-expanded", open);
    burger.setAttribute("aria-expanded", String(open));
  });
  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape" && sidebar.classList.contains("pf-m-expanded")) {
      sidebar.classList.remove("pf-m-expanded");
      burger.setAttribute("aria-expanded", "false");
      burger.focus();
    }
  });

  renderPasskeys();
  renderSessions();
})();
