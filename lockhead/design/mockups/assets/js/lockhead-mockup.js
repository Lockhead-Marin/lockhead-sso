/*
 * Lockhead Liquid Glass mockups: shared vanilla behaviour.
 * Each behaviour stands in for a PatternFly React component or a Keycloak
 * login script, so the markup stays the DOM those components render:
 *   modals (Modal / ConfirmDialogModal / ReasonDialog), tabs (Tabs),
 *   clipboard (ClipboardCopy / OneTimeSecret), menus (Dropdown, MenuToggle),
 *   tree table (Table isTreeTable), toolbar filters (KeycloakDataTable),
 *   toasts (AlertGroup isToast), sidebar toggle (Page isManagedSidebar),
 *   password visibility (login resources/js/passwordVisibility.js).
 */
(() => {
  "use strict";

  const $ = (sel, root = document) => root.querySelector(sel);
  const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));
  const pf = () => document.documentElement.dataset.pf || "v5";
  const FOCUSABLE =
    'a[href], button:not([disabled]), input:not([disabled]):not([type="hidden"]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

  /* ---------- Toasts (AlertGroup isToast) ---------- */
  function toast(title, variant = "success") {
    const p = pf();
    let group = $(".lh-toast-group");
    if (!group) {
      group = document.createElement("ul");
      group.className = `pf-${p}-c-alert-group pf-m-toast lh-toast-group`;
      group.setAttribute("role", "list");
      group.setAttribute("aria-live", "polite");
      document.body.appendChild(group);
    }
    const li = document.createElement("li");
    li.className = `pf-${p}-c-alert-group__item`;
    const icon =
      variant === "danger"
        ? '<svg viewBox="0 0 512 512" width="16" height="16" fill="currentColor" aria-hidden="true"><path d="M256 8C119 8 8 119 8 256s111 248 248 248 248-111 248-248S393 8 256 8zm0 110a26 26 0 1 1 0 52 26 26 0 0 1 0-52zm34 260h-68a12 12 0 0 1 0-24h10V256h-10a12 12 0 0 1 0-24h46a12 12 0 0 1 12 12v110h10a12 12 0 0 1 0 24z"/></svg>'
        : '<svg viewBox="0 0 512 512" width="16" height="16" fill="currentColor" aria-hidden="true"><path d="M504 256c0 137-111 248-248 248S8 393 8 256 119 8 256 8s248 111 248 248zM227 387l184-184a16 16 0 0 0 0-23l-23-22a16 16 0 0 0-22 0L216 308l-70-70a16 16 0 0 0-22 0l-23 22a16 16 0 0 0 0 23l104 104a16 16 0 0 0 22 0z"/></svg>';
    li.innerHTML = `<div class="pf-${p}-c-alert pf-m-${variant}" role="status">
      <div class="pf-${p}-c-alert__icon">${icon}</div>
      <p class="pf-${p}-c-alert__title"><span class="pf-${p}-screen-reader">Thông báo:</span>${title}</p>
    </div>`;
    group.appendChild(li);
    setTimeout(() => li.remove(), 4200);
  }

  /* ---------- Modals with focus trap and Esc ---------- */
  let lastFocus = null;
  const openStack = [];

  function openModal(id, opener) {
    const backdrop = document.getElementById(id);
    if (!backdrop) return;
    lastFocus = opener || document.activeElement;
    backdrop.hidden = false;
    document.body.classList.add(`pf-${pf()}-c-backdrop__open`);
    openStack.push(backdrop);
    backdrop.dispatchEvent(new CustomEvent("lh:open", { detail: { opener } }));
    const box = backdrop.querySelector('[role="dialog"]');
    const auto = box.querySelector("[autofocus]") || box.querySelector(FOCUSABLE);
    setTimeout(() => (auto || box).focus(), 20);
  }

  function closeModal(backdrop, { force = false } = {}) {
    if (!backdrop || backdrop.hidden) return;
    if (!force && backdrop.dataset.confirmClose === "true") {
      if (!window.confirm(backdrop.dataset.confirmCloseText || "Đóng và bỏ thay đổi?")) return;
    }
    backdrop.hidden = true;
    openStack.splice(openStack.indexOf(backdrop), 1);
    if (!openStack.length) document.body.classList.remove(`pf-${pf()}-c-backdrop__open`);
    backdrop.dispatchEvent(new CustomEvent("lh:close"));
    if (lastFocus && document.contains(lastFocus)) lastFocus.focus();
  }

  document.addEventListener("click", (e) => {
    const opener = e.target.closest("[data-modal-open]");
    if (opener) {
      e.preventDefault();
      openModal(opener.dataset.modalOpen, opener);
      return;
    }
    const closer = e.target.closest("[data-modal-close]");
    if (closer) {
      closeModal(closer.closest(".lh-modal-backdrop"));
      return;
    }
    // click on the dimmed backdrop itself closes, like PF Modal onClose
    if (e.target.classList && e.target.classList.contains("lh-modal-backdrop")) closeModal(e.target);
  });

  document.addEventListener("keydown", (e) => {
    const top = openStack[openStack.length - 1];
    if (top) {
      if (e.key === "Escape") {
        e.preventDefault();
        closeModal(top);
        return;
      }
      if (e.key === "Tab") {
        const items = $$(FOCUSABLE, top.querySelector('[role="dialog"]')).filter(
          (el) => el.offsetParent !== null,
        );
        if (!items.length) return;
        const first = items[0];
        const last = items[items.length - 1];
        if (e.shiftKey && document.activeElement === first) {
          e.preventDefault();
          last.focus();
        } else if (!e.shiftKey && document.activeElement === last) {
          e.preventDefault();
          first.focus();
        }
      }
      return;
    }
    if (e.key === "Escape") closeMenus();
  });

  /* ---------- Menus (Dropdown / MenuToggle) ---------- */
  function closeMenus(except) {
    $$("[data-menu-toggle][aria-expanded='true']").forEach((t) => {
      if (t === except) return;
      t.setAttribute("aria-expanded", "false");
      t.classList.remove("pf-m-expanded");
      const m = document.getElementById(t.getAttribute("aria-controls"));
      if (m) m.hidden = true;
    });
  }
  document.addEventListener("click", (e) => {
    const t = e.target.closest("[data-menu-toggle]");
    if (t) {
      const open = t.getAttribute("aria-expanded") !== "true";
      closeMenus(t);
      t.setAttribute("aria-expanded", String(open));
      t.classList.toggle("pf-m-expanded", open);
      const m = document.getElementById(t.getAttribute("aria-controls"));
      if (m) {
        m.hidden = !open;
        if (open) {
          const first = m.querySelector("button, a");
          if (first) first.focus();
        }
      }
      return;
    }
    if (!e.target.closest("[data-menu]")) closeMenus();
    else if (e.target.closest("button, a")) closeMenus();
  });

  /* ---------- Tabs (role=tablist) ---------- */
  document.addEventListener("click", (e) => {
    const tab = e.target.closest('[role="tab"]');
    if (!tab) return;
    selectTab(tab);
  });
  document.addEventListener("keydown", (e) => {
    const tab = e.target.closest('[role="tab"]');
    if (!tab || !["ArrowLeft", "ArrowRight", "Home", "End"].includes(e.key)) return;
    const tabs = $$('[role="tab"]', tab.closest('[role="tablist"]'));
    let i = tabs.indexOf(tab);
    if (e.key === "ArrowRight") i = (i + 1) % tabs.length;
    if (e.key === "ArrowLeft") i = (i - 1 + tabs.length) % tabs.length;
    if (e.key === "Home") i = 0;
    if (e.key === "End") i = tabs.length - 1;
    e.preventDefault();
    selectTab(tabs[i]);
    tabs[i].focus();
  });
  function selectTab(tab) {
    const list = tab.closest('[role="tablist"]');
    $$('[role="tab"]', list).forEach((t) => {
      const on = t === tab;
      t.setAttribute("aria-selected", String(on));
      t.tabIndex = on ? 0 : -1;
      const item = t.closest("li");
      if (item) item.classList.toggle("pf-m-current", on);
      const panel = document.getElementById(t.getAttribute("aria-controls"));
      if (panel) panel.hidden = !on;
    });
  }

  /* ---------- Clipboard (ClipboardCopy) ---------- */
  document.addEventListener("click", async (e) => {
    const btn = e.target.closest("[data-copy-target]");
    if (!btn) return;
    const src = document.getElementById(btn.dataset.copyTarget);
    const value = src ? ("value" in src ? src.value : src.textContent.trim()) : "";
    let ok = true;
    try {
      await navigator.clipboard.writeText(value);
    } catch {
      // file:// or denied permission: fall back to a selection copy
      try {
        const ta = document.createElement("textarea");
        ta.value = value;
        ta.style.position = "fixed";
        ta.style.opacity = "0";
        document.body.appendChild(ta);
        ta.select();
        ok = document.execCommand("copy");
        ta.remove();
      } catch {
        ok = false;
      }
    }
    const label = btn.getAttribute("aria-label");
    btn.setAttribute("aria-label", ok ? "Đã sao chép" : "Không sao chép được");
    btn.classList.add("lh-copied");
    setTimeout(() => {
      btn.setAttribute("aria-label", label);
      btn.classList.remove("lh-copied");
    }, 1600);
    toast(ok ? "Đã sao chép vào bộ nhớ tạm" : "Trình duyệt chặn sao chép, hãy chọn và sao chép thủ công", ok ? "success" : "danger");
    document.dispatchEvent(new CustomEvent("lh:copied", { detail: { id: btn.dataset.copyTarget } }));
  });

  /* ---------- Mandatory reason (ReasonDialog) ---------- */
  function wireReason(textarea) {
    const min = Number(textarea.dataset.reasonMin || 1);
    const form = textarea.closest("[data-reason-scope]") || textarea.closest(".lh-modal-backdrop");
    const submit = $("[data-reason-submit]", form);
    const counter = $("[data-reason-counter]", form);
    const extra = () => {
      const groupSel = textarea.dataset.reasonRequireOne;
      if (!groupSel) return true;
      return $$(groupSel, form).some((c) => c.checked);
    };
    const update = () => {
      const len = textarea.value.trim().length;
      if (counter) counter.textContent = `${len}/${textarea.maxLength > 0 ? textarea.maxLength : "∞"} ký tự, tối thiểu ${min}`;
      const ok = len >= min && extra();
      if (submit) {
        submit.disabled = !ok;
        submit.setAttribute("aria-disabled", String(!ok));
        submit.classList.toggle("pf-m-disabled", !ok);
      }
    };
    textarea.addEventListener("input", update);
    form.addEventListener("change", update);
    form.addEventListener("lh:reset-reason", () => {
      textarea.value = "";
      update();
    });
    update();
  }

  /* ---------- Tree table (Table isTreeTable) ---------- */
  function treeRows(table) {
    return $$("tbody > tr[aria-level]", table);
  }
  function setExpanded(row, expanded, table) {
    if (row.getAttribute("aria-expanded") === null) return;
    row.setAttribute("aria-expanded", String(expanded));
    row.classList.toggle("pf-m-expanded", expanded);
    const btn = row.querySelector(".lh-tree-toggle");
    if (btn) {
      btn.setAttribute("aria-expanded", String(expanded));
      btn.classList.toggle("pf-m-expanded", expanded);
    }
    syncTree(table);
  }
  function syncTree(table) {
    // a row is visible when every ancestor is expanded
    const stack = [];
    treeRows(table).forEach((row) => {
      const level = Number(row.getAttribute("aria-level"));
      while (stack.length && stack[stack.length - 1].level >= level) stack.pop();
      const visible = stack.every((a) => a.expanded) && !row.dataset.filteredOut;
      row.hidden = !visible;
      stack.push({ level, expanded: row.getAttribute("aria-expanded") === "true" });
    });
  }
  document.addEventListener("click", (e) => {
    const btn = e.target.closest(".lh-tree-toggle");
    if (btn) {
      const row = btn.closest("tr");
      setExpanded(row, row.getAttribute("aria-expanded") !== "true", row.closest("table"));
      return;
    }
    const all = e.target.closest("[data-tree-all]");
    if (all) {
      const table = document.getElementById(all.dataset.treeTarget);
      const open = all.dataset.treeAll === "expand";
      treeRows(table).forEach((r) => {
        if (r.getAttribute("aria-expanded") !== null) {
          r.setAttribute("aria-expanded", String(open));
          r.classList.toggle("pf-m-expanded", open);
          const b = r.querySelector(".lh-tree-toggle");
          if (b) {
            b.setAttribute("aria-expanded", String(open));
            b.classList.toggle("pf-m-expanded", open);
          }
        }
      });
      syncTree(table);
      toast(open ? "Đã mở rộng toàn bộ cây" : "Đã thu gọn toàn bộ cây", "info");
    }
  });
  // keyboard on tree rows: Right expands, Left collapses (treegrid pattern)
  document.addEventListener("keydown", (e) => {
    const btn = e.target.closest(".lh-tree-toggle");
    if (!btn || !["ArrowRight", "ArrowLeft"].includes(e.key)) return;
    const row = btn.closest("tr");
    setExpanded(row, e.key === "ArrowRight", row.closest("table"));
    e.preventDefault();
  });

  /* ---------- Toolbar search and filters (KeycloakDataTable) ---------- */
  function wireFilters(toolbar) {
    const table = document.getElementById(toolbar.dataset.filterTable);
    const empty = document.getElementById(toolbar.dataset.filterEmpty);
    const count = $("[data-filter-count]", toolbar.closest("section, .lh-card-scope") || document);
    const controls = $$("[data-filter]", toolbar);
    const chips = $("[data-filter-chips]", toolbar);
    const isTree = table.classList.contains("lh-tree-table");
    const apply = () => {
      const q = (($('[data-filter="q"]', toolbar) || {}).value || "").trim().toLowerCase();
      const sel = {};
      controls.forEach((c) => {
        if (c.dataset.filter !== "q" && c.value) sel[c.dataset.filter] = c.value;
      });
      let shown = 0;
      const rows = $$("tbody > tr", table).filter((r) => !r.classList.contains("lh-empty-row"));
      rows.forEach((r) => {
        const text = r.textContent.toLowerCase();
        let ok = q.length < 2 || text.includes(q);
        Object.entries(sel).forEach(([k, v]) => {
          const vals = (r.dataset[k] || "").split(" ");
          if (!vals.includes(v)) ok = false;
        });
        if (ok) shown++;
        if (isTree) {
          if (ok) delete r.dataset.filteredOut;
          else r.dataset.filteredOut = "1";
        } else r.hidden = !ok;
      });
      if (isTree) {
        // keep ancestors of matching rows visible and expanded when a filter is active
        const active = q.length >= 2 || Object.keys(sel).length;
        if (active) {
          const stack = [];
          rows.forEach((r) => {
            const lvl = Number(r.getAttribute("aria-level"));
            while (stack.length && Number(stack[stack.length - 1].getAttribute("aria-level")) >= lvl) stack.pop();
            if (!r.dataset.filteredOut) stack.forEach((a) => {
              delete a.dataset.filteredOut;
              a.setAttribute("aria-expanded", "true");
              a.classList.add("pf-m-expanded");
              const b = a.querySelector(".lh-tree-toggle");
              if (b) {
                b.setAttribute("aria-expanded", "true");
                b.classList.add("pf-m-expanded");
              }
            });
            stack.push(r);
          });
        }
        syncTree(table);
      }
      if (empty) empty.hidden = shown > 0;
      if (count) count.textContent = String(shown);
      if (chips) {
        chips.innerHTML = "";
        controls.forEach((c) => {
          if (c.dataset.filter === "q" || !c.value) return;
          const label = c.options ? c.options[c.selectedIndex].text : c.value;
          const chip = document.createElement("button");
          chip.type = "button";
          chip.className = `pf-${pf()}-c-label pf-m-outline lh-filter-chip`;
          chip.innerHTML = `<span class="pf-${pf()}-c-label__content">${label} <span aria-hidden="true">×</span></span>`;
          chip.setAttribute("aria-label", `Bỏ lọc ${label}`);
          chip.addEventListener("click", () => {
            c.value = "";
            apply();
          });
          chips.appendChild(chip);
        });
      }
    };
    controls.forEach((c) => c.addEventListener(c.tagName === "SELECT" ? "change" : "input", apply));
    const clear = $("[data-filter-clear]", toolbar);
    if (clear)
      clear.addEventListener("click", () => {
        controls.forEach((c) => (c.value = ""));
        apply();
      });
    // delegated, so stat cards that a page re-renders keep working
    document.addEventListener("click", (e) => {
      const card = e.target.closest("[data-filter-set]");
      if (!card || card.dataset.filterSetTable !== toolbar.dataset.filterTable) return;
      const [k, v] = card.dataset.filterSet.split("=");
      const c = $(`[data-filter="${k}"]`, toolbar);
      if (c) c.value = c.value === v ? "" : v;
      $$("[data-filter-set]").forEach((o) => o.classList.toggle("pf-m-selected", o === card && c && c.value === v));
      apply();
      table.scrollIntoView({ behavior: "smooth", block: "start" });
    });
    apply();
  }

  /* ---------- Row selection (Table select) ---------- */
  document.addEventListener("change", (e) => {
    const all = e.target.closest("[data-select-all]");
    if (all) {
      const table = document.getElementById(all.dataset.selectAll);
      $$("tbody input[type=checkbox][data-row-select]", table).forEach((c) => {
        if (!c.closest("tr").hidden) c.checked = all.checked;
      });
    }
    const any = e.target.closest("[data-row-select], [data-select-all]");
    if (any) {
      const table = any.closest("table") || document.getElementById(any.dataset.selectAll);
      const n = $$("tbody input[data-row-select]:checked", table).length;
      const out = document.querySelector(`[data-selected-count="${table.id}"]`);
      if (out) out.textContent = n ? `Đã chọn ${n}` : "";
    }
  });

  /* ---------- Sidebar toggle (Page isManagedSidebar) ---------- */
  document.addEventListener("click", (e) => {
    const t = e.target.closest("[data-sidebar-toggle]");
    if (!t) return;
    const sb = $(".lh-sidebar");
    const open = !sb.classList.contains("pf-m-expanded");
    sb.classList.toggle("pf-m-expanded", open);
    sb.classList.toggle("pf-m-collapsed", !open);
    t.setAttribute("aria-expanded", String(open));
  });
  function initSidebar() {
    const sb = $(".lh-sidebar");
    const t = $("[data-sidebar-toggle]");
    if (!sb || !t) return;
    const mq = window.matchMedia("(min-width: 1200px)");
    const sync = () => {
      sb.classList.toggle("pf-m-expanded", mq.matches);
      sb.classList.toggle("pf-m-collapsed", !mq.matches);
      t.setAttribute("aria-expanded", String(mq.matches));
    };
    mq.addEventListener("change", sync);
    sync();
  }

  /* ---------- Password visibility (login passwordVisibility.js) ---------- */
  document.addEventListener("click", (e) => {
    const btn = e.target.closest("[data-password-toggle]");
    if (!btn) return;
    const input = document.getElementById(btn.getAttribute("aria-controls"));
    const show = input.type === "password";
    input.type = show ? "text" : "password";
    btn.setAttribute("aria-label", show ? btn.dataset.labelHide : btn.dataset.labelShow);
    btn.setAttribute("aria-pressed", String(show));
    btn.classList.toggle("lh-pw-shown", show);
  });

  /* ---------- Prototype state by hash (screens with several states) ---------- */
  function applyState() {
    const hash = decodeURIComponent(location.hash.replace(/^#/, ""));
    openStack.slice().forEach((m) => closeModal(m, { force: true }));
    const states = $$("[data-state]:not(tr)"); // table rows use data-state as a filter key
    if (states.length) {
      const known = states.map((s) => s.dataset.state);
      const target = known.includes(hash) ? hash : states[0].dataset.state;
      states.forEach((s) => (s.hidden = s.dataset.state !== target));
      document.dispatchEvent(new CustomEvent("lh:state", { detail: { state: target } }));
    }
    if (hash.startsWith("modal-")) {
      const id = hash.slice(6);
      if (document.getElementById(id)) openModal(id);
    }
  }

  window.addEventListener("hashchange", applyState);
  window.addEventListener("message", (e) => {
    if (e.data && e.data.lhState !== undefined) {
      if (location.hash !== "#" + e.data.lhState) location.hash = e.data.lhState;
      else applyState();
    }
  });

  document.addEventListener("DOMContentLoaded", () => {
    $$("textarea[data-reason-min]").forEach(wireReason);
    $$("[data-filter-table]").forEach(wireFilters);
    $$("table.lh-tree-table").forEach(syncTree);
    initSidebar();
    applyState();
  });

  window.LH = { openModal, closeModal, toast, $, $$, syncTree };
})();
