(function () {
  const STORAGE_KEYS = {
    CATALOG: "stoma_web_catalog_v2",
    CART: "stoma_web_cart_v1",
    PROFILE: "stoma_web_profile_v1",
    HISTORY: "stoma_web_history_v1",
    LEGACY_CUSTOM_PRODUCTS: "stoma_web_custom_products_v1"
  };

  function loadJson(key, fallback) {
    try {
      const raw = localStorage.getItem(key);
      return raw ? JSON.parse(raw) : fallback;
    } catch {
      return fallback;
    }
  }

  function saveJson(key, value) {
    try {
      localStorage.setItem(key, JSON.stringify(value));
    } catch {
      // Ignore storage quota errors
    }
  }

  function sanitizeProduct(raw, fallbackIdx = 0) {
    if (!raw || typeof raw !== "object") return null;
    const name = String(raw.name ?? "").trim();
    if (!name) return null;
    return {
      id: String(raw.id || `custom_${Date.now()}_${fallbackIdx}`),
      category: String(raw.category || "Autres & Compresses").trim() || "Autres & Compresses",
      name,
      detail: String(raw.detail ?? "").trim() || "Boîte",
      ref: String(raw.ref ?? "").trim() || "---",
      gtin: String(raw.gtin ?? "").trim() || "---"
    };
  }

  function cloneDefaultCatalog() {
    const base = Array.isArray(window.STOMA_PRODUCTS) ? window.STOMA_PRODUCTS : [];
    return base.map((p, idx) => sanitizeProduct(p, idx)).filter(Boolean);
  }

  function initCatalog() {
    const stored = loadJson(STORAGE_KEYS.CATALOG, null);
    let list;
    let changed = false;

    if (Array.isArray(stored)) {
      list = stored.map((p, idx) => sanitizeProduct(p, idx)).filter(Boolean);
    } else {
      list = cloneDefaultCatalog();
      changed = true;
    }

    const legacyCustom = loadJson(STORAGE_KEYS.LEGACY_CUSTOM_PRODUCTS, null);
    if (Array.isArray(legacyCustom) && legacyCustom.length > 0) {
      const existingIds = new Set(list.map((p) => p.id));
      legacyCustom.forEach((raw, idx) => {
        const clean = sanitizeProduct(raw, idx);
        if (clean && !existingIds.has(clean.id)) {
          list.push(clean);
          existingIds.add(clean.id);
          changed = true;
        }
      });
      try {
        localStorage.removeItem(STORAGE_KEYS.LEGACY_CUSTOM_PRODUCTS);
      } catch {
        // Ignore
      }
    }

    if (changed) {
      saveJson(STORAGE_KEYS.CATALOG, list);
    }
    return list;
  }

  let catalog = initCatalog();
  let orderHistory = loadJson(STORAGE_KEYS.HISTORY, []);
  let profile = loadJson(STORAGE_KEYS.PROFILE, {
    patientName: "",
    pharmacyName: "",
    pharmacyEmail: "",
    notes: ""
  });

  if (!Array.isArray(orderHistory)) orderHistory = [];
  if (!profile || typeof profile !== "object") {
    profile = { patientName: "", pharmacyName: "", pharmacyEmail: "", notes: "" };
  }

  const quantities = {};
  const savedCart = loadJson(STORAGE_KEYS.CART, {});
  if (savedCart && typeof savedCart === "object") {
    const validIds = new Set(catalog.map((p) => p.id));
    Object.entries(savedCart).forEach(([id, qty]) => {
      const clean = Math.max(0, Math.min(999, parseInt(qty, 10) || 0));
      if (clean > 0 && validIds.has(id)) {
        quantities[id] = clean;
      }
    });
  }

  const collapsedCategories = new Set();
  let mobileView = "catalog";
  let cfgSearchQuery = "";

  // Main DOM References
  const elAppShell = document.getElementById("appShell");
  const elCatalog = document.getElementById("catalogContainer");
  const elPatientName = document.getElementById("patientName");
  const elNotes = document.getElementById("orderNotes");
  const elCartList = document.getElementById("cartList");
  const elCartStats = document.getElementById("cartStats");
  const elBtnClearCart = document.getElementById("btnClearCart");
  const elMobileStats = document.getElementById("mobileCartStats");
  const elBtnMobileToggleView = document.getElementById("btnMobileToggleView");
  const elMobileToggleLabel = document.getElementById("mobileToggleLabel");
  const elHistoryList = document.getElementById("historyList");
  const elToast = document.getElementById("toast");

  // Config Modal DOM References
  const elConfigModal = document.getElementById("configModal");
  const elConfigTabs = document.querySelectorAll(".config-tab");
  const elConfigPanels = document.querySelectorAll(".config-tab-panel");
  const elConfigProdForm = document.getElementById("configProdForm");
  const elCfgFormTitle = document.getElementById("cfgFormTitle");
  const elCfgProdId = document.getElementById("cfgProdId");
  const elCfgProdCategory = document.getElementById("cfgProdCategory");
  const elCfgProdName = document.getElementById("cfgProdName");
  const elCfgProdDetail = document.getElementById("cfgProdDetail");
  const elCfgProdRef = document.getElementById("cfgProdRef");
  const elCfgProdGtin = document.getElementById("cfgProdGtin");
  const elBtnCfgSaveProd = document.getElementById("btnCfgSaveProd");
  const elBtnCfgCancelEdit = document.getElementById("btnCfgCancelEdit");
  const elCfgSearchInput = document.getElementById("cfgSearchInput");
  const elCfgProductList = document.getElementById("cfgProductList");
  const elCfgPatientName = document.getElementById("cfgPatientName");
  const elCfgPharmacyName = document.getElementById("cfgPharmacyName");
  const elCfgPharmacyEmail = document.getElementById("cfgPharmacyEmail");
  const elCfgOrderNotes = document.getElementById("cfgOrderNotes");
  const elCfgImportFile = document.getElementById("cfgImportFile");

  function showToast(message) {
    if (!elToast) return;
    elToast.textContent = message;
    elToast.classList.add("show");
    clearTimeout(showToast._timer);
    showToast._timer = setTimeout(() => elToast.classList.remove("show"), 2500);
  }

  function copyToClipboard(text) {
    if (navigator.clipboard && typeof navigator.clipboard.writeText === "function") {
      return navigator.clipboard.writeText(text).catch(() => fallbackCopy(text));
    }
    return fallbackCopy(text);
  }

  function fallbackCopy(text) {
    return new Promise((resolve, reject) => {
      try {
        const ta = document.createElement("textarea");
        ta.value = text;
        ta.setAttribute("readonly", "");
        ta.style.position = "fixed";
        ta.style.opacity = "0";
        document.body.appendChild(ta);
        ta.select();
        const ok = document.execCommand("copy");
        ta.remove();
        if (ok) resolve();
        else reject(new Error("Copy failed"));
      } catch (err) {
        reject(err);
      }
    });
  }

  function saveCatalog() {
    saveJson(STORAGE_KEYS.CATALOG, catalog);
  }

  function saveCart() {
    saveJson(STORAGE_KEYS.CART, quantities);
  }

  function getSelectedItems() {
    return catalog
      .filter((p) => (quantities[p.id] || 0) > 0)
      .map((p) => ({ ...p, quantity: quantities[p.id] }));
  }

  function escapeHtml(text) {
    return String(text ?? "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function getPatientName() {
    return (elPatientName ? elPatientName.value : profile.patientName || "").trim();
  }

  function getPharmacyName() {
    return (profile.pharmacyName || "").trim();
  }

  function getPharmacyEmail() {
    return (profile.pharmacyEmail || "").trim();
  }

  function getOrderNotes() {
    return (elNotes ? elNotes.value : profile.notes || "").trim();
  }

  function syncProfileInputs() {
    if (elPatientName) elPatientName.value = profile.patientName || "";
    if (elNotes) elNotes.value = profile.notes || "";
  }

  function syncConfigProfileInputs() {
    if (elCfgPatientName) elCfgPatientName.value = profile.patientName || "";
    if (elCfgPharmacyName) elCfgPharmacyName.value = profile.pharmacyName || "";
    if (elCfgPharmacyEmail) elCfgPharmacyEmail.value = profile.pharmacyEmail || "";
    if (elCfgOrderNotes) elCfgOrderNotes.value = profile.notes || "";
  }

  function persistProfile() {
    profile = {
      patientName: elPatientName ? elPatientName.value : (profile.patientName || ""),
      pharmacyName: profile.pharmacyName || "",
      pharmacyEmail: profile.pharmacyEmail || "",
      notes: elNotes ? elNotes.value : (profile.notes || "")
    };
    saveJson(STORAGE_KEYS.PROFILE, profile);
  }

  function setQuantity(productId, nextQty) {
    const clean = Math.max(0, Math.min(999, parseInt(nextQty, 10) || 0));
    if (clean === 0) {
      delete quantities[productId];
    } else {
      quantities[productId] = clean;
    }
    saveCart();
    renderAll();
  }

  function setMobileView(view) {
    mobileView = view === "cart" ? "cart" : "catalog";
    if (elAppShell) {
      elAppShell.dataset.mobileView = mobileView;
    }
    if (elBtnMobileToggleView) {
      elBtnMobileToggleView.classList.toggle("active-cart", mobileView === "cart");
    }
    if (elMobileToggleLabel) {
      elMobileToggleLabel.textContent = mobileView === "cart" ? "← Retour au catalogue" : "Voir le panier ▸";
    }
    window.scrollTo({ top: 0, behavior: "instant" });
  }

  function renderCatalog() {
    if (!elCatalog) return;

    if (catalog.length === 0) {
      elCatalog.innerHTML = `
        <div class="card-box" style="text-align:center; padding:34px;">
          <p style="margin:0 0 12px; font-weight:700; color:var(--navy);">Catalogue vide</p>
          <button type="button" class="btn btn-primary" id="btnOpenConfigFromEmpty">Ouvrir la configuration</button>
        </div>
      `;
      document.getElementById("btnOpenConfigFromEmpty")?.addEventListener("click", () => openConfigModal("catalog"));
      return;
    }

    const baseCats = Array.isArray(window.STOMA_CATEGORIES) ? window.STOMA_CATEGORIES : [];
    const catMetaMap = new Map(baseCats.map((c) => [c.id, c]));
    const grouped = new Map();

    baseCats.forEach((c) => grouped.set(c.id, []));
    catalog.forEach((p) => {
      if (!grouped.has(p.category)) grouped.set(p.category, []);
      grouped.get(p.category).push(p);
    });

    const chevronSvg = `
      <svg class="category-chevron" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <polyline points="6 9 12 15 18 9" />
      </svg>
    `;

    let html = "";
    grouped.forEach((items, catName) => {
      if (items.length === 0) return;
      const meta = catMetaMap.get(catName) || {
        title: catName,
        image: "assets/cat-accessories.jpg"
      };
      const isOpen = !collapsedCategories.has(catName);

      html += `
        <details class="category-section" data-section="${escapeHtml(catName)}" ${isOpen ? "open" : ""}>
          <summary class="category-header">
            <div class="category-header-left">
              <img src="${escapeHtml(meta.image)}" alt="" />
              <h2>${escapeHtml(meta.title)}</h2>
            </div>
            ${chevronSvg}
          </summary>
          <div class="product-grid">
      `;

      items.forEach((p) => {
        const qty = quantities[p.id] || 0;
        const isSelected = qty > 0;
        html += `
          <article class="product-card ${isSelected ? "selected" : ""}">
            <div class="product-main">
              <h3 class="product-name">${escapeHtml(p.name)}</h3>
              <div class="product-meta-row">
                <span class="ref-badge">Réf. ${escapeHtml(p.ref || "---")}</span>
                <span class="product-detail">${escapeHtml(p.detail)}</span>
                ${p.gtin && p.gtin !== "---" ? `<button type="button" class="copy-gtin-btn" data-gtin="${escapeHtml(p.gtin)}" title="Copier le code GTIN">GTIN ${escapeHtml(p.gtin)}</button>` : ""}
              </div>
            </div>
            <div class="product-controls">
              <div class="qty-stepper">
                <button type="button" data-dec="${escapeHtml(p.id)}" aria-label="Diminuer la quantité">−</button>
                <input type="number" min="0" max="999" value="${qty}" data-input="${escapeHtml(p.id)}" aria-label="Quantité pour ${escapeHtml(p.name)}" />
                <button type="button" data-inc="${escapeHtml(p.id)}" aria-label="Augmenter la quantité">+</button>
              </div>
            </div>
          </article>
        `;
      });

      html += `</div></details>`;
    });

    elCatalog.innerHTML = html;

    elCatalog.querySelectorAll("details.category-section").forEach((det) => {
      det.addEventListener("toggle", () => {
        const sec = det.dataset.section;
        if (!sec) return;
        if (det.open) collapsedCategories.delete(sec);
        else collapsedCategories.add(sec);
      });
    });

    elCatalog.querySelectorAll("[data-inc]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const id = btn.dataset.inc;
        setQuantity(id, (quantities[id] || 0) + 1);
      });
    });
    elCatalog.querySelectorAll("[data-dec]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const id = btn.dataset.dec;
        setQuantity(id, Math.max(0, (quantities[id] || 0) - 1));
      });
    });
    elCatalog.querySelectorAll("[data-input]").forEach((inp) => {
      inp.addEventListener("change", () => setQuantity(inp.dataset.input, inp.value));
    });
    elCatalog.querySelectorAll("[data-gtin]").forEach((btn) => {
      btn.addEventListener("click", () => {
        copyToClipboard(btn.dataset.gtin).then(
          () => showToast(`GTIN ${btn.dataset.gtin} copié ✓`),
          () => showToast("Impossible de copier")
        );
      });
    });
  }

  function renderCart() {
    const selected = getSelectedItems();
    const totalBoxes = selected.reduce((s, x) => s + x.quantity, 0);

    if (elCartStats) {
      if (totalBoxes > 0) {
        elCartStats.textContent = `${totalBoxes} boîte${totalBoxes > 1 ? "s" : ""}`;
        elCartStats.classList.remove("is-empty");
      } else {
        elCartStats.textContent = "Vide";
        elCartStats.classList.add("is-empty");
      }
    }

    if (elBtnClearCart) {
      elBtnClearCart.classList.toggle("is-hidden", selected.length === 0);
    }

    if (elMobileStats) {
      elMobileStats.textContent = totalBoxes > 0
        ? `${totalBoxes} boîte${totalBoxes > 1 ? "s" : ""} · ${selected.length} article${selected.length > 1 ? "s" : ""}`
        : "Panier vide";
    }

    if (!elCartList) return;

    if (selected.length === 0) {
      elCartList.innerHTML = `<div class="cart-empty">Sélectionnez vos articles avec +</div>`;
      return;
    }

    elCartList.innerHTML = selected
      .map(
        (item) => `
      <div class="cart-item">
        <div class="cart-item-info">
          <strong>${escapeHtml(item.name)}</strong>
          <span>Réf. ${escapeHtml(item.ref)} · GTIN ${escapeHtml(item.gtin)}</span>
        </div>
        <div class="qty-stepper" style="flex-shrink:0;">
          <button type="button" data-cart-dec="${escapeHtml(item.id)}" aria-label="Diminuer">−</button>
          <input type="number" min="0" max="999" value="${item.quantity}" data-cart-inp="${escapeHtml(item.id)}" aria-label="Quantité" />
          <button type="button" data-cart-inc="${escapeHtml(item.id)}" aria-label="Augmenter">+</button>
        </div>
      </div>
    `
      )
      .join("");

    elCartList.querySelectorAll("[data-cart-inc]").forEach((btn) => {
      btn.addEventListener("click", () => setQuantity(btn.dataset.cartInc, (quantities[btn.dataset.cartInc] || 0) + 1));
    });
    elCartList.querySelectorAll("[data-cart-dec]").forEach((btn) => {
      btn.addEventListener("click", () => setQuantity(btn.dataset.cartDec, Math.max(0, (quantities[btn.dataset.cartDec] || 0) - 1)));
    });
    elCartList.querySelectorAll("[data-cart-inp]").forEach((inp) => {
      inp.addEventListener("change", () => setQuantity(inp.dataset.cartInp, inp.value));
    });
  }

  function renderHistory() {
    if (!elHistoryList) return;
    if (!orderHistory || orderHistory.length === 0) {
      elHistoryList.innerHTML = `<p style="margin:0; font-size:13px; color:var(--ink-muted);">Aucune commande enregistrée.</p>`;
      return;
    }

    elHistoryList.innerHTML = orderHistory
      .slice(0, 8)
      .map((entry) => {
        const d = new Date(entry.timestamp).toLocaleDateString("fr-FR", {
          day: "2-digit",
          month: "2-digit",
          year: "numeric",
          hour: "2-digit",
          minute: "2-digit"
        });
        const itemsPreview = entry.items.map((i) => `${i.quantity}× ${i.name}`).join(" · ");
        return `
          <div class="history-item">
            <div class="history-head">
              <span>${escapeHtml(d)}</span>
              <span>${entry.totalBoxes} boîte${entry.totalBoxes > 1 ? "s" : ""}</span>
            </div>
            <div class="history-meta">${escapeHtml(itemsPreview)}</div>
            <div class="history-actions">
              <button type="button" class="btn btn-outline btn-sm" data-reorder="${escapeHtml(entry.id)}">↻ Recommander</button>
              <button type="button" class="btn btn-primary btn-sm" data-repdf="${escapeHtml(entry.id)}">PDF</button>
              <button type="button" class="btn btn-danger-soft btn-sm" data-delhist="${escapeHtml(entry.id)}" aria-label="Supprimer">✕</button>
            </div>
          </div>
        `;
      })
      .join("");

    elHistoryList.querySelectorAll("[data-reorder]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const entry = orderHistory.find((e) => e.id === btn.dataset.reorder);
        if (!entry) return;
        Object.keys(quantities).forEach((k) => delete quantities[k]);
        const existingIds = new Set(catalog.map((p) => p.id));
        let restoredCatalog = false;
        entry.items.forEach((it) => {
          if (!existingIds.has(it.id)) {
            const restored = sanitizeProduct({
              id: it.id,
              ref: it.ref,
              name: it.name,
              detail: it.detail,
              gtin: it.gtin,
              category: it.category || "Autres & Compresses"
            });
            if (restored) {
              catalog.push(restored);
              existingIds.add(restored.id);
              restoredCatalog = true;
            }
          }
          quantities[it.id] = it.quantity;
        });
        if (restoredCatalog) saveCatalog();
        saveCart();
        renderAll();
        showToast("Commande rechargée ✓");
      });
    });

    elHistoryList.querySelectorAll("[data-repdf]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const entry = orderHistory.find((e) => e.id === btn.dataset.repdf);
        if (!entry) return;
        downloadOrderPdf(entry.patientName, entry.pharmacyName, entry.notes, entry.items);
      });
    });

    elHistoryList.querySelectorAll("[data-delhist]").forEach((btn) => {
      btn.addEventListener("click", () => {
        orderHistory = orderHistory.filter((e) => e.id !== btn.dataset.delhist);
        saveJson(STORAGE_KEYS.HISTORY, orderHistory);
        renderHistory();
      });
    });
  }

  function recordOrderInHistory(items) {
    const entry = {
      id: "ord_" + Date.now(),
      timestamp: Date.now(),
      patientName: getPatientName(),
      pharmacyName: getPharmacyName(),
      notes: getOrderNotes(),
      totalBoxes: items.reduce((s, i) => s + i.quantity, 0),
      items: items.map((i) => ({
        id: i.id,
        ref: i.ref,
        name: i.name,
        detail: i.detail,
        gtin: i.gtin,
        category: i.category,
        quantity: i.quantity
      }))
    };
    orderHistory = [entry, ...orderHistory].slice(0, 30);
    saveJson(STORAGE_KEYS.HISTORY, orderHistory);
    renderHistory();
  }

  function buildPlainTextOrder(items) {
    const today = new Date().toLocaleDateString("fr-FR");
    const patient = (getPatientName() || "Non renseigné").toUpperCase();
    const pharmacy = getPharmacyName();
    const notes = getOrderNotes();
    const totalBoxes = items.reduce((s, i) => s + i.quantity, 0);

    const lines = [
      "BON DE COMMANDE PHARMACIE — MATÉRIEL DE STOMATHÉRAPIE",
      `Date : ${today}`,
      `Patient(e) : ${patient}`,
      pharmacy ? `Pharmacie : ${pharmacy}` : null,
      "",
      `Articles commandés (${items.length}) :`,
      ...items.map(
        (i) => `- [Réf. ${i.ref}] ${i.name} (${i.detail}) | GTIN/CIP : ${i.gtin} × ${i.quantity}`
      ),
      "",
      `Total : ${totalBoxes} boîte(s) / unité(s)`,
      notes ? `\nConsignes : ${notes}` : null,
      "",
      "Document généré via openScale Santé"
    ].filter((x) => x !== null);

    return lines.join("\n");
  }

  function downloadOrderPdf(patientName, pharmacyInfo, notes, items) {
    const blob = window.StomaPdfGenerator.generatePharmacyOrderPdf({
      patientName,
      pharmacyInfo,
      periodLabel: "Commande Pharmacie",
      notes,
      items
    });
    const safeName = (patientName || "patient")
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .replace(/[^a-zA-Z0-9]+/g, "_")
      .replace(/^_|_$/g, "") || "patient";
    const dateSlug = new Date().toISOString().slice(0, 10);
    const filename = `bon_commande_stomie_${safeName}_${dateSlug}.pdf`;

    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 4000);
  }

  function handleDownloadPdf() {
    const items = getSelectedItems();
    if (items.length === 0) {
      showToast("Ajoutez au moins un article au panier");
      return;
    }
    persistProfile();
    recordOrderInHistory(items);
    downloadOrderPdf(getPatientName(), getPharmacyName(), getOrderNotes(), items);
    showToast("PDF Pharmacie téléchargé ✓");
  }

  function handlePrintView() {
    const items = getSelectedItems();
    if (items.length === 0) {
      showToast("Ajoutez au moins un article avant d'imprimer");
      return;
    }
    persistProfile();
    recordOrderInHistory(items);

    const today = new Date().toLocaleDateString("fr-FR");
    const patient = (getPatientName() || "Non renseigné").toUpperCase();
    const pharmacy = getPharmacyName();
    const notes = getOrderNotes();
    const totalBoxes = items.reduce((s, i) => s + i.quantity, 0);

    const printSheet = document.getElementById("printSheet");
    if (!printSheet) return;
    printSheet.innerHTML = `
      <div class="print-header">
        <div style="font-size:16pt; font-weight:800;">BON DE COMMANDE PHARMACIE</div>
        <div style="font-size:9.5pt; opacity:0.9;">Matériel de Stomathérapie</div>
      </div>
      <div style="background:#f3f7fa; border:1px solid #d4e2ec; border-radius:8px; padding:10px 14px; margin-bottom:14px;">
        <div><strong>Patient(e) :</strong> ${escapeHtml(patient)}</div>
        <div style="margin-top:4px;"><strong>Date :</strong> ${escapeHtml(today)} &nbsp;|&nbsp; <strong>Prescription :</strong> Ordonnance en cours</div>
        ${pharmacy ? `<div style="margin-top:4px;"><strong>Pharmacie :</strong> ${escapeHtml(pharmacy)}</div>` : ""}
      </div>
      <table class="print-table">
        <thead>
          <tr>
            <th>Réf.</th>
            <th>Désignation &amp; Conditionnement</th>
            <th>Code GTIN / CIP</th>
            <th style="text-align:center;">Qté</th>
          </tr>
        </thead>
        <tbody>
          ${items
            .map(
              (i) => `
            <tr>
              <td><strong>${escapeHtml(i.ref)}</strong></td>
              <td><strong>${escapeHtml(i.name)}</strong><br/><span style="color:#007d89; font-size:8.5pt;">${escapeHtml(i.detail)}</span></td>
              <td style="font-family:monospace;">${escapeHtml(i.gtin)}</td>
              <td style="text-align:center; font-weight:800;">${i.quantity}</td>
            </tr>
          `
            )
            .join("")}
        </tbody>
      </table>
      <div style="margin-top:12px; text-align:right; font-weight:800; font-size:11pt; color:#00365b;">
        Total : ${totalBoxes} boîte(s) / unité(s)
      </div>
      ${notes ? `<div style="margin-top:12px; padding:10px; background:#f7f9fb; border:1px solid #dce4ec;"><strong>Consignes :</strong> ${escapeHtml(notes)}</div>` : ""}
      <div style="margin-top:24px; margin-left:auto; width:240px; height:70px; border:1px solid #c5d4e0; padding:8px; font-size:8.5pt; color:#66788a;">
        Date &amp; Signature / Visa Pharmacie :
      </div>
    `;
    window.print();
  }

  function handleCopyText() {
    const items = getSelectedItems();
    if (items.length === 0) {
      showToast("Ajoutez au moins un article");
      return;
    }
    persistProfile();
    const summary = buildPlainTextOrder(items);
    copyToClipboard(summary).then(
      () => showToast("Texte copié pour SMS / WhatsApp ✓"),
      () => showToast("Impossible de copier")
    );
  }

  function handleSendEmail() {
    const items = getSelectedItems();
    if (items.length === 0) {
      showToast("Ajoutez au moins un article");
      return;
    }
    persistProfile();
    recordOrderInHistory(items);
    const today = new Date().toLocaleDateString("fr-FR");
    const patient = getPatientName() || "Patient";
    const to = encodeURIComponent(getPharmacyEmail());
    const subject = encodeURIComponent(`Commande Matériel de Stomie - ${patient} (${today})`);
    const body = encodeURIComponent(buildPlainTextOrder(items));
    window.location.href = `mailto:${to}?subject=${subject}&body=${body}`;
  }

  // =========================================================================
  // CONFIGURATION MODAL (ADD / EDIT / DELETE ANY ITEM + DEFAULTS + JSON)
  // =========================================================================
  function switchConfigTab(tabName) {
    elConfigTabs.forEach((btn) => {
      const isActive = btn.dataset.configTab === tabName;
      btn.classList.toggle("active", isActive);
      btn.setAttribute("aria-selected", isActive ? "true" : "false");
    });
    elConfigPanels.forEach((panel) => {
      panel.classList.toggle("active", panel.dataset.configPanel === tabName);
    });
  }

  function ensureCategoryOption(categoryName) {
    if (!elCfgProdCategory || !categoryName) return;
    const exists = Array.from(elCfgProdCategory.options).some((opt) => opt.value === categoryName);
    if (!exists) {
      const opt = document.createElement("option");
      opt.value = categoryName;
      opt.textContent = categoryName;
      elCfgProdCategory.appendChild(opt);
    }
  }

  function resetConfigProdForm() {
    if (!elConfigProdForm) return;
    elConfigProdForm.reset();
    if (elCfgProdId) elCfgProdId.value = "";
    if (elCfgFormTitle) elCfgFormTitle.textContent = "Ajouter un produit";
    if (elBtnCfgSaveProd) elBtnCfgSaveProd.textContent = "+ Ajouter au catalogue";
    if (elBtnCfgCancelEdit) elBtnCfgCancelEdit.classList.add("is-hidden");
  }

  function startEditingProduct(productId) {
    const prod = catalog.find((p) => p.id === productId);
    if (!prod) return;
    ensureCategoryOption(prod.category);
    if (elCfgProdId) elCfgProdId.value = prod.id;
    if (elCfgProdCategory) elCfgProdCategory.value = prod.category;
    if (elCfgProdName) elCfgProdName.value = prod.name;
    if (elCfgProdDetail) elCfgProdDetail.value = prod.detail;
    if (elCfgProdRef) elCfgProdRef.value = prod.ref === "---" ? "" : prod.ref;
    if (elCfgProdGtin) elCfgProdGtin.value = prod.gtin === "---" ? "" : prod.gtin;
    if (elCfgFormTitle) elCfgFormTitle.textContent = "Modifier le produit";
    if (elBtnCfgSaveProd) elBtnCfgSaveProd.textContent = "✓ Enregistrer";
    if (elBtnCfgCancelEdit) elBtnCfgCancelEdit.classList.remove("is-hidden");
    elConfigProdForm?.scrollIntoView({ behavior: "smooth", block: "nearest" });
    elCfgProdName?.focus();
  }

  function deleteProductById(productId) {
    const prod = catalog.find((p) => p.id === productId);
    if (!prod) return;
    const confirmed = window.confirm(`Supprimer « ${prod.name} » du catalogue ?`);
    if (!confirmed) return;

    catalog = catalog.filter((p) => p.id !== productId);
    saveCatalog();

    if (quantities[productId]) {
      delete quantities[productId];
      saveCart();
    }
    if (elCfgProdId && elCfgProdId.value === productId) {
      resetConfigProdForm();
    }

    renderAll();
    renderConfigProductList();
    showToast(`« ${prod.name} » supprimé`);
  }

  function renderConfigProductList() {
    if (!elCfgProductList) return;
    const q = cfgSearchQuery.trim().toLowerCase();
    const list = catalog.filter((p) => {
      if (!q) return true;
      return (
        (p.name || "").toLowerCase().includes(q) ||
        (p.ref || "").toLowerCase().includes(q) ||
        (p.detail || "").toLowerCase().includes(q) ||
        (p.gtin || "").toLowerCase().includes(q) ||
        (p.category || "").toLowerCase().includes(q)
      );
    });

    if (list.length === 0) {
      elCfgProductList.innerHTML = `<div class="cart-empty">Aucun article ne correspond à ce filtre.</div>`;
      return;
    }

    elCfgProductList.innerHTML = list
      .map(
        (p) => `
        <div class="cfg-product-item">
          <div class="cfg-product-info">
            <div class="cfg-product-title">${escapeHtml(p.name)}</div>
            <div class="cfg-product-meta">
              ${escapeHtml(p.category)} · Réf. ${escapeHtml(p.ref)} · ${escapeHtml(p.detail)}
            </div>
          </div>
          <div class="cfg-product-actions">
            <button type="button" class="btn btn-sm btn-outline" data-cfg-edit="${escapeHtml(p.id)}">Modifier</button>
            <button type="button" class="btn btn-sm btn-danger-soft" data-cfg-del="${escapeHtml(p.id)}">Supprimer</button>
          </div>
        </div>
      `
      )
      .join("");

    elCfgProductList.querySelectorAll("[data-cfg-edit]").forEach((btn) => {
      btn.addEventListener("click", () => startEditingProduct(btn.dataset.cfgEdit));
    });
    elCfgProductList.querySelectorAll("[data-cfg-del]").forEach((btn) => {
      btn.addEventListener("click", () => deleteProductById(btn.dataset.cfgDel));
    });
  }

  function openConfigModal(initialTab = "catalog") {
    if (!elConfigModal) return;
    catalog.forEach((p) => ensureCategoryOption(p.category));
    resetConfigProdForm();
    syncConfigProfileInputs();
    renderConfigProductList();
    switchConfigTab(initialTab);
    elConfigModal.classList.add("open");
    document.body.style.overflow = "hidden";
  }

  function closeConfigModal() {
    if (!elConfigModal) return;
    elConfigModal.classList.remove("open");
    document.body.style.overflow = "";
    resetConfigProdForm();
  }

  function setupConfigModal() {
    document.getElementById("btnOpenConfig")?.addEventListener("click", () => openConfigModal("catalog"));
    document.getElementById("btnCloseConfig")?.addEventListener("click", closeConfigModal);

    elConfigModal?.addEventListener("click", (e) => {
      if (e.target === elConfigModal) closeConfigModal();
    });

    document.addEventListener("keydown", (e) => {
      if (e.key === "Escape" && elConfigModal?.classList.contains("open")) {
        closeConfigModal();
      }
    });

    elConfigTabs.forEach((btn) => {
      btn.addEventListener("click", () => switchConfigTab(btn.dataset.configTab || "catalog"));
    });

    elCfgSearchInput?.addEventListener("input", (e) => {
      cfgSearchQuery = e.target.value;
      renderConfigProductList();
    });

    elBtnCfgCancelEdit?.addEventListener("click", resetConfigProdForm);

    elConfigProdForm?.addEventListener("submit", (e) => {
      e.preventDefault();
      const editId = (elCfgProdId?.value || "").trim();
      const name = (elCfgProdName?.value || "").trim();
      if (!name) return;

      const product = sanitizeProduct({
        id: editId || `custom_${Date.now()}`,
        category: elCfgProdCategory?.value || "Autres & Compresses",
        name,
        detail: elCfgProdDetail?.value || "Boîte",
        ref: elCfgProdRef?.value || "---",
        gtin: elCfgProdGtin?.value || "---"
      });
      if (!product) return;

      if (editId) {
        const idx = catalog.findIndex((p) => p.id === editId);
        if (idx >= 0) catalog[idx] = product;
        else catalog.unshift(product);
        showToast("Produit modifié ✓");
      } else {
        catalog.unshift(product);
        showToast("Produit ajouté au catalogue ✓");
      }

      saveCatalog();
      resetConfigProdForm();
      renderAll();
      renderConfigProductList();
    });

    document.getElementById("btnResetCatalog")?.addEventListener("click", () => {
      const confirmed = window.confirm(
        "Restaurer les 57 références d'origine ? Vos ajouts et suppressions seront réinitialisés."
      );
      if (!confirmed) return;

      catalog = cloneDefaultCatalog();
      saveCatalog();

      const validIds = new Set(catalog.map((p) => p.id));
      Object.keys(quantities).forEach((id) => {
        if (!validIds.has(id)) delete quantities[id];
      });
      saveCart();

      cfgSearchQuery = "";
      if (elCfgSearchInput) elCfgSearchInput.value = "";
      resetConfigProdForm();
      renderAll();
      renderConfigProductList();
      showToast("Catalogue d'origine restauré ✓");
    });

    document.getElementById("btnCfgSaveDefaults")?.addEventListener("click", () => {
      profile = {
        patientName: elCfgPatientName?.value || "",
        pharmacyName: elCfgPharmacyName?.value || "",
        pharmacyEmail: elCfgPharmacyEmail?.value || "",
        notes: elCfgOrderNotes?.value || ""
      };
      saveJson(STORAGE_KEYS.PROFILE, profile);
      syncProfileInputs();
      showToast("Coordonnées enregistrées ✓");
    });

    document.getElementById("btnExportConfig")?.addEventListener("click", () => {
      const payload = {
        version: 2,
        exportedAt: new Date().toISOString(),
        profile,
        catalog
      };
      const blob = new Blob([JSON.stringify(payload, null, 2)], { type: "application/json" });
      const dateSlug = new Date().toISOString().slice(0, 10);
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = `config_commande_stomie_${dateSlug}.json`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      setTimeout(() => URL.revokeObjectURL(url), 4000);
      showToast("Configuration exportée ✓");
    });

    elCfgImportFile?.addEventListener("change", (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      const reader = new FileReader();
      reader.onload = () => {
        try {
          const parsed = JSON.parse(String(reader.result || ""));
          let importedCatalog = null;
          if (Array.isArray(parsed)) importedCatalog = parsed;
          else if (parsed && Array.isArray(parsed.catalog)) importedCatalog = parsed.catalog;

          if (importedCatalog) {
            const cleanList = importedCatalog.map((p, idx) => sanitizeProduct(p, idx)).filter(Boolean);
            if (cleanList.length === 0) throw new Error("Catalogue vide");
            catalog = cleanList;
            saveCatalog();
            catalog.forEach((p) => ensureCategoryOption(p.category));

            const validIds = new Set(catalog.map((p) => p.id));
            Object.keys(quantities).forEach((id) => {
              if (!validIds.has(id)) delete quantities[id];
            });
            saveCart();
          }

          if (parsed && typeof parsed === "object" && !Array.isArray(parsed) && parsed.profile && typeof parsed.profile === "object") {
            profile = {
              patientName: String(parsed.profile.patientName || ""),
              pharmacyName: String(parsed.profile.pharmacyName || ""),
              pharmacyEmail: String(parsed.profile.pharmacyEmail || ""),
              notes: String(parsed.profile.notes || "")
            };
            saveJson(STORAGE_KEYS.PROFILE, profile);
            syncProfileInputs();
            syncConfigProfileInputs();
          }

          if (!importedCatalog && (!parsed || typeof parsed !== "object")) {
            throw new Error("Format invalide");
          }

          resetConfigProdForm();
          renderAll();
          renderConfigProductList();
          showToast("Configuration importée ✓");
        } catch {
          showToast("Fichier JSON invalide");
        } finally {
          elCfgImportFile.value = "";
        }
      };
      reader.readAsText(file, "UTF-8");
    });
  }

  function renderAll() {
    renderCatalog();
    renderCart();
    renderHistory();
  }

  // Event Listeners
  syncProfileInputs();
  [elPatientName, elNotes].forEach((el) => {
    el?.addEventListener("input", persistProfile);
  });

  elBtnMobileToggleView?.addEventListener("click", () => {
    setMobileView(mobileView === "cart" ? "catalog" : "cart");
  });

  elBtnClearCart?.addEventListener("click", () => {
    Object.keys(quantities).forEach((k) => delete quantities[k]);
    saveCart();
    renderAll();
    showToast("Panier vidé");
  });

  document.getElementById("btnHeaderPdf")?.addEventListener("click", handleDownloadPdf);
  document.getElementById("btnDownloadPdf")?.addEventListener("click", handleDownloadPdf);
  document.getElementById("btnMobileDownloadPdf")?.addEventListener("click", handleDownloadPdf);
  document.getElementById("btnPrintPdf")?.addEventListener("click", handlePrintView);
  document.getElementById("btnCopyText")?.addEventListener("click", handleCopyText);
  document.getElementById("btnSendEmail")?.addEventListener("click", handleSendEmail);

  setupConfigModal();
  renderAll();
})();
