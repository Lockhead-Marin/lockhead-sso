/* Lockhead login mockup (screen 01): MH-01..MH-05 behaviour in vanilla JS.
 * Strings marked data-msg come from the theme bundles (messages_vi/en/km.properties);
 * mockup-only keys fall back to English when a Khmer string is missing. */
(function () {
  "use strict";
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => Array.from(r.querySelectorAll(s));

  const MSG = {
    vi: {
      loginAccountTitle: "Đăng nhập vào tài khoản của bạn", lockedTitle: "Tài khoản tạm thời bị khóa",
      webauthnTitle: "Xác thực bằng Passkey", otpTitle: "Nhập mã xác thực", successTitle: "Xác thực thành công",
      languageLabel: "Ngôn ngữ", clientPrefix: "Tiếp tục tới",
      usernameOrEmail: "Tên đăng nhập hoặc email công việc", password: "Mật khẩu",
      rememberMe: "Ghi nhớ tên đăng nhập trong 30 ngày", doLogIn: "Đăng nhập", doForgotPassword: "Quên mật khẩu?",
      doTryAnotherWay: "Thử phương thức xác thực khác", restartLoginTooltip: "Đăng nhập lại bằng tài khoản khác",
      invalidUserMessage: "Tên đăng nhập hoặc mật khẩu không đúng.",
      accountTemporarilyDisabledMessage: "Tài khoản tạm thời bị khóa sau nhiều lần thử không thành công. Vui lòng chờ hoặc đặt lại mật khẩu qua email.",
      lockheadIntroTitle: "Đăng nhập một lần & Bảo vệ danh tính",
      lockheadIntroSubtitle: "Đăng nhập một lần với xác thực đa yếu tố để truy cập an toàn các ứng dụng được kết nối.",
      lockheadIntroPointSso: "Một danh tính xác thực duy nhất cho mọi ứng dụng nội bộ được cấp quyền.",
      lockheadIntroPointMfa: "Bắt buộc xác thực bước hai bằng Passkey, ứng dụng TOTP hoặc mã khôi phục.",
      lockheadIntroPointDevice: "Bảo vệ phiên đăng nhập liên tục và cảnh báo khi có thiết bị mới.",
      lockheadMfaPolicyNotice: "Mọi tài khoản đều yêu cầu xác thực hai yếu tố trong mỗi lần đăng nhập.",
      lockheadFooterSecurityNote: "Tuyệt đối không chia sẻ mật khẩu, mã xác thực hoặc mã khôi phục cho bất kỳ ai.",
      lockheadFooterSupportDefault: "Cần hỗ trợ đăng nhập? Liên hệ bộ phận hỗ trợ CNTT của bạn.",
      identityProviderLabel: "Hoặc đăng nhập bằng", idpAd: "Tài khoản miền nội bộ", idpPartner: "Tài khoản đối tác",
      capsLock: "Caps Lock đang bật.", requiredUser: "Vui lòng nhập tên đăng nhập hoặc email.", requiredPass: "Vui lòng nhập mật khẩu.",
      attemptsLeft: "Còn {0} lần thử trước khi tài khoản bị khóa tạm thời 15 phút.",
      lockRetryIn: "Bạn có thể thử lại sau", resetByMail: "Đặt lại mật khẩu qua email", lockRef: "Mã tham chiếu khi liên hệ CNTT:",
      lockContact: "Không phải bạn thực hiện các lần thử này? Báo ngay cho bộ phận CNTT qua số nội bộ 1900 hoặc cổng hỗ trợ.",
      backToLogin: "← Quay lại đăng nhập", changeAccount: "Đổi tài khoản",
      passkeyReason: "Tài khoản thuộc nhóm", passkeyReason2: "nên bắt buộc xác thực bằng Passkey.",
      passkeyHint: "Dùng vân tay, Face ID, Windows Hello hoặc khóa bảo mật đã đăng ký.",
      passkeyWaiting: "Đang chờ thiết bị xác nhận… Làm theo hướng dẫn trên màn hình của hệ điều hành.",
      passkeyFailed: "Không xác thực được Passkey.", passkeyFailedHint: "Yêu cầu đã bị hủy hoặc hết thời gian. Hãy thử lại, hoặc dùng khóa bảo mật USB/NFC.",
      webauthnDo: "Xác thực bằng Passkey", securityKey: "Dùng khóa bảo mật (USB / NFC)",
      passkeyNoTotp: "Nhóm tài khoản này không chấp nhận mã TOTP hoặc SMS. Nếu mất Passkey, liên hệ CNTT để được cấp lại sau khi xác minh danh tính.",
      otpDevice: "Nhập mã 6 số từ ứng dụng xác thực trên", otpLegend: "Mã xác thực một lần", otpRefresh: "Mã trong ứng dụng đổi sau", seconds: "giây",
      verify: "Xác minh", useRecovery: "Dùng mã khôi phục",
      antiPhishing: "Bộ phận CNTT không bao giờ hỏi mã này qua điện thoại, email hay tin nhắn. Chỉ nhập mã trên trang có địa chỉ sso của công ty.",
      otpIncomplete: "Nhập đủ 6 chữ số.", otpWrong: "Mã không đúng hoặc đã hết hạn. Còn {0} lần thử.",
      successText: "Đang chuyển hướng về ứng dụng… (bản mẫu dừng tại đây)", restart: "↺ Chạy lại luồng đăng nhập",
      mailSent: "Đã gửi liên kết đặt lại mật khẩu tới email công việc.", notInMockup: "Bản mẫu: chức năng này không nằm trong phạm vi màn hình.",
    },
    en: {
      loginAccountTitle: "Sign in to your account", lockedTitle: "Account temporarily locked",
      webauthnTitle: "Verify with passkey", otpTitle: "Enter verification code", successTitle: "Verified",
      languageLabel: "Language", clientPrefix: "Continue to",
      usernameOrEmail: "Username or work email", password: "Password", rememberMe: "Remember username for 30 days",
      doLogIn: "Sign in", doForgotPassword: "Forgot password?", doTryAnotherWay: "Try another verification method",
      restartLoginTooltip: "Start over with a different account", invalidUserMessage: "Username or password is incorrect.",
      accountTemporarilyDisabledMessage: "Sign-in is temporarily locked after multiple failed attempts. Please wait or reset your password by email.",
      lockheadIntroTitle: "Single Sign-On & Identity Protection",
      lockheadIntroSubtitle: "Sign in once with multi-factor authentication to access your connected applications securely.",
      lockheadIntroPointSso: "One verified identity across all authorized enterprise applications.",
      lockheadIntroPointMfa: "Mandatory second factor with passkey, authenticator app, or recovery code.",
      lockheadIntroPointDevice: "Continuous session protection and new-device sign-in alerts.",
      lockheadMfaPolicyNotice: "All accounts require two-factor verification on every sign-in.",
      lockheadFooterSecurityNote: "Never share your password, authenticator code, or recovery code with anyone.",
      lockheadFooterSupportDefault: "Need help signing in? Contact your IT Support desk.",
      identityProviderLabel: "Or sign in with", idpAd: "Internal domain account", idpPartner: "Partner account",
      capsLock: "Caps Lock is on.", requiredUser: "Enter your username or email.", requiredPass: "Enter your password.",
      attemptsLeft: "{0} attempts left before the account is locked for 15 minutes.",
      lockRetryIn: "You can try again in", resetByMail: "Reset password by email", lockRef: "Reference code for IT:",
      lockContact: "Not you? Report it to IT right away on extension 1900 or the support portal.",
      backToLogin: "← Back to sign in", changeAccount: "Switch account",
      passkeyReason: "Accounts in group", passkeyReason2: "must verify with a passkey.",
      passkeyHint: "Use your fingerprint, Face ID, Windows Hello or a registered security key.",
      passkeyWaiting: "Waiting for your device… Follow the prompt from your operating system.",
      passkeyFailed: "Passkey verification failed.", passkeyFailedHint: "The request was cancelled or timed out. Try again, or use a USB/NFC security key.",
      webauthnDo: "Verify with passkey", securityKey: "Use a security key (USB / NFC)",
      passkeyNoTotp: "This group does not accept TOTP or SMS codes. If you lost your passkey, contact IT to re-enrol after identity checks.",
      otpDevice: "Enter the 6-digit code from the authenticator app on", otpLegend: "One-time code", otpRefresh: "The code in your app changes in", seconds: "s",
      verify: "Verify", useRecovery: "Use a recovery code",
      antiPhishing: "IT never asks for this code by phone, email or chat. Only enter it on the company sso address.",
      otpIncomplete: "Enter all 6 digits.", otpWrong: "Wrong or expired code. {0} attempts left.",
      successText: "Redirecting to the application… (the mockup stops here)", restart: "↺ Run the sign-in flow again",
      mailSent: "A password reset link was sent to your work email.", notInMockup: "Mockup: this action is out of scope.",
    },
    km: {
      loginAccountTitle: "ចូលទៅកាន់គណនីរបស់អ្នក", usernameOrEmail: "ឈ្មោះអ្នកប្រើប្រាស់ ឬអ៊ីមែលការងារ", password: "ពាក្យសម្ងាត់",
      rememberMe: "ចងចាំឈ្មោះអ្នកប្រើប្រាស់រយៈពេល 30 ថ្ងៃ", doLogIn: "ចូលប្រើ", doForgotPassword: "ភ្លេចពាក្យសម្ងាត់?",
      doTryAnotherWay: "សាកល្បងវិធីផ្ទៀងផ្ទាត់ផ្សេងទៀត", restartLoginTooltip: "ចាប់ផ្តើមម្តងទៀតជាមួយគណនីផ្សេង",
      invalidUserMessage: "ឈ្មោះអ្នកប្រើប្រាស់ ឬពាក្យសម្ងាត់មិនត្រឹមត្រូវទេ។",
      accountTemporarilyDisabledMessage: "ការចូលត្រូវបានចាក់សោជាបណ្តោះអាសន្នបន្ទាប់ពីព្យាយាមមិនបានសម្រេចច្រើនដង។ សូមរង់ចាំ ឬកំណត់ពាក្យសម្ងាត់ឡើងវិញតាមអ៊ីមែល។",
      lockheadIntroTitle: "ការចូលតែមួយដង និងការការពារអត្តសញ្ញាណ",
      lockheadIntroSubtitle: "ចូលតែមួយដងដោយប្រើការផ្ទៀងផ្ទាត់ពហុកត្តា ដើម្បីចូលប្រើកម្មវិធីដែលបានភ្ជាប់ដោយសុវត្ថិភាព។",
      lockheadIntroPointSso: "អត្តសញ្ញាណតែមួយសម្រាប់គ្រប់កម្មវិធីសហគ្រាសដែលមានសិទ្ធិ។",
      lockheadIntroPointMfa: "តម្រូវឱ្យមានការផ្ទៀងផ្ទាត់ជំហានទីពីរដោយប្រើ Passkey កម្មវិធីផ្ទៀងផ្ទាត់ ឬលេខកូដសង្គ្រោះ។",
      lockheadIntroPointDevice: "ការការពារសម័យប្រើប្រាស់ជាប្រចាំ និងការជូនដំណឹងនៅពេលមានឧបករណ៍ថ្មី។",
      lockheadMfaPolicyNotice: "គ្រប់គណនីទាំងអស់តម្រូវឱ្យមានការផ្ទៀងផ្ទាត់ពីរកត្តានៅរាល់ការចូលប្រើប្រាស់។",
      lockheadFooterSecurityNote: "សូមកុំចែករំលែកពាក្យសម្ងាត់ លេខកូដផ្ទៀងផ្ទាត់ ឬលេខកូដសង្គ្រោះរបស់អ្នកជាមួយអ្នកដទៃ។",
      lockheadFooterSupportDefault: "ត្រូវការជំនួយក្នុងការចូលប្រើប្រាស់? សូមទាក់ទងផ្នែកគាំទ្រព័ត៌មានវិទ្យា។",
    },
  };
  const TITLE = { "mh-01": "loginAccountTitle", "mh-02": "loginAccountTitle", "mh-03": "lockedTitle", "mh-04": "webauthnTitle", "mh-05": "otpTitle" };
  const MAX_TRIES = 5;
  const OTP_OK = "246810";

  let lang = "vi";
  let state = "mh-01";
  let fails = 0;
  let otpFails = 0;
  let lockTimer = null;
  let otpTimer = null;

  const t = (key, ...args) => {
    const s = (MSG[lang] && MSG[lang][key]) || MSG.en[key] || MSG.vi[key] || key;
    return args.reduce((acc, a, i) => acc.replace(`{${i}}`, a), s);
  };
  const toast = (msg, v) => window.LH && window.LH.toast(msg, v);

  /* ---------- i18n (language switcher keeps the current state) ---------- */
  function applyLang(next) {
    lang = next;
    document.documentElement.lang = next;
    $$("[data-msg]").forEach((el) => { if (el.id !== "kc-page-title") el.textContent = t(el.dataset.msg); });
    $$("[data-msg-attr]").forEach((el) => {
      const [attr, key] = el.dataset.msgAttr.split(":");
      el.setAttribute(attr, t(key));
    });
    $$(".lockhead-locale-link").forEach((a) => {
      if (a.dataset.locale === next) a.setAttribute("aria-current", "true");
      else a.removeAttribute("aria-current");
    });
    setTitle();
    if (fails && state !== "mh-03") showAttempts();
  }
  function setTitle(key) {
    const title = $("#kc-page-title");
    title.dataset.msg = key || ( $("#lh-success").hidden ? TITLE[state] : "successTitle");
    title.textContent = t(title.dataset.msg);
    document.title = `${title.textContent} · Lockhead SSO`;
  }

  /* ---------- Helper text (PF v6 field errors) ---------- */
  function fieldError(input, msg) {
    const ctl = input.closest(".pf-v6-c-form-control");
    const helper = document.getElementById(input.getAttribute("aria-describedby"));
    const box = helper && $(".pf-v6-c-helper-text", helper);
    if (ctl) ctl.classList.toggle("pf-m-error", !!msg);
    input.setAttribute("aria-invalid", String(!!msg));
    if (box) {
      box.innerHTML = msg
        ? `<div class="pf-v6-c-helper-text__item pf-m-error"><span class="pf-v6-c-helper-text__item-text">${msg}</span></div>`
        : "";
    }
    return !msg;
  }

  /* ---------- MH-01 / MH-02 ---------- */
  function showAttempts() {
    const left = MAX_TRIES - fails;
    $("#kc-login-alert").hidden = false;
    $("#kc-login-attempts").textContent = left <= 3 ? t("attemptsLeft", left) : "";
  }
  function resetLogin() {
    $("#kc-login-alert").hidden = true;
    ["#username", "#password"].forEach((s) => fieldError($(s), ""));
  }
  function wireLogin() {
    const form = $("#kc-form-login");
    const user = $("#username");
    const pass = $("#password");
    form.addEventListener("submit", (e) => {
      e.preventDefault();
      const okU = fieldError(user, user.value.trim() ? "" : t("requiredUser"));
      const okP = fieldError(pass, pass.value ? "" : t("requiredPass"));
      if (!okU || !okP) { (okU ? pass : user).focus(); return; }
      const btn = $("#kc-login");
      btn.disabled = true;
      btn.classList.add("pf-m-progress");
      setTimeout(() => {
        btn.disabled = false;
        btn.classList.remove("pf-m-progress");
        if (pass.value === "sai" || pass.value.length < 8) {
          fails += 1;
          pass.value = "";
          if (fails >= MAX_TRIES) { $("#locked-username").value = user.value.trim(); go("mh-03"); return; }
          state = "mh-02";
          showAttempts();
          fieldError(pass, " ");
          pass.closest(".pf-v6-c-form-control").classList.add("pf-m-error");
          $("#input-error-password .pf-v6-c-helper-text").innerHTML = "";
          pass.focus();
          return;
        }
        fails = 0;
        const name = user.value.trim().split("@")[0];
        $("#kc-attempted-username").value = name;
        $(".lockhead-avatar").textContent = initials(name);
        go(/ketoan/i.test(name) ? "mh-04" : "mh-05");
      }, 600);
    });
    user.addEventListener("input", () => fieldError(user, ""));
    pass.addEventListener("input", () => fieldError(pass, ""));
    const caps = (e) => { if (e.getModifierState) $("#lh-capslock").hidden = !e.getModifierState("CapsLock"); };
    pass.addEventListener("keydown", caps);
    pass.addEventListener("keyup", caps);
    pass.addEventListener("blur", () => ($("#lh-capslock").hidden = true));
  }
  const initials = (n) => n.split(/[._-]/).filter(Boolean).slice(0, 2).map((p) => p[0].toUpperCase()).join("") || "?";

  /* ---------- MH-03 lock countdown ---------- */
  function startLock() {
    clearInterval(lockTimer);
    const now = new Date();
    const rnd = Math.random().toString(36).slice(2, 6).toUpperCase();
    $("#lh-lock-ref").textContent = `LK-${String(now.getHours()).padStart(2, "0")}${String(now.getMinutes()).padStart(2, "0")}-${rnd}`;
    let left = 15 * 60;
    const btn = $("#lh-locked-login");
    btn.disabled = true;
    const tick = () => {
      $("#lh-lock-timer").textContent = `${String(Math.floor(left / 60)).padStart(2, "0")}:${String(left % 60).padStart(2, "0")}`;
      if (left <= 0) { clearInterval(lockTimer); btn.disabled = false; }
      left -= 1;
    };
    tick();
    lockTimer = setInterval(tick, 1000);
  }

  /* ---------- MH-04 passkey (simulated navigator.credentials.get) ---------- */
  function wirePasskey() {
    let tries = 0;
    const run = (btn) => {
      const glyph = $("#lh-passkey-glyph");
      const status = $("#lh-passkey-status");
      $("#lh-passkey-error").hidden = true;
      $$("#kc-form-webauthn button").forEach((b) => (b.disabled = true));
      btn.classList.add("pf-m-progress");
      glyph.classList.add("is-waiting");
      status.textContent = t("passkeyWaiting");
      setTimeout(() => {
        $$("#kc-form-webauthn button").forEach((b) => (b.disabled = false));
        btn.classList.remove("pf-m-progress");
        glyph.classList.remove("is-waiting");
        status.textContent = t("passkeyHint");
        tries += 1;
        if (tries === 1) { $("#lh-passkey-error").hidden = false; btn.focus(); return; } // first try: user cancelled
        success();
      }, 1400);
    };
    $("#authenticateWebAuthnButton").addEventListener("click", (e) => run(e.currentTarget));
    $("#lh-security-key").addEventListener("click", (e) => run(e.currentTarget));
    $("#reset-login").addEventListener("click", (e) => { e.preventDefault(); go("mh-01"); });
    $("#try-another-way").addEventListener("click", () => toast(t("passkeyNoTotp"), "warning"));
  }

  /* ---------- MH-05 six-box TOTP ---------- */
  function wireOtp() {
    const boxes = $$("#lh-otp-boxes input");
    const hidden = $("#otp");
    const submit = $("#kc-login-otp");
    const sync = () => {
      hidden.value = boxes.map((b) => b.value).join("");
      boxes.forEach((b) => b.classList.toggle("is-filled", !!b.value));
      submit.disabled = hidden.value.length !== 6;
      boxes.forEach((b) => b.closest(".pf-v6-c-form-control").classList.remove("pf-m-error"));
      $("#input-error-otp .pf-v6-c-helper-text").innerHTML = "";
    };
    const fill = (start, digits) => {
      digits.split("").slice(0, 6 - start).forEach((d, i) => (boxes[start + i].value = d));
      const next = Math.min(start + digits.length, 5);
      boxes[next].focus();
      sync();
      if (hidden.value.length === 6) $("#kc-otp-login-form").requestSubmit();
    };
    boxes.forEach((box, i) => {
      box.addEventListener("input", () => {
        const digits = box.value.replace(/\D/g, "");
        box.value = "";
        if (digits) fill(i, digits); else sync();
      });
      box.addEventListener("keydown", (e) => {
        if (e.key === "Backspace" && !box.value && i > 0) { boxes[i - 1].value = ""; boxes[i - 1].focus(); sync(); e.preventDefault(); }
        else if (e.key === "ArrowLeft" && i > 0) { boxes[i - 1].focus(); e.preventDefault(); }
        else if (e.key === "ArrowRight" && i < 5) { boxes[i + 1].focus(); e.preventDefault(); }
      });
      box.addEventListener("paste", (e) => {
        e.preventDefault();
        const digits = (e.clipboardData || window.clipboardData).getData("text").replace(/\D/g, "");
        if (digits) fill(i, digits);
      });
      box.addEventListener("focus", () => box.select());
    });
    $("#kc-otp-login-form").addEventListener("submit", (e) => {
      e.preventDefault();
      const helper = $("#input-error-otp .pf-v6-c-helper-text");
      const err = (msg) => {
        boxes.forEach((b) => b.closest(".pf-v6-c-form-control").classList.add("pf-m-error"));
        helper.innerHTML = `<div class="pf-v6-c-helper-text__item pf-m-error"><span class="pf-v6-c-helper-text__item-text">${msg}</span></div>`;
      };
      if (hidden.value.length !== 6) { err(t("otpIncomplete")); return; }
      if (hidden.value === OTP_OK) { otpFails = 0; success(); return; }
      otpFails += 1;
      if (otpFails >= MAX_TRIES) { go("mh-03"); return; }
      err(t("otpWrong", MAX_TRIES - otpFails));
      boxes.forEach((b) => (b.value = ""));
      hidden.value = "";
      submit.disabled = true;
      boxes[0].focus();
    });
    $("#lh-use-recovery").addEventListener("click", () => toast(t("notInMockup"), "info"));
    $("#try-another-way-otp").addEventListener("click", () => go("mh-04"));
  }
  function startOtpTimer() {
    clearInterval(otpTimer);
    const ring = $("#lh-otp-ring");
    const bar = $(".bar", ring);
    const C = 94.25;
    const tick = () => {
      const left = 30 - (Math.floor(Date.now() / 1000) % 30);
      $("#lh-otp-secs").textContent = left;
      bar.style.strokeDashoffset = String(C * (1 - left / 30));
      ring.classList.toggle("is-low", left <= 5);
    };
    tick();
    otpTimer = setInterval(tick, 1000);
  }

  /* ---------- Flow ---------- */
  function success() {
    $$("section[data-state]").forEach((s) => (s.hidden = true));
    $("#lh-success").hidden = false;
    setTitle("successTitle");
    $("#kc-page-title").focus();
  }
  function go(next) {
    if (location.hash === "#" + next) onState(next);
    else location.hash = next;
  }
  function onState(next) {
    state = next;
    $("#lh-success").hidden = true;
    clearInterval(lockTimer);
    clearInterval(otpTimer);
    if (next === "mh-02") {
      $('[data-state="mh-01"]').hidden = false;
      if (!fails) fails = 3; // opened straight from the gallery: show the "2 attempts left" variant
      $("#username").value = $("#username").value || "nguyen.van.an";
      showAttempts();
    } else if (next === "mh-01") {
      resetLogin();
    } else if (next === "mh-03") {
      startLock();
    } else if (next === "mh-05") {
      otpFails = 0;
      $$("#lh-otp-boxes input").forEach((b) => (b.value = ""));
      $("#otp").value = "";
      $("#kc-login-otp").disabled = true;
      startOtpTimer();
      setTimeout(() => $("#lh-otp-boxes input").focus(), 50);
    }
    setTitle();
  }

  document.addEventListener("lh:state", (e) => onState(e.detail.state));
  document.addEventListener("DOMContentLoaded", () => {
    wireLogin();
    wirePasskey();
    wireOtp();
    $$(".lockhead-locale-link").forEach((a) =>
      a.addEventListener("click", (e) => { e.preventDefault(); applyLang(a.dataset.locale); }),
    );
    $("#lh-lock-back").addEventListener("click", () => { fails = 0; go("mh-01"); });
    $("#lh-reset-mail").addEventListener("click", (e) => { e.preventDefault(); toast(t("mailSent")); });
    $("#lh-forgot").addEventListener("click", (e) => { e.preventDefault(); toast(t("notInMockup"), "info"); });
    $$("[data-idp]").forEach((a) => a.addEventListener("click", (e) => { e.preventDefault(); toast(t("notInMockup"), "info"); }));
    $("#lh-restart").addEventListener("click", () => { fails = 0; $("#kc-form-login").reset(); go("mh-01"); });
  });
})();
