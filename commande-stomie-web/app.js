(function () {
  const STORAGE_KEYS = {
    CATALOG: "stoma_web_catalog_v2",
    PROFILE: "stoma_web_profile_v1",
    WEEKLY_PRESET: "stoma_web_weekly_preset_v1",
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
    const weeklyQty = Math.max(0, Math.min(999, parseInt(raw.weeklyPresetQty, 10) || 0));
    const monthlyQty = Math.max(0, Math.min(999, parseInt(raw.monthlyPresetQty, 10) || weeklyQty));
    return {
      id: String(raw.id || `custom_${Date.now()}_${fallbackIdx}`),
      category: String(raw.category || "Autres & Compresses").trim() || "Autres & Compresses",
      name,
      detail: String(raw.detail ?? "").trim() || "Boîte",
      ref: String(raw.ref ?? "").trim() || "---",
      gtin: String(raw.gtin ?? "").trim() || "---",
      weeklyPresetQty: weeklyQty,
      monthlyPresetQty: monthlyQty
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

    // One-time clean migration of legacy custom products (v1 -> v2)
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
        // Ignore storage errors
      }
    }

    if (changed) {
      saveJson(STORAGE_KEYS.CATALOG, list);
    }
    return list;
  }

  let catalog = initCatalog();
  let weeklyPreset = loadJson(STORAGE_KEYS.WEEKLY_PRESET, null);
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
  let activeCategory = "ALL";
  let searchQuery = "";
  let cfgSearchQuery = "";

  // Main DOM References
  const elCatalog = document.getElementById("catalogContainer");
  const elCategoryChips = document.getElementById("categoryChips");
  const elSearchInput = document.getElementById("searchInput");
  const elPatientName = document.getElementById("patientName");
  const elPharmacyName = document.getElementById("pharmacyName");
  const elPharmacyEmail = document.getElementById("pharmacyEmail");
  const elNotes = document.getElementById("orderNotes");
  const elCartList = document.getElementById("cartList");
  const elCartStats = document.getElementById("cartStats");
  const elMobileStats = document.getElementById("mobileCartStats");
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
  const elCfgProdWeeklyQty = document.getElementById("cfgProdWeeklyQty");
  const elBtnCfgSaveProd = document.getElementById("btnCfgSaveProd");
  const elBtnCfgCancelEdit = document.getElementById("btnCfgCancelEdit");
  const elCfgSearchInput = document.getElementById("cfgSearchInput");
  const elCfgCatalogCount = document.getElementById("cfgCatalogCount");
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
    showToast._timer = setTimeout(() => elToast.classList.remove("show"), 2600);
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

  function getAllProducts() {
    return catalog;
  }

  function getSelectedItems() {
    return getAllProducts()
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
    return (elPharmacyName ? elPharmacyName.value : profile.pharmacyName || "").trim();
  }

  function getPharmacyEmail() {
    return (elPharmacyEmail ? elPharmacyEmail.value : profile.pharmacyEmail || "").trim();
  }

  function getOrderNotes() {
    return (elNotes ? elNotes.value : profile.notes || "").trim();
  }

  function syncProfileInputs() {
    if (elPatientName) elPatientName.value = profile.patientName || "";
    if (elPharmacyName) elPharmacyName.value = profile.pharmacyName || "";
    if (elPharmacyEmail) elPharmacyEmail.value = profile.pharmacyEmail || "";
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
      pharmacyName: elPharmacyName ? elPharmacyName.value : (profile.pharmacyName || ""),
      pharmacyEmail: elPharmacyEmail ? elPharmacyEmail.value : (profile.pharmacyEmail || ""),
      notes: elNotes ? elNotes.value : (profile.notes || "")
    };
    saveJson(STORAGE_KEYS.PROFILE, profile);
  }

  function getEffectiveWeeklyQty(product) {
    if (weeklyPreset && Object.keys(weeklyPreset).length > 0) {
      return weeklyPreset[product.id] || 0;
    }
    return product.weeklyPresetQty || 0;
  }

  function applyWeeklyPreset(multiplier = 1, notify = true) {
    Object.keys(quantities).forEach((k) => delete quantities[k]);
    const all = getAllProducts();
    const hasCustomPreset = Boolean(weeklyPreset && Object.keys(weeklyPreset).length > 0);
    let count = 0;

    all.forEach((p) => {
      const baseQty = hasCustomPreset ? (weeklyPreset[p.id] || 0) : (p.weeklyPresetQty || 0);
      if (baseQty > 0) {
        quantities[p.id] = Math.min(999, baseQty * multiplier);
        count++;
      }
    });

    renderAll();
    if (!notify) return;

    if (count > 0) {
      showToast(
        multiplier === 2
          ? "Dotation 2 semaines (×2) appliquée ✓"
          : hasCustomPreset
          ? "Votre dotation hebdomadaire personnalisée appliquée ✓"
          : "Dotation hebdomadaire type appliquée ✓"
      );
    } else {
      showToast("Aucun article configuré dans la dotation hebdomadaire");
    }
  }

  function saveCurrentAsWeeklyPreset() {
    const selected = getSelectedItems();
    if (selected.length === 0) {
      showToast("Sélectionnez au moins un article avant de mémoriser");
      return;
    }
    const map = {};
    selected.forEach((item) => {
      map[item.id] = item.quantity;
    });
    weeklyPreset = map;
    saveJson(STORAGE_KEYS.WEEKLY_PRESET, weeklyPreset);

    // Keep catalog items' weeklyPresetQty synchronized with the saved weekly kit
    catalog = catalog.map((p) => ({
      ...p,
      weeklyPresetQty: map[p.id] || 0
    }));
    saveCatalog();

    renderAll();
    if (elConfigModal?.classList.contains("open")) {
      renderConfigProductList();
    }
    showToast("Panier mémorisé comme dotation hebdomadaire ★");
  }

  function renderPresetLabel() {
    const btn = document.getElementById("btnWeeklyPreset");
    if (!btn) return;
    const hasCustom = Boolean(weeklyPreset && Object.keys(weeklyPreset).length > 0);
    btn.textContent = hasCustom ? "★ Hebdo" : "Hebdo";
    btn.title = hasCustom
      ? "Charger votre dotation hebdomadaire personnalisée"
      : "Charger la dotation hebdomadaire";
  }

  function setQuantity(productId, nextQty) {
    const clean = Math.max(0, Math.min(999, parseInt(nextQty, 10) || 0));
    if (clean === 0) {
      delete quantities[productId];
    } else {
      quantities[productId] = clean;
    }
    renderAll();
  }

  function renderCategoryChips() {
    if (!elCategoryChips) return;
    const all = getAllProducts();
    const baseCats = Array.isArray(window.STOMA_CATEGORIES) ? window.STOMA_CATEGORIES : [];
    const catMetaMap = new Map(baseCats.map((c) => [c.id, c]));
    const cats = baseCats.map((c) => c.id);
    all.forEach((p) => {
      if (p.category && !cats.includes(p.category)) cats.push(p.category);
    });

    const totalSelected = getSelectedItems().length;
    let html = `
      <button type="button" class="chip ${activeCategory === "ALL" ? "active" : ""}" data-cat="ALL">
        <span class="chip-main">
          <span class="chip-dot" aria-hidden="true"></span>
          <span class="chip-label">Toutes</span>
        </span>
        <span class="chip-badges">
          <span class="count-pill">${all.length}</span>
          ${totalSelected > 0 ? `<span class="sel-pill">${totalSelected}</span>` : ""}
        </span>
      </button>
    `;

    cats.forEach((catId) => {
      const catItems = all.filter((p) => p.category === catId);
      if (catItems.length === 0) return;
      const meta = catMetaMap.get(catId);
      const label = meta?.title || catId;
      const thumb = meta?.image || "assets/cat-accessories.jpg";
      const selCount = catItems.filter((p) => (quantities[p.id] || 0) > 0).length;
      html += `
        <button type="button" class="chip ${activeCategory === catId ? "active" : ""}" data-cat="${escapeHtml(catId)}" title="${escapeHtml(label)}">
          <span class="chip-main">
            <img class="chip-thumb" src="${escapeHtml(thumb)}" alt="" />
            <span class="chip-label">${escapeHtml(label)}</span>
          </span>
          <span class="chip-badges">
            <span class="count-pill">${catItems.length}</span>
            ${selCount > 0 ? `<span class="sel-pill">${selCount}</span>` : ""}
          </span>
        </button>
      `;
    });

    elCategoryChips.innerHTML = html;
    elCategoryChips.querySelectorAll(".chip").forEach((btn) => {
      btn.addEventListener("click", () => {
        activeCategory = btn.dataset.cat || "ALL";
        renderAll();
      });
    });
  }

  function renderCatalog() {
    if (!elCatalog) return;
    const all = getAllProducts();
    const q = searchQuery.trim().toLowerCase();

    if (all.length === 0) {
      elCatalog.innerHTML = `
        <div class="card-box" style="text-align:center; padding:34px;">
          <p style="margin:0 0 12px; font-weight:700; color:var(--navy);">Votre catalogue est actuellement vide.</p>
          <button type="button" class="btn btn-primary" id="btnOpenConfigFromEmpty">⚙️ Ouvrir la configuration</button>
        </div>
      `;
      document.getElementById("btnOpenConfigFromEmpty")?.addEventListener("click", () => openConfigModal("catalog"));
      return;
    }

    const filtered = all.filter((p) => {
      const catMatch = activeCategory === "ALL" || p.category === activeCategory;
      if (!catMatch) return false;
      if (!q) return true;
      return (
        (p.name || "").toLowerCase().includes(q) ||
        (p.ref || "").toLowerCase().includes(q) ||
        (p.detail || "").toLowerCase().includes(q) ||
        (p.gtin || "").toLowerCase().includes(q) ||
        (p.category || "").toLowerCase().includes(q)
      );
    });

    if (filtered.length === 0) {
      elCatalog.innerHTML = `
        <div class="card-box" style="text-align:center; padding:34px;">
          <p style="margin:0 0 10px; font-weight:700; color:var(--navy);">Aucun matériel trouvé pour « ${escapeHtml(searchQuery)} »</p>
          <button type="button" class="btn btn-outline" id="btnResetSearch">Afficher tout le catalogue</button>
        </div>
      `;
      document.getElementById("btnResetSearch")?.addEventListener("click", () => {
        searchQuery = "";
        activeCategory = "ALL";
        if (elSearchInput) elSearchInput.value = "";
        renderAll();
      });
      return;
    }

    const baseCats = Array.isArray(window.STOMA_CATEGORIES) ? window.STOMA_CATEGORIES : [];
    const catMetaMap = new Map(baseCats.map((c) => [c.id, c]));
    const grouped = new Map();

    // Seed in canonical category order, then append any custom categories
    baseCats.forEach((c) => grouped.set(c.id, []));
    filtered.forEach((p) => {
      if (!grouped.has(p.category)) grouped.set(p.category, []);
      grouped.get(p.category).push(p);
    });

    let html = "";
    grouped.forEach((items, catName) => {
      if (items.length === 0) return;
      const meta = catMetaMap.get(catName) || {
        title: catName,
        subtitle: "Produits complémentaires",
        image: "assets/cat-accessories.jpg",
        badge: "Catalogue"
      };

      html += `
        <section class="category-section" data-section="${escapeHtml(catName)}">
          <div class="category-header">
            <div class="category-header-left">
              <img src="${escapeHtml(meta.image)}" alt="" />
              <h2>${escapeHtml(meta.title)}</h2>
            </div>
            <span class="category-badge">${escapeHtml(meta.badge)} · ${items.length} réf.</span>
          </div>
          <div class="product-grid">
      `;

      items.forEach((p) => {
        const qty = quantities[p.id] || 0;
        const isSelected = qty > 0;
        const weeklyQty = getEffectiveWeeklyQty(p);
        const isWeeklyRecommended = weeklyQty > 0;
        html += `
          <article class="product-card ${isSelected ? "selected" : ""}">
            <div class="product-main">
              <div class="product-title-row">
                <h3 class="product-name">${escapeHtml(p.name)}</h3>
                ${isWeeklyRecommended ? `<span class="preset-tag">Hebdo</span>` : ""}
              </div>
              <div class="product-meta-row">
                <span class="ref-badge">Réf. ${escapeHtml(p.ref || "---")}</span>
                <span class="meta-sep" aria-hidden="true">·</span>
                <span class="product-detail">${escapeHtml(p.detail)}</span>
                ${p.gtin && p.gtin !== "---" ? `<span class="meta-sep" aria-hidden="true">·</span><button type="button" class="copy-gtin-btn" data-gtin="${escapeHtml(p.gtin)}" title="Copier le code GTIN">GTIN ${escapeHtml(p.gtin)}</button>` : ""}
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

      html += `</div></section>`;
    });

    elCatalog.innerHTML = html;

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
          () => showToast(`Code GTIN ${btn.dataset.gtin} copié ✓`),
          () => showToast("Impossible de copier le code GTIN")
        );
      });
    });
  }

  function renderCart() {
    const selected = getSelectedItems();
    const totalBoxes = selected.reduce((s, x) => s + x.quantity, 0);

    if (elCartStats) {
      elCartStats.textContent = `${selected.length} réf. · ${totalBoxes} b.`;
    }
    if (elMobileStats) {
      elMobileStats.textContent = selected.length > 0
        ? `${selected.length} réf. · ${totalBoxes} b.`
        : "Panier vide";
    }
    if (!elCartList) return;

    if (selected.length === 0) {
      elCartList.innerHTML = `
        <div class="cart-empty">
          Panier vide.<br/>Utilisez <strong>Hebdo</strong> ou ajustez les quantités.
        </div>
      `;
      return;
    }

    elCartList.innerHTML = selected
      .map(
        (item) => `
      <div class="cart-item">
        <div class="cart-item-info">
          <strong title="${escapeHtml(item.name)}">${escapeHtml(item.name)}</strong>
          <span>Réf. ${escapeHtml(item.ref)} · GTIN ${escapeHtml(item.gtin)}</span>
        </div>
        <div class="qty-stepper">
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
      elHistoryList.innerHTML = `<p style="margin:0; font-size:12.5px; color:var(--ink-muted);">Aucune commande enregistrée.</p>`;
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
        const itemsPreview = (entry.items || []).map((i) => `${i.quantity}× ${i.name}`).join(" · ");
        return `
          <div class="history-item">
            <div class="history-head">
              <span>${escapeHtml(d)}</span>
              <span>${entry.totalBoxes} boîte${entry.totalBoxes > 1 ? "s" : ""}</span>
            </div>
            <div class="history-meta">${escapeHtml(itemsPreview)}</div>
            <div class="history-actions">
              <button type="button" class="btn btn-sm btn-outline" data-reorder="${escapeHtml(entry.id)}">↻ Recommander</button>
              <button type="button" class="btn btn-sm btn-primary" data-repdf="${escapeHtml(entry.id)}">PDF</button>
              <button type="button" class="btn btn-sm btn-danger-soft" data-delhist="${escapeHtml(entry.id)}" aria-label="Supprimer de l'historique">✕</button>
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
        const catalogIds = new Set(catalog.map((p) => p.id));
        let restoredCount = 0;
        let missingCount = 0;
        (entry.items || []).forEach((it) => {
          if (catalogIds.has(it.id)) {
            quantities[it.id] = it.quantity;
            restoredCount++;
          } else {
            missingCount++;
          }
        });
        renderAll();
        if (missingCount > 0 && restoredCount > 0) {
          showToast(`Commande rechargée (${missingCount} réf. supprimée(s) ignorée(s))`);
        } else if (restoredCount === 0) {
          showToast("Ces articles ne figurent plus dans votre catalogue");
        } else {
          showToast("Commande rechargée dans le panier ✓");
        }
      });
    });

    elHistoryList.querySelectorAll("[data-repdf]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const entry = orderHistory.find((e) => e.id === btn.dataset.repdf);
        if (!entry) return;
        downloadOrderPdf(entry.patientName, entry.pharmacyName, entry.notes, entry.items || []);
      });
    });

    elHistoryList.querySelectorAll("[data-delhist]").forEach((btn) => {
      btn.addEventListener("click", () => {
        orderHistory = orderHistory.filter((e) => e.id !== btn.dataset.delhist);
        saveJson(STORAGE_KEYS.HISTORY, orderHistory);
        renderHistory();
        showToast("Entrée supprimée de l'historique");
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
    if (!window.StomaPdfGenerator || typeof window.StomaPdfGenerator.generatePharmacyOrderPdf !== "function") {
      showToast("Générateur PDF indisponible");
      return;
    }
    const blob = window.StomaPdfGenerator.generatePharmacyOrderPdf({
      patientName,
      pharmacyInfo,
      periodLabel: "Commande Hebdomadaire",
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
      showToast("Sélectionnez au moins un article pour générer le PDF");
      return;
    }
    persistProfile();
    recordOrderInHistory(items);
    downloadOrderPdf(
      getPatientName(),
      getPharmacyName(),
      getOrderNotes(),
      items
    );
    showToast("Bon de commande PDF téléchargé ✓");
  }

  function handlePrintView() {
    const items = getSelectedItems();
    if (items.length === 0) {
      showToast("Sélectionnez au moins un article avant d'imprimer");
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
        <div style="font-size:9.5pt; opacity:0.9;">Matériel de Stomathérapie · Commande Hebdomadaire</div>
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
      showToast("Sélectionnez au moins un article");
      return;
    }
    persistProfile();
    const summary = buildPlainTextOrder(items);
    copyToClipboard(summary).then(
      () => showToast("Récapitulatif copié pour SMS / WhatsApp ✓"),
      () => showToast("Impossible de copier automatiquement")
    );
  }

  function handleSendEmail() {
    const items = getSelectedItems();
    if (items.length === 0) {
      showToast("Sélectionnez au moins un article");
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
  // CONFIGURATION MODAL (TABBED CATALOG CRUD + SETTINGS + JSON EXPORT/IMPORT)
  // =========================================================================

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

  function switchConfigTab(tabName) {
    elConfigTabs.forEach((btn) => {
      const active = btn.dataset.configTab === tabName;
      btn.classList.toggle("active", active);
      btn.setAttribute("aria-selected", active ? "true" : "false");
    });
    elConfigPanels.forEach((panel) => {
      panel.classList.toggle("active", panel.dataset.configPanel === tabName);
    });
  }

  function resetConfigProdForm() {
    if (!elConfigProdForm) return;
    elConfigProdForm.reset();
    if (elCfgProdId) elCfgProdId.value = "";
    if (elCfgProdWeeklyQty) elCfgProdWeeklyQty.value = "0";
    if (elCfgFormTitle) elCfgFormTitle.textContent = "Ajouter un produit";
    if (elBtnCfgSaveProd) elBtnCfgSaveProd.textContent = "+ Ajouter au catalogue";
    if (elBtnCfgCancelEdit) elBtnCfgCancelEdit.classList.add("is-hidden");
  }

  function startEditProduct(productId) {
    const prod = catalog.find((p) => p.id === productId);
    if (!prod) return;
    ensureCategoryOption(prod.category);
    if (elCfgProdId) elCfgProdId.value = prod.id;
    if (elCfgProdCategory) elCfgProdCategory.value = prod.category;
    if (elCfgProdName) elCfgProdName.value = prod.name;
    if (elCfgProdDetail) elCfgProdDetail.value = prod.detail;
    if (elCfgProdRef) elCfgProdRef.value = prod.ref;
    if (elCfgProdGtin) elCfgProdGtin.value = prod.gtin;
    if (elCfgProdWeeklyQty) elCfgProdWeeklyQty.value = String(getEffectiveWeeklyQty(prod));
    if (elCfgFormTitle) elCfgFormTitle.textContent = `Modifier : ${prod.name}`;
    if (elBtnCfgSaveProd) elBtnCfgSaveProd.textContent = "✓ Enregistrer la modification";
    if (elBtnCfgCancelEdit) elBtnCfgCancelEdit.classList.remove("is-hidden");

    const modalBody = elConfigModal?.querySelector(".config-body");
    if (modalBody) modalBody.scrollTop = 0;
    elCfgProdName?.focus();
  }

  function deleteCatalogProduct(productId) {
    const prod = catalog.find((p) => p.id === productId);
    if (!prod) return;
    if (!window.confirm(`Supprimer « ${prod.name} » (Réf. ${prod.ref}) du catalogue ?`)) {
      return;
    }

    catalog = catalog.filter((p) => p.id !== productId);
    saveCatalog();

    delete quantities[productId];
    if (weeklyPreset && Object.prototype.hasOwnProperty.call(weeklyPreset, productId)) {
      delete weeklyPreset[productId];
      if (Object.keys(weeklyPreset).length === 0) {
        weeklyPreset = null;
        try {
          localStorage.removeItem(STORAGE_KEYS.WEEKLY_PRESET);
        } catch {
          // Ignore storage errors
        }
      } else {
        saveJson(STORAGE_KEYS.WEEKLY_PRESET, weeklyPreset);
      }
    }

    if (elCfgProdId && elCfgProdId.value === productId) {
      resetConfigProdForm();
    }

    renderAll();
    renderConfigProductList();
    showToast("Article supprimé du catalogue ✓");
  }

  function renderConfigProductList() {
    if (!elCfgProductList) return;
    const q = cfgSearchQuery.trim().toLowerCase();
    const filtered = catalog.filter((p) => {
      if (!q) return true;
      return (
        (p.name || "").toLowerCase().includes(q) ||
        (p.ref || "").toLowerCase().includes(q) ||
        (p.gtin || "").toLowerCase().includes(q) ||
        (p.detail || "").toLowerCase().includes(q) ||
        (p.category || "").toLowerCase().includes(q)
      );
    });

    if (elCfgCatalogCount) {
      elCfgCatalogCount.textContent = q
        ? `${filtered.length} / ${catalog.length} réf.`
        : `${catalog.length} réf.`;
    }

    if (filtered.length === 0) {
      elCfgProductList.innerHTML = `
        <div class="cart-empty">Aucun article ne correspond à votre recherche.</div>
      `;
      return;
    }

    elCfgProductList.innerHTML = filtered
      .map((p) => {
        const weeklyQty = getEffectiveWeeklyQty(p);
        return `
          <div class="cfg-product-item">
            <div class="cfg-product-info">
              <div class="cfg-product-title">
                <span>${escapeHtml(p.name)}</span>
                <span class="ref-badge">Réf. ${escapeHtml(p.ref || "---")}</span>
                ${weeklyQty > 0 ? `<span class="preset-tag">Hebdo ×${weeklyQty}</span>` : ""}
              </div>
              <div class="cfg-product-meta">
                ${escapeHtml(p.category)} · ${escapeHtml(p.detail || "---")} · GTIN ${escapeHtml(p.gtin || "---")}
              </div>
            </div>
            <div class="cfg-product-actions">
              <button type="button" class="btn btn-sm btn-outline" data-cfg-edit="${escapeHtml(p.id)}">✎ Modifier</button>
              <button type="button" class="btn btn-sm btn-danger-soft" data-cfg-del="${escapeHtml(p.id)}">Supprimer</button>
            </div>
          </div>
        `;
      })
      .join("");

    elCfgProductList.querySelectorAll("[data-cfg-edit]").forEach((btn) => {
      btn.addEventListener("click", () => startEditProduct(btn.dataset.cfgEdit));
    });
    elCfgProductList.querySelectorAll("[data-cfg-del]").forEach((btn) => {
      btn.addEventListener("click", () => deleteCatalogProduct(btn.dataset.cfgDel));
    });
  }

  function openConfigModal(initialTab = "catalog") {
    if (!elConfigModal) return;
    catalog.forEach((p) => ensureCategoryOption(p.category));
    switchConfigTab(initialTab);
    syncConfigProfileInputs();
    renderConfigProductList();
    elConfigModal.classList.add("open");
  }

  function closeConfigModal() {
    if (!elConfigModal) return;
    elConfigModal.classList.remove("open");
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

    elConfigTabs.forEach((tabBtn) => {
      tabBtn.addEventListener("click", () => {
        switchConfigTab(tabBtn.dataset.configTab || "catalog");
      });
    });

    elBtnCfgCancelEdit?.addEventListener("click", resetConfigProdForm);

    elCfgSearchInput?.addEventListener("input", (e) => {
      cfgSearchQuery = e.target.value;
      renderConfigProductList();
    });

    elConfigProdForm?.addEventListener("submit", (e) => {
      e.preventDefault();
      const editId = (elCfgProdId?.value || "").trim();
      const category = elCfgProdCategory?.value || "Autres & Compresses";
      const name = (elCfgProdName?.value || "").trim();
      const detail = (elCfgProdDetail?.value || "").trim() || "Boîte";
      const ref = (elCfgProdRef?.value || "").trim() || "---";
      const gtin = (elCfgProdGtin?.value || "").trim() || "---";
      const weeklyQty = Math.max(0, Math.min(999, parseInt(elCfgProdWeeklyQty?.value, 10) || 0));

      if (!name) {
        showToast("Veuillez saisir un nom de produit");
        return;
      }

      if (editId) {
        const idx = catalog.findIndex((p) => p.id === editId);
        if (idx === -1) return;
        catalog[idx] = {
          ...catalog[idx],
          category,
          name,
          detail,
          ref,
          gtin,
          weeklyPresetQty: weeklyQty
        };
        if (weeklyPreset && Object.keys(weeklyPreset).length > 0) {
          if (weeklyQty > 0) weeklyPreset[editId] = weeklyQty;
          else delete weeklyPreset[editId];
          saveJson(STORAGE_KEYS.WEEKLY_PRESET, weeklyPreset);
        }
        saveCatalog();
        resetConfigProdForm();
        renderAll();
        renderConfigProductList();
        showToast("Produit modifié ✓");
      } else {
        const newProduct = {
          id: `custom_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
          category,
          name,
          detail,
          ref,
          gtin,
          weeklyPresetQty: weeklyQty,
          monthlyPresetQty: weeklyQty
        };
        catalog.push(newProduct);
        if (weeklyPreset && Object.keys(weeklyPreset).length > 0 && weeklyQty > 0) {
          weeklyPreset[newProduct.id] = weeklyQty;
          saveJson(STORAGE_KEYS.WEEKLY_PRESET, weeklyPreset);
        }
        saveCatalog();
        resetConfigProdForm();
        renderAll();
        renderConfigProductList();
        showToast("Produit ajouté au catalogue ✓");
      }
    });

    document.getElementById("btnResetCatalog")?.addEventListener("click", () => {
      if (!window.confirm("Restaurer le catalogue d'origine (57 références) ? Vos ajouts et modifications du catalogue seront remplacés.")) {
        return;
      }
      catalog = cloneDefaultCatalog();
      saveCatalog();
      weeklyPreset = null;
      try {
        localStorage.removeItem(STORAGE_KEYS.WEEKLY_PRESET);
        localStorage.removeItem(STORAGE_KEYS.LEGACY_CUSTOM_PRODUCTS);
      } catch {
        // Ignore storage errors
      }
      const validIds = new Set(catalog.map((p) => p.id));
      Object.keys(quantities).forEach((id) => {
        if (!validIds.has(id)) delete quantities[id];
      });
      cfgSearchQuery = "";
      if (elCfgSearchInput) elCfgSearchInput.value = "";
      resetConfigProdForm();
      renderAll();
      renderConfigProductList();
      showToast("Catalogue d'origine restauré ✓");
    });

    document.getElementById("btnCfgSaveDefaults")?.addEventListener("click", () => {
      profile = {
        patientName: (elCfgPatientName?.value || "").trim(),
        pharmacyName: (elCfgPharmacyName?.value || "").trim(),
        pharmacyEmail: (elCfgPharmacyEmail?.value || "").trim(),
        notes: (elCfgOrderNotes?.value || "").trim()
      };
      saveJson(STORAGE_KEYS.PROFILE, profile);
      syncProfileInputs();
      showToast("Coordonnées par défaut enregistrées ✓");
    });

    document.getElementById("btnExportConfig")?.addEventListener("click", () => {
      const payload = {
        version: 2,
        exportedAt: new Date().toISOString(),
        profile,
        weeklyPreset,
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
      showToast("Configuration exportée en JSON ✓");
    });

    elCfgImportFile?.addEventListener("change", (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      const reader = new FileReader();
      reader.onload = () => {
        try {
          const parsed = JSON.parse(String(reader.result || ""));
          let importedCatalog = null;
          if (Array.isArray(parsed)) {
            importedCatalog = parsed;
          } else if (parsed && Array.isArray(parsed.catalog)) {
            importedCatalog = parsed.catalog;
          }

          if (importedCatalog) {
            const cleanList = importedCatalog.map((p, idx) => sanitizeProduct(p, idx)).filter(Boolean);
            if (cleanList.length === 0) {
              throw new Error("Catalogue vide");
            }
            catalog = cleanList;
            saveCatalog();
            catalog.forEach((p) => ensureCategoryOption(p.category));

            const validIds = new Set(catalog.map((p) => p.id));
            Object.keys(quantities).forEach((id) => {
              if (!validIds.has(id)) delete quantities[id];
            });
          }

          if (parsed && typeof parsed === "object" && !Array.isArray(parsed)) {
            if (parsed.weeklyPreset && typeof parsed.weeklyPreset === "object") {
              weeklyPreset = parsed.weeklyPreset;
              saveJson(STORAGE_KEYS.WEEKLY_PRESET, weeklyPreset);
            } else if (parsed.weeklyPreset === null) {
              weeklyPreset = null;
              localStorage.removeItem(STORAGE_KEYS.WEEKLY_PRESET);
            }

            if (parsed.profile && typeof parsed.profile === "object") {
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
          }

          if (!importedCatalog && (!parsed || typeof parsed !== "object")) {
            throw new Error("Format non reconnu");
          }

          resetConfigProdForm();
          renderAll();
          renderConfigProductList();
          showToast("Configuration importée avec succès ✓");
        } catch {
          showToast("Fichier JSON invalide ou incompatible");
        } finally {
          elCfgImportFile.value = "";
        }
      };
      reader.readAsText(file, "UTF-8");
    });
  }

  function renderAll() {
    renderCategoryChips();
    renderCatalog();
    renderCart();
    renderHistory();
    renderPresetLabel();
  }

  // Event Listeners
  syncProfileInputs();
  [elPatientName, elPharmacyName, elPharmacyEmail, elNotes].forEach((el) => {
    el?.addEventListener("input", persistProfile);
  });

  elSearchInput?.addEventListener("input", (e) => {
    searchQuery = e.target.value;
    renderCatalog();
  });

  document.getElementById("btnWeeklyPreset")?.addEventListener("click", () => applyWeeklyPreset(1, true));
  document.getElementById("btnTwoWeeksPreset")?.addEventListener("click", () => applyWeeklyPreset(2, true));
  document.getElementById("btnSaveWeeklyPreset")?.addEventListener("click", saveCurrentAsWeeklyPreset);
  document.getElementById("btnClearCart")?.addEventListener("click", () => {
    Object.keys(quantities).forEach((k) => delete quantities[k]);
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

  // Pre-fill weekly dotation on initial open so user sees ready-to-order weekly cart immediately
  applyWeeklyPreset(1, false);
})();
