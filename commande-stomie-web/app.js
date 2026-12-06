(function () {
  const STORAGE_KEYS = {
    PROFILE: "stoma_web_profile_v1",
    WEEKLY_PRESET: "stoma_web_weekly_preset_v1",
    HISTORY: "stoma_web_history_v1",
    CUSTOM_PRODUCTS: "stoma_web_custom_products_v1"
  };

  let customProducts = loadJson(STORAGE_KEYS.CUSTOM_PRODUCTS, []);
  let weeklyPreset = loadJson(STORAGE_KEYS.WEEKLY_PRESET, null);
  let orderHistory = loadJson(STORAGE_KEYS.HISTORY, []);
  let profile = loadJson(STORAGE_KEYS.PROFILE, {
    patientName: "",
    pharmacyName: "",
    pharmacyEmail: "",
    notes: ""
  });

  const quantities = {};
  let activeCategory = "ALL";
  let searchQuery = "";

  // DOM References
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

  function showToast(message) {
    elToast.textContent = message;
    elToast.classList.add("show");
    clearTimeout(showToast._timer);
    showToast._timer = setTimeout(() => elToast.classList.remove("show"), 2600);
  }

  function getAllProducts() {
    return [...window.STOMA_PRODUCTS, ...customProducts];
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
      .replace(/"/g, "&quot;");
  }

  function syncProfileInputs() {
    elPatientName.value = profile.patientName || "";
    elPharmacyName.value = profile.pharmacyName || "";
    elPharmacyEmail.value = profile.pharmacyEmail || "";
    elNotes.value = profile.notes || "";
  }

  function persistProfile() {
    profile = {
      patientName: elPatientName.value,
      pharmacyName: elPharmacyName.value,
      pharmacyEmail: elPharmacyEmail.value,
      notes: elNotes.value
    };
    saveJson(STORAGE_KEYS.PROFILE, profile);
  }

  function applyWeeklyPreset(multiplier = 1) {
    Object.keys(quantities).forEach((k) => delete quantities[k]);
    const all = getAllProducts();
    let count = 0;

    if (weeklyPreset && Object.keys(weeklyPreset).length > 0) {
      all.forEach((p) => {
        const q = weeklyPreset[p.id] || 0;
        if (q > 0) {
          quantities[p.id] = q * multiplier;
          count++;
        }
      });
    } else {
      all.forEach((p) => {
        if ((p.weeklyPresetQty || 0) > 0) {
          quantities[p.id] = p.weeklyPresetQty * multiplier;
          count++;
        }
      });
    }

    renderAll();
    if (count > 0) {
      showToast(
        multiplier === 2
          ? "Dotation 2 semaines (×2) appliquée ✓"
          : weeklyPreset
          ? "Votre dotation hebdomadaire personnalisée appliquée ✓"
          : "Dotation hebdomadaire type (Mio Click 50mm) appliquée ✓"
      );
    }
  }

  function saveCurrentAsWeeklyPreset() {
    const selected = getSelectedItems();
    if (selected.length === 0) {
      showToast("Sélectionnez au moins un article avant d'enregistrer");
      return;
    }
    const map = {};
    selected.forEach((item) => {
      map[item.id] = item.quantity;
    });
    weeklyPreset = map;
    saveJson(STORAGE_KEYS.WEEKLY_PRESET, weeklyPreset);
    renderPresetLabel();
    showToast("Panier mémorisé comme commande hebdomadaire type ★");
  }

  function renderPresetLabel() {
    const btn = document.getElementById("btnWeeklyPreset");
    if (btn) {
      btn.textContent = weeklyPreset && Object.keys(weeklyPreset).length > 0
        ? "★ Ma dotation hebdo"
        : "⚡ Dotation hebdo type";
    }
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

  function renderVisualStripHighlights() {
    document.querySelectorAll(".visual-card").forEach((card) => {
      const cat = card.dataset.cat;
      card.classList.toggle("active", activeCategory === cat);
    });
  }

  function renderCategoryChips() {
    const all = getAllProducts();
    const cats = window.STOMA_CATEGORIES.map((c) => c.id);
    // Include any custom category if created
    all.forEach((p) => {
      if (!cats.includes(p.category)) cats.push(p.category);
    });

    const totalSelected = getSelectedItems().length;
    let html = `
      <button type="button" class="chip ${activeCategory === "ALL" ? "active" : ""}" data-cat="ALL">
        Toutes <span class="count-pill">${all.length}</span>
        ${totalSelected > 0 ? `<span class="sel-pill">${totalSelected}</span>` : ""}
      </button>
    `;

    cats.forEach((catId) => {
      const catItems = all.filter((p) => p.category === catId);
      if (catItems.length === 0) return;
      const selCount = catItems.filter((p) => (quantities[p.id] || 0) > 0).length;
      html += `
        <button type="button" class="chip ${activeCategory === catId ? "active" : ""}" data-cat="${escapeHtml(catId)}">
          ${escapeHtml(catId)} <span class="count-pill">${catItems.length}</span>
          ${selCount > 0 ? `<span class="sel-pill">${selCount}</span>` : ""}
        </button>
      `;
    });

    elCategoryChips.innerHTML = html;
    elCategoryChips.querySelectorAll(".chip").forEach((btn) => {
      btn.addEventListener("click", () => {
        activeCategory = btn.dataset.cat;
        renderAll();
      });
    });
  }

  function renderCatalog() {
    const all = getAllProducts();
    const q = searchQuery.trim().toLowerCase();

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
        elSearchInput.value = "";
        renderAll();
      });
      return;
    }

    // Group by category preserving category order
    const catMetaMap = new Map(window.STOMA_CATEGORIES.map((c) => [c.id, c]));
    const grouped = new Map();
    filtered.forEach((p) => {
      if (!grouped.has(p.category)) grouped.set(p.category, []);
      grouped.get(p.category).push(p);
    });

    let html = "";
    grouped.forEach((items, catName) => {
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
              <div>
                <h2>${escapeHtml(meta.title)}</h2>
                <p>${escapeHtml(meta.subtitle)}</p>
              </div>
            </div>
            <span class="category-badge">${escapeHtml(meta.badge)} · ${items.length} réf.</span>
          </div>
          <div class="product-grid">
      `;

      items.forEach((p) => {
        const qty = quantities[p.id] || 0;
        const isSelected = qty > 0;
        const isWeeklyRecommended = (weeklyPreset ? (weeklyPreset[p.id] || 0) : (p.weeklyPresetQty || 0)) > 0;
        html += `
          <article class="product-card ${isSelected ? "selected" : ""}">
            <div>
              <div class="product-top">
                <span class="ref-badge">Réf. ${escapeHtml(p.ref || "---")}</span>
                ${isWeeklyRecommended ? `<span class="preset-tag">Hebdo</span>` : ""}
              </div>
              <h3 class="product-name">${escapeHtml(p.name)}</h3>
              <div class="product-detail">${escapeHtml(p.detail)}</div>
              <div class="product-gtin">
                <span>GTIN/CIP : ${escapeHtml(p.gtin || "---")}</span>
                ${p.gtin && p.gtin !== "---" ? `<button type="button" class="copy-gtin-btn" data-gtin="${escapeHtml(p.gtin)}">Copier</button>` : ""}
              </div>
            </div>
            <div class="product-controls">
              <button type="button" class="btn ${isSelected ? "btn-primary" : "btn-outline"}" data-toggle="${escapeHtml(p.id)}" style="padding:7px 12px; font-size:12.5px;">
                ${isSelected ? "✓ Ajouté" : "+ Ajouter"}
              </button>
              <div class="qty-stepper">
                <button type="button" data-dec="${escapeHtml(p.id)}" aria-label="Diminuer">−</button>
                <input type="number" min="0" max="999" value="${qty}" data-input="${escapeHtml(p.id)}" aria-label="Quantité" />
                <button type="button" data-inc="${escapeHtml(p.id)}" aria-label="Augmenter">+</button>
              </div>
            </div>
          </article>
        `;
      });

      html += `</div></section>`;
    });

    elCatalog.innerHTML = html;

    // Bind card actions
    elCatalog.querySelectorAll("[data-toggle]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const id = btn.dataset.toggle;
        setQuantity(id, (quantities[id] || 0) > 0 ? 0 : 1);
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
        navigator.clipboard?.writeText(btn.dataset.gtin);
        showToast(`Code GTIN ${btn.dataset.gtin} copié ✓`);
      });
    });
  }

  function renderCart() {
    const selected = getSelectedItems();
    const totalBoxes = selected.reduce((s, x) => s + x.quantity, 0);

    elCartStats.textContent = `${selected.length} réf. · ${totalBoxes} boîte${totalBoxes > 1 ? "s" : ""}`;
    if (elMobileStats) {
      elMobileStats.textContent = selected.length > 0
        ? `${selected.length} réf. (${totalBoxes} b.)`
        : "Panier vide";
    }

    if (selected.length === 0) {
      elCartList.innerHTML = `
        <div style="text-align:center; padding:18px 8px; color:var(--text-muted); font-size:13px;">
          Votre panier est vide.<br/>Utilisez <strong>Dotation hebdo type</strong> ou sélectionnez vos articles.
        </div>
      `;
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
          <button type="button" data-cart-dec="${escapeHtml(item.id)}">−</button>
          <input type="number" min="0" max="999" value="${item.quantity}" data-cart-inp="${escapeHtml(item.id)}" />
          <button type="button" data-cart-inc="${escapeHtml(item.id)}">+</button>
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
    if (!orderHistory || orderHistory.length === 0) {
      elHistoryList.innerHTML = `<p style="margin:0; font-size:13px; color:var(--text-muted);">Aucune commande enregistrée pour l'instant.</p>`;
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
              <button type="button" class="btn btn-outline" data-reorder="${escapeHtml(entry.id)}" style="padding:5px 10px; font-size:12px;">↻ Recommander</button>
              <button type="button" class="btn btn-teal" data-repdf="${escapeHtml(entry.id)}" style="padding:5px 10px; font-size:12px;">PDF</button>
              <button type="button" class="btn btn-danger-soft" data-delhist="${escapeHtml(entry.id)}" style="padding:5px 10px; font-size:12px;">✕</button>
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
        entry.items.forEach((it) => {
          quantities[it.id] = it.quantity;
        });
        renderAll();
        showToast("Commande rechargée dans le panier ✓");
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
      patientName: elPatientName.value.trim(),
      pharmacyName: elPharmacyName.value.trim(),
      notes: elNotes.value.trim(),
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
    const patient = (elPatientName.value || "Non renseigné").trim().toUpperCase();
    const pharmacy = elPharmacyName.value.trim();
    const notes = elNotes.value.trim();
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
    downloadOrderPdf(elPatientName.value, elPharmacyName.value, elNotes.value, items);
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
    const patient = (elPatientName.value || "Non renseigné").trim().toUpperCase();
    const pharmacy = elPharmacyName.value.trim();
    const notes = elNotes.value.trim();
    const totalBoxes = items.reduce((s, i) => s + i.quantity, 0);

    const printSheet = document.getElementById("printSheet");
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
    navigator.clipboard?.writeText(summary).then(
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
    const patient = (elPatientName.value || "Patient").trim();
    const to = encodeURIComponent((elPharmacyEmail.value || "").trim());
    const subject = encodeURIComponent(`Commande Matériel de Stomie - ${patient} (${today})`);
    const body = encodeURIComponent(buildPlainTextOrder(items));
    window.location.href = `mailto:${to}?subject=${subject}&body=${body}`;
  }

  function setupAddProductModal() {
    const backdrop = document.getElementById("addProductModal");
    const form = document.getElementById("addProductForm");
    document.getElementById("btnOpenAddModal").addEventListener("click", () => {
      backdrop.classList.add("open");
    });
    document.getElementById("btnCloseAddModal").addEventListener("click", () => {
      backdrop.classList.remove("open");
    });
    backdrop.addEventListener("click", (e) => {
      if (e.target === backdrop) backdrop.classList.remove("open");
    });
    form.addEventListener("submit", (e) => {
      e.preventDefault();
      const name = document.getElementById("newProdName").value.trim();
      const ref = document.getElementById("newProdRef").value.trim() || "---";
      const detail = document.getElementById("newProdDetail").value.trim() || "Boîte";
      const gtin = document.getElementById("newProdGtin").value.trim() || "---";
      const category = document.getElementById("newProdCategory").value;
      if (!name) return;

      const product = {
        id: "custom_" + Date.now(),
        category,
        name,
        detail,
        ref,
        gtin,
        weeklyPresetQty: 0,
        monthlyPresetQty: 0
      };
      customProducts.push(product);
      saveJson(STORAGE_KEYS.CUSTOM_PRODUCTS, customProducts);
      quantities[product.id] = 1;
      form.reset();
      backdrop.classList.remove("open");
      renderAll();
      showToast("Produit personnalisé ajouté et mis au panier ✓");
    });
  }

  function renderAll() {
    renderVisualStripHighlights();
    renderCategoryChips();
    renderCatalog();
    renderCart();
    renderHistory();
    renderPresetLabel();
  }

  // Event Listeners
  syncProfileInputs();
  [elPatientName, elPharmacyName, elPharmacyEmail, elNotes].forEach((el) => {
    el.addEventListener("input", persistProfile);
  });

  elSearchInput.addEventListener("input", (e) => {
    searchQuery = e.target.value;
    renderCatalog();
  });

  document.querySelectorAll(".visual-card").forEach((card) => {
    card.addEventListener("click", () => {
      const cat = card.dataset.cat;
      activeCategory = activeCategory === cat ? "ALL" : cat;
      renderAll();
    });
  });

  document.getElementById("btnHeroWeekly").addEventListener("click", () => applyWeeklyPreset(1));
  document.getElementById("btnWeeklyPreset").addEventListener("click", () => applyWeeklyPreset(1));
  document.getElementById("btnTwoWeeksPreset").addEventListener("click", () => applyWeeklyPreset(2));
  document.getElementById("btnSaveWeeklyPreset").addEventListener("click", saveCurrentAsWeeklyPreset);
  document.getElementById("btnClearCart").addEventListener("click", () => {
    Object.keys(quantities).forEach((k) => delete quantities[k]);
    renderAll();
    showToast("Panier vidé");
  });

  document.getElementById("btnDownloadPdf").addEventListener("click", handleDownloadPdf);
  document.getElementById("btnHeroDownloadPdf").addEventListener("click", handleDownloadPdf);
  document.getElementById("btnMobileDownloadPdf").addEventListener("click", handleDownloadPdf);
  document.getElementById("btnPrintPdf").addEventListener("click", handlePrintView);
  document.getElementById("btnCopyText").addEventListener("click", handleCopyText);
  document.getElementById("btnSendEmail").addEventListener("click", handleSendEmail);

  setupAddProductModal();

  // Pre-fill weekly dotation on very first open so user sees ready-to-order weekly cart immediately
  applyWeeklyPreset(1);
})();
