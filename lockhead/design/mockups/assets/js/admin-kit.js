/*
 * Small render helpers shared by the admin screens. They output the
 * PatternFly v5 markup that the React components produce, so the static
 * mockup and the real page have the same DOM:
 *   status()   -> <Label> with a dot icon (lh-status--*)
 *   progress() -> <Progress size="sm">
 *   tag()      -> <Label isCompact> for codes such as lockhead-phr
 *   fmt()      -> Intl.NumberFormat("vi") like StatCardRow
 */
(() => {
  "use strict";
  const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" })[c]);
  const fmt = (n, opts) => new Intl.NumberFormat("vi-VN", opts).format(n);
  const TONES = { success: "success", danger: "danger", warning: "warning", info: "info", neutral: "neutral" };
  const status = (tone, text) =>
    `<span class="pf-v5-c-label lh-status lh-status--${TONES[tone] || "neutral"}"><span class="pf-v5-c-label__content"><span class="pf-v5-c-label__icon" aria-hidden="true"></span><span class="pf-v5-c-label__text">${esc(text)}</span></span></span>`;
  const tag = (text) => `<span class="pf-v5-c-label pf-m-compact lh-tag"><span class="pf-v5-c-label__content"><span class="pf-v5-c-label__text">${esc(text)}</span></span></span>`;
  const progress = (pct, label) => {
    const tone = pct >= 95 ? "" : pct >= 80 ? " pf-m-warning" : " pf-m-danger";
    const shown = fmt(pct, { maximumFractionDigits: 1 }) + "%";
    return `<div class="pf-v5-c-progress pf-m-sm pf-m-outside lh-progress${tone}">
      <div class="pf-v5-c-progress__bar" role="progressbar" aria-valuemin="0" aria-valuemax="100" aria-valuenow="${pct}" aria-label="${esc(label || "Tỷ lệ")}: ${shown}">
        <div class="pf-v5-c-progress__indicator" style="width:${pct}%"></div>
      </div>
      <div class="pf-v5-c-progress__measure">${shown}</div>
    </div>`;
  };
  const icons = {
    angle: '<svg fill="currentColor" height="1em" width="1em" viewBox="0 0 320 512" aria-hidden="true"><path d="M143 352.3L7 216.3c-9.4-9.4-9.4-24.6 0-33.9l22.6-22.6c9.4-9.4 24.6-9.4 33.9 0l96.4 96.4 96.4-96.4c9.4-9.4 24.6-9.4 33.9 0l22.6 22.6c9.4 9.4 9.4 24.6 0 33.9l-136 136c-9.2 9.4-24.4 9.4-33.8 0z"/></svg>',
    search: '<svg fill="currentColor" height="1em" width="1em" viewBox="0 0 512 512" aria-hidden="true"><path d="M505 442.7L405.3 343c-4.5-4.5-10.6-7-17-7H372c27.6-35.3 44-79.7 44-128C416 93.1 322.9 0 208 0S0 93.1 0 208s93.1 208 208 208c48.3 0 92.7-16.4 128-44v16.3c0 6.4 2.5 12.5 7 17l99.7 99.7c9.4 9.4 24.6 9.4 33.9 0l28.3-28.3c9.4-9.4 9.4-24.6.1-34zM208 336c-70.7 0-128-57.2-128-128 0-70.7 57.2-128 128-128 70.7 0 128 57.2 128 128 0 70.7-57.2 128-128 128z"/></svg>',
    plus: '<svg fill="currentColor" height="1em" width="1em" viewBox="0 0 448 512" aria-hidden="true"><path d="M416 208H272V64c0-17.67-14.33-32-32-32h-32c-17.67 0-32 14.33-32 32v144H32c-17.67 0-32 14.33-32 32v32c0 17.67 14.33 32 32 32h144v144c0 17.67 14.33 32 32 32h32c17.67 0 32-14.33 32-32V304h144c17.67 0 32-14.33 32-32v-32c0-17.67-14.33-32-32-32z"/></svg>',
    download: '<svg fill="currentColor" height="1em" width="1em" viewBox="0 0 512 512" aria-hidden="true"><path d="M216 0h80c13.3 0 24 10.7 24 24v168h87.7c17.8 0 26.7 21.5 14.1 34.1L269.7 378.3c-7.5 7.5-19.8 7.5-27.3 0L90.1 226.1c-12.6-12.6-3.7-34.1 14.1-34.1H192V24c0-13.3 10.7-24 24-24zm296 376v112c0 13.3-10.7 24-24 24H24c-13.3 0-24-10.7-24-24V376c0-13.3 10.7-24 24-24h146.7l49 49c20.1 20.1 52.5 20.1 72.6 0l49-49H488c13.3 0 24 10.7 24 24z"/></svg>',
    times: '<svg fill="currentColor" height="1em" width="1em" viewBox="0 0 352 512" aria-hidden="true"><path d="M242.72 256l100.07-100.07c12.28-12.28 12.28-32.19 0-44.48l-22.24-22.24c-12.28-12.28-32.19-12.28-44.48 0L176 189.28 75.93 89.21c-12.28-12.28-32.19-12.28-44.48 0L9.21 111.45c-12.28 12.28-12.28 32.19 0 44.48L109.28 256 9.21 356.07c-12.28 12.28-12.28 32.19 0 44.48l22.24 22.24c12.28 12.28 32.2 12.28 44.48 0L176 322.72l100.07 100.07c12.28 12.28 32.2 12.28 44.48 0l22.24-22.24c12.28-12.28 12.28-32.19 0-44.48L242.72 256z"/></svg>',
    copy: '<svg fill="currentColor" height="1em" width="1em" viewBox="0 0 448 512" aria-hidden="true"><path d="M320 448v40c0 13.255-10.745 24-24 24H24c-13.255 0-24-10.745-24-24V120c0-13.255 10.745-24 24-24h72v296c0 30.879 25.121 56 56 56h168zm0-344V0H152c-13.255 0-24 10.745-24 24v368c0 13.255 10.745 24 24 24h272c13.255 0 24-10.745 24-24V128H344c-13.2 0-24-10.8-24-24zm120.971-31.029L375.029 7.029A24 24 0 0 0 358.059 0H352v96h96v-6.059a24 24 0 0 0-7.029-16.97z"/></svg>',
    warn: '<svg fill="currentColor" height="1em" width="1em" viewBox="0 0 576 512" aria-hidden="true"><path d="M569.517 440.013C587.975 472.007 564.806 512 527.94 512H48.054c-36.937 0-59.999-40.055-41.577-71.987L246.423 23.985c18.467-32.009 64.72-31.951 83.154 0l239.94 416.028zM288 354c-25.405 0-46 20.595-46 46s20.595 46 46 46 46-20.595 46-46-20.595-46-46-46zm-43.673-165.346l7.418 136c.347 6.364 5.609 11.346 11.982 11.346h48.546c6.373 0 11.635-4.982 11.982-11.346l7.418-136c.375-6.874-5.098-12.654-11.982-12.654h-63.383c-6.884 0-12.356 5.78-11.981 12.654z"/></svg>',
    info: '<svg fill="currentColor" height="1em" width="1em" viewBox="0 0 512 512" aria-hidden="true"><path d="M256 8C119.043 8 8 119.083 8 256c0 136.997 111.043 248 248 248s248-111.003 248-248C504 119.083 392.957 8 256 8zm0 110c23.196 0 42 18.804 42 42s-18.804 42-42 42-42-18.804-42-42 18.804-42 42-42zm56 254c0 6.627-5.373 12-12 12h-88c-6.627 0-12-5.373-12-12v-24c0-6.627 5.373-12 12-12h12v-64h-12c-6.627 0-12-5.373-12-12v-24c0-6.627 5.373-12 12-12h64c6.627 0 12 5.373 12 12v100h12c6.627 0 12 5.373 12 12v24z"/></svg>',
    check: '<svg fill="currentColor" height="1em" width="1em" viewBox="0 0 512 512" aria-hidden="true"><path d="M504 256c0 136.967-111.033 248-248 248S8 392.967 8 256 119.033 8 256 8s248 111.033 248 248zM227.314 387.314l184-184c6.248-6.248 6.248-16.379 0-22.627l-22.627-22.627c-6.248-6.249-16.379-6.249-22.628 0L216 308.118l-70.059-70.059c-6.248-6.248-16.379-6.248-22.628 0l-22.627 22.627c-6.248 6.248-6.248 16.379 0 22.627l104 104c6.249 6.249 16.379 6.249 22.628.001z"/></svg>',
    lock: '<svg fill="currentColor" height="1em" width="1em" viewBox="0 0 448 512" aria-hidden="true"><path d="M400 224h-24v-72C376 68.2 307.8 0 224 0S72 68.2 72 152v72H48c-26.5 0-48 21.5-48 48v192c0 26.5 21.5 48 48 48h352c26.5 0 48-21.5 48-48V272c0-26.5-21.5-48-48-48zm-104 0H152v-72c0-39.7 32.3-72 72-72s72 32.3 72 72v72z"/></svg>',
    kebab: '<svg fill="currentColor" height="1em" width="1em" viewBox="0 0 192 512" aria-hidden="true"><path d="M96 184c39.8 0 72 32.2 72 72s-32.2 72-72 72-72-32.2-72-72 32.2-72 72-72zM24 80c0 39.8 32.2 72 72 72s72-32.2 72-72S135.8 8 96 8 24 40.2 24 80zm0 352c0 39.8 32.2 72 72 72s72-32.2 72-72-32.2-72-72-72-72 32.2-72 72z"/></svg>',
  };

  // field validation helper: marks a PF v5 form control as error and fills its helper text
  function setError(input, message) {
    const ctl = input.closest(".pf-v5-c-form-control");
    const group = input.closest(".pf-v5-c-form__group");
    const helper = group && group.querySelector("[data-helper]");
    if (ctl) {
      ctl.classList.toggle("pf-m-error", !!message);
      ctl.classList.toggle("pf-m-success", message === "");
    }
    input.setAttribute("aria-invalid", String(!!message));
    if (helper) {
      if (!helper.dataset.default) helper.dataset.default = helper.innerHTML;
      helper.innerHTML = message
        ? `<div class="pf-v5-c-helper-text"><div class="pf-v5-c-helper-text__item pf-m-error" id="${input.id}-helper"><span class="pf-v5-c-helper-text__item-icon">${icons.warn}</span><span class="pf-v5-c-helper-text__item-text">${message}</span></div></div>`
        : helper.dataset.default;
      if (message) input.setAttribute("aria-describedby", `${input.id}-helper`);
    }
    return !message;
  }

  function downloadCsv(filename, rows) {
    const csv = rows.map((r) => r.map((c) => `"${String(c).replace(/"/g, '""')}"`).join(",")).join("\r\n");
    const blob = new Blob(["﻿" + csv], { type: "text/csv;charset=utf-8" });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    setTimeout(() => {
      URL.revokeObjectURL(a.href);
      a.remove();
    }, 200);
  }

  // fill <span data-icon="name"> placeholders (static markup) with the inline SVG icons
  const fillIcons = (root = document) => root.querySelectorAll("[data-icon]").forEach((el) => {
    if (!el.firstChild) el.innerHTML = icons[el.dataset.icon] || "";
  });
  fillIcons();

  window.LHKit = { esc, fmt, status, tag, progress, icons, setError, downloadCsv, fillIcons };
})();
