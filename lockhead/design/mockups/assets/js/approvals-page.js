/* 05-approvals.html: approval inbox with JSON diff review, login alerts, history (sample data only). */
(() => {
  "use strict";
  const { status, tag, esc, fmt, downloadCsv } = window.LHKit;
  const $ = (id) => document.getElementById(id);
  const MIN_REASON = 15;

  const TYPE = {
    client_create: "Đăng ký ứng dụng",
    policy_change: "Thay đổi chính sách",
    mfa_reset_privileged: "Đặt lại MFA tài khoản đặc quyền",
  };
  const RISK = { high: ["danger", "Cao"], medium: ["warning", "Trung bình"], low: ["info", "Thấp"] };

  // id, type, target, requester, self?, created, due text, overdue?, risk, reason, before, after
  const requests = [
    ["APR-2026-0412", "mfa_reset_privileged", "adm-tran.thi.lan", "Đỗ Thanh Hải", false, "05/12 09:14", "Quá hạn 2 ngày", true, "high",
      "Chủ tài khoản mất cả hai khóa bảo mật khi đi công tác; đã xác minh danh tính trực tiếp tại phòng CNTT, biên bản XM-1187.",
      { username: "adm-tran.thi.lan", credentials: ["webauthn: YubiKey 5C NFC", "webauthn: MacBook Touch ID"], requiredActions: [], loginAllowed: true },
      { username: "adm-tran.thi.lan", credentials: [], requiredActions: ["webauthn-register-passwordless"], loginAllowed: false, unlockAfterEnrolment: true }],
    ["APR-2026-0415", "policy_change", "Chính sách mật khẩu và khóa tạm", "Lê Minh Quân", false, "06/12 08:40", "Quá hạn 4 giờ", true, "high",
      "Bộ phận CSKH báo nhiều nhân viên bị khóa do gõ nhầm; đề xuất nới ngưỡng khóa tạm và tăng độ dài mật khẩu tối thiểu.",
      { passwordPolicy: { minLength: 12, notRecentlyUsed: 5, maxAgeDays: 90 }, bruteForce: { maxFailures: 5, waitMinutes: 15, permanentLockout: false } },
      { passwordPolicy: { minLength: 14, notRecentlyUsed: 5, maxAgeDays: 90 }, bruteForce: { maxFailures: 10, waitMinutes: 15, permanentLockout: false } }],
    ["APR-2026-0418", "client_create", "cham-cong-prod", "Lê Minh Quân", false, "07/12 10:02", "Còn 20 giờ", false, "medium",
      "Ứng dụng chấm công mới thay cho máy chấm công vân tay; phiếu thay đổi CR-2291 đã được giám đốc khối duyệt.",
      {},
      { clientId: "cham-cong-prod", protocol: "openid-connect", publicClient: false, redirectUris: ["https://cham-cong.congty.vn/auth/callback"], backchannelLogoutUrl: "https://cham-cong.congty.vn/auth/backchannel-logout", acrMin: "lockhead-mfa", scopes: ["openid", "profile", "email"], owner: "Khối Nhân sự" }],
    ["APR-2026-0420", "policy_change", "Luồng xác thực nhóm ke-toan-truong", "Bạn (Quản trị viên)", true, "07/12 11:30", "Còn 23 giờ", false, "low",
      "Kế toán trưởng duyệt chi qua ngân hàng điện tử; bắt buộc Passkey chống giả mạo theo khuyến nghị kiểm toán nội bộ.",
      { group: "ke-toan-truong", acrMin: "lockhead-mfa", allowedFactors: ["webauthn", "totp"] },
      { group: "ke-toan-truong", acrMin: "lockhead-phr", allowedFactors: ["webauthn"] }],
    ["APR-2026-0421", "client_create", "itam-prod", "Phạm Thu Hà", false, "07/12 13:15", "Còn 26 giờ", false, "medium",
      "Hệ thống quản lý tài sản CNTT chuyển sang đăng nhập SSO, bỏ tài khoản cục bộ.",
      {},
      { clientId: "itam-prod", protocol: "openid-connect", publicClient: false, redirectUris: ["https://itam.congty.vn/oidc/callback", "https://itam.congty.vn/admin/oidc/callback"], backchannelLogoutUrl: "https://itam.congty.vn/oidc/logout", acrMin: "lockhead-mfa", scopes: ["openid", "profile", "email", "lockhead-org"], owner: "Khối Công nghệ" }],
    ["APR-2026-0422", "policy_change", "Thời gian phiên SSO", "Phạm Thu Hà", false, "07/12 14:05", "Còn 47 giờ", false, "medium",
      "Người dùng nhà máy phàn nàn phải đăng nhập lại giữa ca; đề xuất tăng thời gian chờ phiên từ 30 lên 60 phút.",
      { ssoSessionIdleMinutes: 30, ssoSessionMaxHours: 10, rememberMe: false },
      { ssoSessionIdleMinutes: 60, ssoSessionMaxHours: 10, rememberMe: false }],
    ["APR-2026-0423", "mfa_reset_privileged", "adm-pham.quoc.bao", "Nguyễn Văn An", false, "07/12 15:20", "Còn 66 giờ", false, "high",
      "Điện thoại có ứng dụng xác thực bị hỏng; chủ tài khoản đã xác minh qua cuộc gọi video với trưởng nhóm hạ tầng.",
      { username: "adm-pham.quoc.bao", credentials: ["totp: iPhone 12"], requiredActions: [], loginAllowed: true },
      { username: "adm-pham.quoc.bao", credentials: [], requiredActions: ["CONFIGURE_TOTP"], loginAllowed: false, unlockAfterEnrolment: true }],
  ];
  const history = [
    ["APR-2026-0409", "client_create", "bi-report-prod", "approved", "Trần Quốc Việt", "Đã kiểm tra metadata SAML và chứng chỉ ký", "04/12 16:20"],
    ["APR-2026-0407", "policy_change", "Tắt OTP qua SMS", "approved", "Đỗ Thanh Hải", "Theo chỉ đạo an toàn thông tin, SMS dễ bị chiếm SIM", "03/12 10:05"],
    ["APR-2026-0405", "client_create", "demo-test-app", "rejected", "Trần Quốc Việt", "Redirect URI trỏ về tên miền cá nhân, không thuộc công ty", "02/12 09:12"],
    ["APR-2026-0401", "mfa_reset_privileged", "adm-le.van.son", "approved", "Đỗ Thanh Hải", "Đã xác minh trực tiếp, biên bản XM-1179", "30/11 14:48"],
    ["APR-2026-0398", "policy_change", "Bỏ yêu cầu MFA cho mạng nội bộ", "rejected", "Trần Quốc Việt", "Trái chính sách: MFA bắt buộc mọi lần đăng nhập", "28/11 11:30"],
  ];
  // id, user, kind, detail, sev, state, time
  const alerts = [
    ["AL-20261207-0042", "Nguyễn Hoàng Long", "Di chuyển bất khả thi", "Hà Nội 08:02 → Singapore 08:41 · IP 103.21.x.x", "high", "open", "07/12 08:41"],
    ["AL-20261207-0039", "adm-pham.quoc.bao", "6 lần sai MFA liên tiếp", "Tài khoản đặc quyền · đã khóa tạm 15 phút", "high", "open", "07/12 07:55"],
    ["AL-20261206-0031", "Vũ Thị Mai", "Thiết bị mới", "Windows 11 · Chrome 131 · TP. Hồ Chí Minh", "medium", "open", "06/12 21:14"],
    ["AL-20261206-0027", "Đặng Văn Tùng", "Đăng nhập ngoài giờ", "02:13 · ứng dụng Hệ thống kế toán tổng hợp", "medium", "open", "06/12 02:13"],
    ["AL-20261205-0019", "Lý Thanh Tâm", "Thiết bị mới", "macOS · Safari · Đà Nẵng · người dùng xác nhận là mình", "medium", "done", "05/12 10:40"],
    ["AL-20261204-0011", "Hoàng Gia Bảo", "Rò rỉ mật khẩu", "Mật khẩu có trong danh sách lộ lọt · đã buộc đổi", "high", "done", "04/12 15:02"],
  ];

  // ---- stats ----
  function renderStats() {
    const pending = requests.length;
    const mine = requests.filter((r) => !r[4]).length;
    const overdue = requests.filter((r) => r[7]).length;
    const open = alerts.filter((a) => a[5] === "open").length;
    const approved = 46 + history.filter((h) => h[3] === "approved").length - 3;
    const rejected = 5 + history.filter((h) => h[3] === "rejected").length - 2;
    const stats = [
      ["mine", "Chờ tôi duyệt", fmt(mine), "warning", `${pending} yêu cầu đang mở`, "flag=mine", "req-table"],
      ["overdue", "Quá hạn 24 giờ", fmt(overdue), "danger", "Tự hết hạn sau 72 giờ", "flag=overdue", "req-table"],
      ["approved", "Đã duyệt (30 ngày)", fmt(approved), "success", "Trung vị xử lý 3,2 giờ", "", ""],
      ["rejected", "Đã từ chối (30 ngày)", fmt(rejected), "default", "Kèm lý do gửi người yêu cầu", "", ""],
      ["alerts", "Cảnh báo đang mở", fmt(open), "danger", "2 mức cao", "state=open", "alert-table"],
    ];
    $("apr-stats").innerHTML = stats
      .map(
        ([id, label, value, tone, cap, f, t]) =>
          `<div class="pf-v5-c-card pf-m-compact lh-stat-card lh-stat-card--${tone}" data-testid="lockhead-stat-${id}" ${f ? `data-filter-set="${f}" data-filter-set-table="${t}" data-stat-tab="${t === "alert-table" ? "tab-alerts" : "tab-requests"}" role="button" tabindex="0" aria-label="Lọc: ${label}"` : ""}>
        <div class="pf-v5-c-card__title"><h2 class="pf-v5-c-card__title-text">${label}</h2></div>
        <div class="pf-v5-c-card__body"><span class="lh-stat-card__value lh-stat-card__value--${tone}">${value}</span><div class="lh-stat-card__caption">${cap}</div></div>
      </div>`,
      )
      .join("");
    $("count-requests").textContent = pending;
    $("count-alerts").textContent = open;
  }

  // ---- tables ----
  const reqRow = (r, i) => {
    const [id, type, target, requester, self, created, due, overdue, risk] = r;
    const flags = [self ? "self" : "mine", overdue ? "overdue" : "", risk === "high" ? "high" : ""].filter(Boolean).join(" ");
    return `<tr class="pf-v5-c-table__tr" data-type="${type}" data-flag="${flags}" data-index="${i}">
      <th class="pf-v5-c-table__th" data-label="Yêu cầu" scope="row"><a href="#" data-review="${i}"><strong>${esc(TYPE[type])}</strong></a><span class="lh-sub"><code>${id}</code> · ${tag(type)}</span></th>
      <td class="pf-v5-c-table__td" data-label="Đối tượng">${esc(target)}</td>
      <td class="pf-v5-c-table__td" data-label="Người yêu cầu">${esc(requester)}${self ? `<span class="lh-sub">${status("info", "Bạn yêu cầu")}</span>` : `<span class="lh-sub">${created}</span>`}</td>
      <td class="pf-v5-c-table__td lh-nowrap" data-label="Thời hạn">${overdue ? status("danger", due) : esc(due)}</td>
      <td class="pf-v5-c-table__td" data-label="Rủi ro">${status(...RISK[risk])}</td>
      <td class="pf-v5-c-table__td pf-v5-c-table__action" data-label="Thao tác"><button class="pf-v5-c-button pf-m-secondary pf-m-small" type="button" data-review="${i}">${self ? "Xem" : "Xem xét"}</button></td>
    </tr>`;
  };
  const alertRow = (a, i) => {
    const [id, user, kind, detail, sev, state, time] = a;
    return `<tr class="pf-v5-c-table__tr" data-sev="${sev}" data-state="${state}" data-index="${i}">
      <th class="pf-v5-c-table__th" data-label="Cảnh báo" scope="row"><strong>${esc(kind)}</strong><span class="lh-sub"><code>${id}</code> · ${time}</span></th>
      <td class="pf-v5-c-table__td" data-label="Người dùng">${esc(user)}</td>
      <td class="pf-v5-c-table__td" data-label="Chi tiết">${esc(detail)}</td>
      <td class="pf-v5-c-table__td" data-label="Mức độ">${sev === "high" ? status("danger", "Cao") : status("warning", "Trung bình")}</td>
      <td class="pf-v5-c-table__td" data-label="Trạng thái">${state === "open" ? status("warning", "Đang mở") : status("success", "Đã xử lý")}</td>
      <td class="pf-v5-c-table__td pf-v5-c-table__action" data-label="Thao tác">${state === "open"
        ? `<div class="lh-row-actions"><a class="pf-v5-c-button pf-m-link pf-m-danger pf-m-small" href="03-users.html#modal-modal-lock-user">Khóa tài khoản</a><button class="pf-v5-c-button pf-m-link pf-m-small" type="button" data-alert-done="${i}">Đánh dấu đã xử lý</button></div>`
        : ""}</td>
    </tr>`;
  };
  const histRow = (h) => {
    const [id, type, target, decision, who, why, when] = h;
    return `<tr class="pf-v5-c-table__tr">
      <th class="pf-v5-c-table__th" data-label="Yêu cầu" scope="row"><strong>${esc(TYPE[type])}</strong><span class="lh-sub"><code>${id}</code> · ${esc(target)}</span></th>
      <td class="pf-v5-c-table__td" data-label="Quyết định">${decision === "approved" ? status("success", "Đã duyệt") : decision === "withdrawn" ? status("neutral", "Đã rút lại") : status("danger", "Từ chối")}</td>
      <td class="pf-v5-c-table__td" data-label="Người duyệt · lý do">${esc(who)}<span class="lh-sub">${esc(why)}</span></td>
      <td class="pf-v5-c-table__td lh-nowrap" data-label="Thời điểm">${when}</td>
    </tr>`;
  };
  const refilter = (tableId) => {
    const tb = document.querySelector(`[data-filter-table="${tableId}"] [data-filter="q"]`);
    if (tb) tb.dispatchEvent(new Event("input"));
  };
  function render() {
    $("req-body").innerHTML = requests.map(reqRow).join("");
    $("alert-body").innerHTML = alerts.map(alertRow).join("");
    $("hist-body").innerHTML = history.map(histRow).join("");
    renderStats();
    refilter("req-table");
    refilter("alert-table");
  }
  render();

  // stat cards also switch to the tab that holds their table
  document.addEventListener("click", (e) => {
    const card = e.target.closest("[data-stat-tab]");
    if (card) $(card.dataset.statTab).click();
  }, true);
  document.addEventListener("keydown", (e) => {
    const c = e.target.closest && e.target.closest(".lh-stat-card[role=button]");
    if (c && (e.key === "Enter" || e.key === " ")) { e.preventDefault(); c.click(); }
  });

  // ---- JSON diff (line LCS, side by side) ----
  const lines = (obj) => (Object.keys(obj).length ? JSON.stringify(obj, null, 2).split("\n") : []);
  function diff(a, b) {
    const n = a.length, m = b.length;
    const dp = Array.from({ length: n + 1 }, () => new Array(m + 1).fill(0));
    for (let i = n - 1; i >= 0; i--) for (let j = m - 1; j >= 0; j--) dp[i][j] = a[i] === b[j] ? dp[i + 1][j + 1] + 1 : Math.max(dp[i + 1][j], dp[i][j + 1]);
    const out = [];
    let i = 0, j = 0;
    while (i < n || j < m) {
      if (i < n && j < m && a[i] === b[j]) { out.push(["ctx", a[i], b[j]]); i++; j++; }
      else if (i < n && (j === m || dp[i + 1][j] >= dp[i][j + 1])) { out.push(["del", a[i], null]); i++; }
      else { out.push(["add", null, b[j]]); j++; }
    }
    // pair a deletion run with the following addition run so changed lines sit side by side
    const rows = [];
    for (let k = 0; k < out.length; ) {
      if (out[k][0] === "ctx") { rows.push([["ctx", out[k][1]], ["ctx", out[k][2]]]); k++; continue; }
      const dels = [], adds = [];
      while (k < out.length && out[k][0] === "del") dels.push(out[k++][1]);
      while (k < out.length && out[k][0] === "add") adds.push(out[k++][2]);
      for (let x = 0; x < Math.max(dels.length, adds.length); x++)
        rows.push([x < dels.length ? ["del", dels[x]] : ["pad", ""], x < adds.length ? ["add", adds[x]] : ["pad", ""]]);
    }
    return rows;
  }
  function renderDiff(before, after) {
    const rows = diff(lines(before), lines(after));
    const col = (side, title) =>
      `<div class="lh-diff__col"><div class="lh-diff__head">${title}</div><pre>${rows
        .map((r) => `<span class="l ${r[side][0]}">${esc(r[side][1]) || " "}</span>`)
        .join("")}</pre></div>`;
    const empty = !Object.keys(before).length;
    $("rv-diff").innerHTML = col(0, empty ? "Hiện tại (chưa tồn tại)" : "Hiện tại") + col(1, "Sau khi duyệt");
    const changed = rows.filter((r) => r[0][0] === "del" || r[1][0] === "add").length;
    $("rv-diff-count").textContent = `· ${changed} dòng thay đổi`;
  }

  // ---- review dialog ----
  const bd = $("modal-review");
  const reason = $("rv-reason");
  const checked = $("rv-checked");
  const approve = $("rv-approve");
  const reject = $("rv-reject");
  const withdraw = $("rv-withdraw");
  let current = 2;
  const sync = () => {
    const r = requests[current];
    const len = reason.value.trim().length;
    const ok = !!r && !r[4] && len >= MIN_REASON;
    $("rv-counter").textContent = `${len}/1000 ký tự, tối thiểu ${MIN_REASON}${ok && !checked.checked ? " · đánh dấu đã xem thay đổi để phê duyệt" : ""}`;
    approve.disabled = !(ok && checked.checked);
    reject.disabled = !ok;
    [approve, reject].forEach((b) => b.setAttribute("aria-disabled", String(b.disabled)));
  };
  function load(i) {
    current = i;
    const r = requests[i];
    if (!r) return;
    const [id, type, target, requester, self, created, due, overdue, risk, why, before, after] = r;
    $("rv-title").textContent = `${TYPE[type]} · ${id}`;
    $("rv-desc").innerHTML = `Loại <code>${type}</code> · tạo lúc ${created} · ${overdue ? `<strong class="lh-danger-text">${esc(due)}</strong>` : esc(due)}`;
    $("rv-summary").innerHTML = `<div><dt>Đối tượng</dt><dd>${esc(target)}</dd></div><div><dt>Người yêu cầu</dt><dd>${esc(requester)}</dd></div><div><dt>Mức rủi ro</dt><dd>${status(...RISK[risk])}</dd></div><div><dt>Người phê duyệt</dt><dd>${self ? "Cần quản trị viên khác" : "Bạn (khác người yêu cầu)"}</dd></div>`;
    $("rv-req-reason").textContent = why;
    renderDiff(before, after);
    $("rv-self").hidden = !self;
    reason.disabled = self;
    checked.disabled = self;
    withdraw.hidden = !self;
    approve.hidden = self;
    reject.hidden = self;
    reason.value = "";
    checked.checked = false;
    sync();
  }
  reason.addEventListener("input", sync);
  checked.addEventListener("change", sync);
  document.addEventListener("click", (e) => {
    const b = e.target.closest("[data-review]");
    if (b) {
      e.preventDefault();
      load(Number(b.dataset.review));
      window.LH.openModal("modal-review", b);
      return;
    }
    const done = e.target.closest("[data-alert-done]");
    if (done) {
      const a = alerts[Number(done.dataset.alertDone)];
      a[5] = "done";
      render();
      window.LH.toast(`Đã đánh dấu ${a[0]} là đã xử lý; ghi nhật ký kèm tên bạn`);
    }
  });
  bd.addEventListener("lh:open", (e) => { if (!e.detail.opener) load(requests.length > 2 ? 2 : 0); });
  const decide = (decision) => {
    const r = requests[current];
    const now = new Date();
    const when = `${String(now.getDate()).padStart(2, "0")}/${String(now.getMonth() + 1).padStart(2, "0")} ${String(now.getHours()).padStart(2, "0")}:${String(now.getMinutes()).padStart(2, "0")}`;
    history.unshift([r[0], r[1], r[2], decision, decision === "withdrawn" ? "Bạn (người yêu cầu)" : "Bạn", decision === "withdrawn" ? "Rút lại trước khi được xử lý" : reason.value.trim(), when]);
    requests.splice(current, 1);
    render();
    window.LH.closeModal(bd, { force: true });
    const msg = decision === "approved"
      ? `Đã phê duyệt ${r[0]}; thay đổi có hiệu lực và người yêu cầu nhận thông báo`
      : decision === "rejected"
        ? `Đã từ chối ${r[0]}; lý do được gửi cho ${r[3]}`
        : `Đã rút lại ${r[0]}`;
    window.LH.toast(msg, decision === "rejected" ? "danger" : "success");
  };
  approve.addEventListener("click", () => !approve.disabled && decide("approved"));
  reject.addEventListener("click", () => !reject.disabled && decide("rejected"));
  withdraw.addEventListener("click", () => decide("withdrawn"));

  // Prototype gallery deep link: #alerts opens the login alerts tab
  const alertsTab = () => location.hash === "#alerts" && setTimeout(() => $("tab-alerts").click(), 0);
  window.addEventListener("load", alertsTab);
  window.addEventListener("hashchange", alertsTab);

  $("filter-overdue").addEventListener("click", (e) => {
    e.preventDefault();
    $("tab-requests").click();
    const sel = document.querySelector('[data-filter="flag"]');
    sel.value = "overdue";
    sel.dispatchEvent(new Event("change"));
    $("req-table").scrollIntoView({ behavior: "smooth" });
  });
  $("export-approvals").addEventListener("click", () => {
    const out = [["Mã", "Loại", "Đối tượng", "Người yêu cầu", "Thời hạn", "Rủi ro"]];
    requests.forEach((r) => out.push([r[0], r[1], r[2], r[3], r[6], RISK[r[8]][1]]));
    downloadCsv("lockhead-phe-duyet.csv", out);
    window.LH.toast(`Đã xuất ${out.length - 1} yêu cầu đang mở`);
  });
})();
