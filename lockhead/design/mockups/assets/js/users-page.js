/* 03-users.html: MH-20 list, MH-21 create form, MH-23 lock dialog (sample data only). */
(() => {
  "use strict";
  const { status, tag, icons, esc, fmt, setError, downloadCsv } = window.LHKit;
  const $ = (id) => document.getElementById(id);
  document.querySelectorAll("[data-icon]").forEach((el) => (el.innerHTML = icons[el.dataset.icon] || ""));

  // StatCardRow (MH-20: 6 cards; clicking one filters the table)
  const stats = [
    ["total", "Tổng tài khoản", fmt(1842), "default", "Không gồm tài khoản dịch vụ", ""],
    ["active", "Đang hoạt động", fmt(1768), "success", "100% đã có MFA", "state=active"],
    ["pending", "Chờ kích hoạt", fmt(23), "warning", "Liên kết kích hoạt 72 giờ", "state=pending"],
    ["locked", "Bị khóa", fmt(9), "danger", "3 tạm thời, 6 do quản trị", "state=locked"],
    ["offboard", "Chờ ngừng kích hoạt", fmt(14), "warning", "Chạy 18:00 ngày làm việc cuối", "state=offboard"],
    ["disabled", "Đã vô hiệu hóa", fmt(28), "default", "Lưu trữ, không xóa", "state=disabled"],
  ];
  $("user-stats").innerHTML = stats
    .map(
      ([id, label, value, tone, cap, f]) =>
        `<div class="pf-v5-c-card pf-m-compact lh-stat-card lh-stat-card--${tone}" data-testid="lockhead-stat-${id}" ${f ? `data-filter-set="${f}" data-filter-set-table="users-table" role="button" tabindex="0" aria-label="Lọc: ${label}"` : ""}>
      <div class="pf-v5-c-card__title"><h2 class="pf-v5-c-card__title-text">${label}</h2></div>
      <div class="pf-v5-c-card__body"><span class="lh-stat-card__value lh-stat-card__value--${tone}">${value}</span><div class="lh-stat-card__caption">${cap}</div></div>
    </div>`,
    )
    .join("");

  const ST = {
    active: ["success", "Hoạt động"],
    pending: ["warning", "Chờ kích hoạt"],
    templock: ["danger", "Khóa đến 14:35"],
    locked: ["danger", "Đã khóa (quản trị)"],
    offboard: ["warning", "Chờ ngừng kích hoạt"],
    disabled: ["neutral", "Vô hiệu hóa"],
    expiring: ["warning", "Hết hạn 18/12/2026"],
  };
  const TYPE = { employee: "Nhân viên", contractor: "Cộng tác viên", consultant: "Tư vấn / kiểm toán", privileged: "Đặc quyền", partner: "Đối tác" };
  // name, email, employee_id, unitKey, unit, title, type, source, mfaKey, mfa, acr, state, last login, flag
  const users = [
    ["Nguyễn Văn An", "an.nguyen@congty.vn", "NV-10234", "tech", "Phòng Hạ tầng và Vận hành CNTT", "Trưởng phòng", "employee", "manual", "passkey", "Passkey", "lockhead-phr", "active", "08:12, 07/12/2026"],
    ["Trần Thị Bình", "binh.tran@congty.vn", "NV-10411", "fin", "Phòng Kế toán tổng hợp", "Kế toán viên", "employee", "manual", "passkey", "Passkey", "lockhead-phr", "active", "07:55, 07/12/2026"],
    ["Lê Minh Châu", "chau.le@doitac.vn", "CTV-0087", "ops", "Trung tâm Chăm sóc khách hàng", "Cộng tác viên", "contractor", "manual", "totp", "TOTP", "lockhead-mfa", "expiring", "16:40, 06/12/2026"],
    ["Phạm Quốc Dũng", "dung.pham@congty.vn", "NV-10502", "tech", "Phòng Phát triển phần mềm", "Kỹ sư phần mềm", "employee", "scim", "totp", "TOTP", "lockhead-mfa", "templock", "13:58, 07/12/2026"],
    ["Hoàng Thu Hà", "ha.hoang@congty.vn", "NV-10377", "hr", "Khối Nhân sự", "Chuyên viên", "employee", "manual", "none", "Chưa có", "—", "pending", "—"],
    ["Vũ Đức Huy", "huy.vu@kiemtoan.vn", "TV-0012", "fin", "Phòng Kế toán tổng hợp", "Kiểm toán viên", "consultant", "manual", "passkey", "Passkey", "lockhead-phr", "active", "09:30, 05/12/2026"],
    ["Đặng Ngọc Lan", "lan.dang@congty.vn", "NV-09981", "ops", "Chi nhánh miền Nam", "Giao dịch viên", "employee", "manual", "totp", "TOTP", "lockhead-mfa", "locked", "22:14, 06/12/2026"],
    ["adm-an.nguyen", "an.nguyen@congty.vn", "NV-10234", "tech", "Phòng An ninh thông tin", "Tài khoản đặc quyền", "privileged", "manual", "passkey", "Passkey", "lockhead-phr", "active", "11:02, 07/12/2026"],
    ["Bùi Thanh Long", "long.bui@congty.vn", "NV-08840", "ops", "Chi nhánh miền Bắc", "Trưởng nhóm", "employee", "scim", "passkey", "Passkey", "lockhead-mfa", "offboard", "17:20, 04/12/2026"],
    ["Ngô Thị Mai", "mai.ngo@congty.vn", "NV-07712", "fin", "Phòng Kho quỹ", "Thủ quỹ", "employee", "manual", "passkey", "Passkey", "lockhead-phr", "disabled", "10:05, 12/11/2026"],
    ["Quản trị viên (bạn)", "quantri@congty.vn", "NV-00001", "tech", "Phòng An ninh thông tin", "Quản trị định danh", "privileged", "manual", "passkey", "Passkey", "lockhead-phr", "active", "Phiên hiện tại", "self"],
  ];
  const body = $("users-body");
  const menuItem = (act, i, text, extra = "") =>
    `<li class="pf-v5-c-menu__list-item" role="none"><button class="pf-v5-c-menu__item${act === "lock" ? " pf-m-danger" : ""}" role="menuitem" type="button" data-act="${act}" data-i="${i}" ${extra}><span class="pf-v5-c-menu__item-main"><span class="pf-v5-c-menu__item-text">${text}</span></span></button></li>`;
  const rowHtml = (u, i) => {
    const [name, email, emp, unitKey, unit, title, type, source, mfaKey, mfa, acr, state, last, flag] = u;
    const st = ST[state];
    const initials = name.replace(/^adm-/, "").replace(/\(.*\)/, "").split(/[ .]/).filter(Boolean).slice(-2).map((w) => w[0].toUpperCase()).join("");
    const stateKeys = state === "expiring" ? "expiring active" : state === "templock" ? "templock locked" : state;
    const self = flag === "self";
    return `<tr class="pf-v5-c-table__tr" data-unit="${unitKey}" data-state="${stateKeys}" data-mfa="${mfaKey}" data-source="${source}" data-index="${i}">
      <td class="pf-v5-c-table__td pf-v5-c-table__check"><input type="checkbox" data-row-select aria-label="Chọn ${esc(name)}"></td>
      <th class="pf-v5-c-table__th" data-label="Người dùng" scope="row"><div class="lh-user-cell"><span class="lh-avatar" aria-hidden="true">${initials}</span><span><a href="#" data-open-user="${i}"><strong>${esc(name)}</strong></a><span class="lh-sub">${esc(email)}</span></span></div></th>
      <td class="pf-v5-c-table__td" data-label="employee_id"><code>${esc(emp)}</code></td>
      <td class="pf-v5-c-table__td" data-label="Đơn vị">${esc(unit)}<span class="lh-sub">${esc(title)}</span></td>
      <td class="pf-v5-c-table__td" data-label="Loại · nguồn">${esc(TYPE[type])}<span class="lh-sub">${source === "scim" ? "SCIM" : "Thủ công"}</span></td>
      <td class="pf-v5-c-table__td" data-label="MFA">${mfaKey === "none" ? status("neutral", "Chưa có") : esc(mfa)}${acr !== "—" ? `<span class="lh-sub">${tag(acr)}</span>` : ""}</td>
      <td class="pf-v5-c-table__td" data-label="Trạng thái">${status(st[0], st[1])}</td>
      <td class="pf-v5-c-table__td lh-nowrap lh-col-xl" data-label="Đăng nhập gần nhất">${esc(last)}</td>
      <td class="pf-v5-c-table__td pf-v5-c-table__action" data-label="Thao tác">
        <div class="pf-v5-c-dropdown" data-menu>
          <button class="pf-v5-c-menu-toggle pf-m-plain" type="button" aria-label="Thao tác cho ${esc(name)}" aria-expanded="false" aria-controls="menu-u${i}" data-menu-toggle>${icons.kebab}</button>
          <div class="pf-v5-c-menu lh-menu lh-menu--right" id="menu-u${i}" hidden><div class="pf-v5-c-menu__content"><ul class="pf-v5-c-menu__list" role="menu">
            ${menuItem("profile", i, "Xem hồ sơ")}
            ${menuItem("reset", i, "Gửi liên kết đặt lại mật khẩu")}
            ${state === "templock" ? menuItem("unlock", i, "Mở khóa tạm thời") : ""}
            ${menuItem("lock", i, self ? "Khóa và đăng xuất (không áp dụng cho chính bạn)" : "Khóa và buộc đăng xuất", self ? 'disabled aria-disabled="true"' : "")}
          </ul></div></div>
        </div>
      </td>
    </tr>`;
  };
  const render = () => {
    body.innerHTML = users.map(rowHtml).join("");
    const q = document.querySelector('[data-filter="q"]');
    if (q) q.dispatchEvent(new Event("input"));
  };
  render();

  // ---- row actions ----
  let lockTarget = 6;
  const lockSummary = (u) => {
    $("lock-summary").innerHTML = `<div><dt>Người dùng</dt><dd>${esc(u[0])}</dd></div><div><dt>employee_id</dt><dd>${esc(u[2])}</dd></div><div><dt>Phiên đang mở</dt><dd>3 phiên · 4 ứng dụng</dd></div><div><dt>Đơn vị</dt><dd>${esc(u[4])}</dd></div>`;
  };
  document.addEventListener("click", (e) => {
    const open = e.target.closest("[data-open-user]");
    if (open) {
      e.preventDefault();
      window.LH.toast(`Mở chi tiết người dùng (MH-22): ${users[open.dataset.openUser][0]}`, "info");
      return;
    }
    const a = e.target.closest("[data-act]");
    if (!a || a.disabled) return;
    const u = users[Number(a.dataset.i)];
    if (a.dataset.act === "lock") {
      lockTarget = Number(a.dataset.i);
      lockSummary(u);
      $("modal-lock-user").dispatchEvent(new CustomEvent("lh:reset-reason"));
      window.LH.openModal("modal-lock-user", a.closest("tr").querySelector("[data-menu-toggle]"));
    } else if (a.dataset.act === "reset") window.LH.toast(`Đã gửi liên kết đặt lại tới ${u[1]}; quản trị viên không xem hay đặt mật khẩu`);
    else if (a.dataset.act === "unlock") {
      u[11] = "active";
      render();
      window.LH.toast(`Đã mở khóa tạm thời cho ${u[0]}`);
    } else window.LH.toast(`Mở hồ sơ (MH-22): ${u[0]}`, "info");
  });
  $("modal-lock-user").addEventListener("lh:open", (e) => {
    if (!e.detail.opener) {
      lockTarget = 6;
      lockSummary(users[6]);
    }
  });
  const actLock = $("act-lock");
  const actReset = $("act-reset");
  const syncReset = () => {
    actReset.disabled = !actLock.checked;
    if (!actLock.checked) actReset.checked = false;
  };
  actLock.addEventListener("change", syncReset);
  syncReset();
  $("modal-confirm").addEventListener("click", () => {
    const u = users[lockTarget];
    if (actLock.checked) u[11] = "locked";
    render();
    window.LH.closeModal($("modal-lock-user"), { force: true });
    window.LH.toast(`${actLock.checked ? "Đã khóa" : "Đã đăng xuất"} ${u[0]}; sự kiện user.locked và lý do đã được ghi nhật ký`);
  });

  $("filter-expiring").addEventListener("click", (e) => {
    e.preventDefault();
    const sel = document.querySelector('[data-filter="state"]');
    sel.value = "expiring";
    sel.dispatchEvent(new Event("change"));
    $("users-table").scrollIntoView({ behavior: "smooth" });
  });
  $("next-page").addEventListener("click", () => window.LH.toast("Dữ liệu mẫu chỉ có một trang", "info"));
  $("export-users").addEventListener("click", () => {
    const out = [["Họ tên", "Email", "employee_id", "Đơn vị", "Chức danh", "Loại", "Nguồn", "MFA", "Trạng thái"]];
    body.querySelectorAll("tr:not([hidden])").forEach((tr) => {
      const u = users[tr.dataset.index];
      out.push([u[0], u[1], u[2], u[4], u[5], TYPE[u[6]], u[7], u[9], ST[u[11]][1]]);
    });
    downloadCsv("lockhead-nguoi-dung.csv", out);
    window.LH.toast(`Đã xuất ${out.length - 1} dòng, không kèm thông tin xác thực; sự kiện xuất được ghi nhật ký`);
  });
  document.querySelectorAll(".lh-stat-card[role=button]").forEach((c) =>
    c.addEventListener("keydown", (e) => {
      if (e.key === "Enter" || e.key === " ") {
        e.preventDefault();
        c.click();
      }
    }),
  );
  // ---- MH-21 create form ----
  const f = $("mcu-form");
  const bd = $("modal-create-user");
  const nameI = $("mcu-name"), userI = $("mcu-username"), mailI = $("mcu-email"), empI = $("mcu-employee");
  const unitI = $("mcu-unit"), sponsorI = $("mcu-sponsor"), startI = $("mcu-start"), endI = $("mcu-end"), whyI = $("mcu-why");
  let userTouched = false;
  const isEmp = () => f.type.value === "employee";
  const maxDays = () => (f.type.value === "consultant" ? 90 : 180);
  const words = (s) => s.normalize("NFD").replace(/[̀-ͯ]/g, "").replace(/đ/gi, "d").toLowerCase().trim().split(/\s+/).filter(Boolean);
  nameI.addEventListener("input", () => {
    if (userTouched) return;
    const p = words(nameI.value);
    userI.value = p.length >= 2 ? (f.type.value === "privileged" ? "adm-" : "") + p[p.length - 1] + "." + p[0] : "";
  });
  userI.addEventListener("input", () => (userTouched = true));
  const TAKEN = ["an.nguyen", "binh.tran", "chau.le", "adm-an.nguyen"];
  const vUser = () => {
    const v = userI.value.trim();
    if (!v) return setError(userI, "Bắt buộc nhập tên đăng nhập.");
    if (!/^(adm-)?[a-z0-9.]{3,40}$/.test(v)) return setError(userI, "Chỉ dùng chữ thường không dấu, số và dấu chấm (3–40 ký tự).");
    if (f.type.value === "privileged" && !v.startsWith("adm-")) return setError(userI, "Tài khoản đặc quyền phải bắt đầu bằng adm-.");
    if (TAKEN.includes(v)) return setError(userI, "Tên đăng nhập đã tồn tại.");
    return setError(userI, "");
  };
  const vMail = () => {
    const v = mailI.value.trim().toLowerCase();
    if (!/^[^@\s]+@[^@\s]+\.[a-z]{2,}$/.test(v)) return setError(mailI, "Email không hợp lệ.");
    if (["an.nguyen@congty.vn", "binh.tran@congty.vn"].includes(v)) return setError(mailI, "Email đã được dùng cho tài khoản khác.");
    return setError(mailI, "");
  };
  const vEnd = () => {
    if (isEmp()) return setError(endI, endI.value && endI.value <= startI.value ? "Ngày hết hạn phải sau ngày bắt đầu." : "");
    if (!endI.value) return setError(endI, "Bắt buộc với tài khoản không phải nhân viên.");
    const days = (new Date(endI.value) - new Date(startI.value)) / 864e5;
    if (days <= 0) return setError(endI, "Ngày hết hạn phải sau ngày bắt đầu.");
    if (days > maxDays()) return setError(endI, `Tối đa ${maxDays()} ngày kể từ ngày bắt đầu.`);
    return setError(endI, "");
  };
  const vEmp = () =>
    setError(empI, (isEmp() || f.type.value === "privileged") && !/^NV-\d{4,6}$/.test(empI.value.trim()) ? "Nhập employee_id dạng NV-12345." : "");
  const vWhy = (mark) => {
    const n = whyI.value.trim().length;
    $("mcu-why-count").textContent = `${n}/500 ký tự, tối thiểu 20.`;
    const bad = n < 20;
    if (mark || !bad) {
      whyI.closest(".pf-v5-c-form-control").classList.toggle("pf-m-error", bad);
      $("mcu-why-item").classList.toggle("pf-m-error", bad);
      whyI.setAttribute("aria-invalid", String(bad));
    }
    return !bad;
  };
  whyI.addEventListener("input", () => vWhy(false));
  userI.addEventListener("blur", () => userI.value && vUser());
  mailI.addEventListener("blur", () => mailI.value && vMail());
  empI.addEventListener("blur", () => empI.value && vEmp());
  endI.addEventListener("change", vEnd);
  f.addEventListener("input", () => (bd.dataset.confirmClose = "true"));
  const syncType = () => {
    const t = f.type.value;
    $("mcu-end-hint").textContent = isEmp() ? "Không bắt buộc với nhân viên." : `Bắt buộc, tối đa ${maxDays()} ngày.`;
    document.querySelectorAll(".lh-nonemp-req").forEach((s) => (s.hidden = isEmp()));
    $("mcu-mfa").value = t === "privileged" ? "lockhead-phr · Bắt buộc passkey" : t === "employee" ? "lockhead-mfa · Passkey hoặc TOTP" : "lockhead-mfa · Tối thiểu TOTP";
    if (!userTouched) nameI.dispatchEvent(new Event("input"));
  };
  f.addEventListener("change", (e) => e.target.name === "type" && syncType());
  syncType();
  const resetForm = () => {
    f.reset();
    userTouched = false;
    [nameI, userI, mailI, empI, unitI, sponsorI, endI].forEach((i) => setError(i, null));
    vWhy(false);
    syncType();
    delete bd.dataset.confirmClose;
  };
  bd.addEventListener("lh:close", () => setTimeout(resetForm, 0));
  f.addEventListener("submit", (e) => {
    e.preventDefault();
    const ok = [
      setError(nameI, nameI.value.trim().length >= 2 ? "" : "Bắt buộc nhập họ tên (2–80 ký tự)."),
      vUser(),
      vMail(),
      vEmp(),
      setError(unitI, unitI.value ? "" : "Chọn đơn vị bảo lãnh."),
      setError(sponsorI, isEmp() || sponsorI.value ? "" : "Tài khoản không phải nhân viên cần người bảo lãnh."),
      vEnd(),
      vWhy(true),
    ].every(Boolean);
    if (!ok) {
      const first = f.querySelector('[aria-invalid="true"]');
      if (first) first.focus();
      window.LH.toast("Biểu mẫu còn lỗi, hãy sửa các trường được đánh dấu đỏ", "danger");
      return;
    }
    const created = userI.value.trim();
    const mail = mailI.value.trim();
    users.unshift([nameI.value.trim(), mail, empI.value.trim() || "—", "tech", unitI.value.split("/").pop(), "Mới tạo", f.type.value, "manual", "none", "Chưa có", "—", "pending", "—"]);
    render();
    window.LH.closeModal(bd, { force: true });
    window.LH.toast(`Đã tạo ${created} ở trạng thái Chờ kích hoạt và gửi liên kết 72 giờ tới ${mail}`);
  });
})();
