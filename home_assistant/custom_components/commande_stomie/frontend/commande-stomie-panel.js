/**
 * Panneau natif Home Assistant — Commande Stomie (BDD SQLite intégrée)
 * Web Component Shadow DOM autonome, responsive Mobile & PC.
 */

const STATIC_BASE = "/commande_stomie_static";
const DEFAULT_CAT_IMAGE = `${STATIC_BASE}/assets/cat-accessories.jpg`;
const DEFAULT_PATIENT_NAME = "Angélique GAFFIERO";

const PANEL_STYLES = `
:host {
  --bg: #f4f7fa;
  --surface: #ffffff;
  --surface-subtle: #f8fafc;
  --surface-muted: #f1f5f9;
  --border: #e5ecf3;
  --border-strong: #cbd5e1;
  --ink: #0f172a;
  --ink-secondary: #334155;
  --ink-muted: #64748b;
  --navy: #00365b;
  --navy-soft: #edf4f9;
  --teal: #009da8;
  --teal-soft: #eaf9fa;
  --emerald: #006e60;
  --emerald-hover: #00574c;
  --emerald-soft: #effbf7;
  --emerald-border: #99e5d0;
  --danger: #dc2626;
  --danger-soft: #fef2f2;
  --danger-border: #fecaca;
  --header-h: 60px;
  --radius-sm: 11px;
  --radius: 18px;
  --radius-lg: 22px;
  --shadow-card: 0 1px 2px rgba(0, 54, 91, 0.04), 0 10px 28px -8px rgba(0, 54, 91, 0.08);
  --shadow-card-hover: 0 2px 6px rgba(0, 54, 91, 0.06), 0 14px 32px -10px rgba(0, 54, 91, 0.12);
  --shadow-lg: 0 24px 56px -12px rgba(15, 23, 42, 0.24);

  display: block;
  width: 100%;
  height: 100%;
  min-height: 100dvh;
  background:
    radial-gradient(circle at 92% 4%, rgba(0, 157, 168, 0.09), transparent 36%),
    radial-gradient(circle at 8% 18%, rgba(0, 54, 91, 0.05), transparent 34%),
    linear-gradient(180deg, #eff5fa 0%, #f6f9fc 48%, #edf3f8 100%);
  color: var(--ink);
  font-family: "Inter", -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
  font-size: 14px;
  line-height: 1.45;
  -webkit-font-smoothing: antialiased;
  overflow-y: auto;
  overflow-x: hidden;
  -webkit-overflow-scrolling: touch;
  box-sizing: border-box;
}

*,
*::before,
*::after {
  box-sizing: border-box;
}

img {
  display: block;
  max-width: 100%;
}

button,
input,
textarea,
select {
  font: inherit;
}

button:focus-visible,
input:focus-visible,
textarea:focus-visible,
select:focus-visible,
summary:focus-visible {
  outline: 2px solid var(--teal);
  outline-offset: 2px;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}

.is-hidden {
  display: none !important;
}

/* ==========================================================================
   MINIMAL SINGLE-ROW STICKY HEADER
   ========================================================================== */
.top-header {
  position: sticky;
  top: 0;
  z-index: 60;
  height: var(--header-h);
  background: rgba(255, 255, 255, 0.88);
  backdrop-filter: blur(18px);
  -webkit-backdrop-filter: blur(18px);
  border-bottom: 1px solid rgba(214, 228, 240, 0.9);
  box-shadow: 0 4px 18px -8px rgba(0, 54, 91, 0.1);
}

.top-header::before {
  content: "";
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 3px;
  background: linear-gradient(90deg, #00365b 0%, #009da8 55%, #007d6d 100%);
}

.top-header-inner {
  max-width: 1160px;
  height: 100%;
  margin: 0 auto;
  padding: 0 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.brand-group {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.ha-menu-btn {
  display: none;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 10px;
  border: 1px solid var(--border);
  background: var(--surface);
  color: var(--navy);
  cursor: pointer;
  flex-shrink: 0;
  padding: 0;
  transition: background 0.14s ease, border-color 0.14s ease;
}

.ha-menu-btn:hover {
  background: var(--navy-soft);
  border-color: var(--border-strong);
}

.ha-menu-btn.show-menu {
  display: inline-flex;
}

.brand-thumb {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  object-fit: cover;
  border: 1px solid var(--border);
  background: var(--surface);
  flex-shrink: 0;
}

.brand-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--navy);
  letter-spacing: -0.02em;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

/* ==========================================================================
   BUTTONS
   ========================================================================== */
.btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  height: 38px;
  padding: 0 15px;
  border-radius: 999px;
  border: 1px solid transparent;
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
  transition: background 0.16s ease, border-color 0.16s ease, color 0.16s ease, transform 0.1s ease, box-shadow 0.16s ease;
}

.btn:active {
  transform: scale(0.97);
}

.btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.btn-sm {
  height: 34px;
  padding: 0 12px;
  font-size: 12.5px;
  border-radius: 10px;
}

.btn-full {
  width: 100%;
  height: 44px;
  font-size: 14px;
  border-radius: 12px;
}

.btn-primary {
  background: linear-gradient(135deg, #007d6d 0%, #005c50 100%);
  color: #ffffff;
  box-shadow: 0 2px 8px rgba(0, 110, 96, 0.24);
}

.btn-primary:hover:not(:disabled) {
  background: linear-gradient(135deg, #006d5f 0%, #004e44 100%);
  box-shadow: 0 4px 14px rgba(0, 110, 96, 0.3);
}

.btn-outline {
  background: var(--surface);
  color: var(--ink-secondary);
  border-color: var(--border);
}

.btn-outline:hover:not(:disabled) {
  background: var(--surface-subtle);
  border-color: var(--border-strong);
  color: var(--navy);
}

.btn-danger-soft {
  background: var(--danger-soft);
  color: var(--danger);
  border-color: var(--danger-border);
}

.btn-danger-soft:hover:not(:disabled) {
  background: #fee2e2;
}

.btn-mini {
  height: 28px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid var(--border);
  background: var(--surface);
  color: var(--ink-secondary);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.14s ease;
}

.btn-mini-danger:hover {
  border-color: var(--danger-border);
  color: var(--danger);
  background: var(--danger-soft);
}

/* ==========================================================================
   LOADING STATE
   ========================================================================== */
.loading-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 64px 20px;
  color: var(--ink-muted);
  font-weight: 600;
}

.spinner {
  width: 28px;
  height: 28px;
  border: 3px solid var(--border);
  border-top-color: var(--emerald);
  border-radius: 50%;
  animation: spin 0.75s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

/* ==========================================================================
   2-COLUMN DESKTOP / 1-COLUMN MOBILE WORKSPACE
   ========================================================================== */
.app-shell {
  max-width: 1160px;
  margin: 0 auto;
  padding: 22px 20px 88px;
}

.workspace-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 368px;
  gap: 22px;
  align-items: start;
}

/* ==========================================================================
   CATALOG ORGANIZED BY CATEGORY (NO COUNT CLUTTER)
   ========================================================================== */
.catalog-column {
  min-width: 0;
}

.category-section {
  background: var(--surface);
  border: 1px solid rgba(218, 230, 242, 0.95);
  border-radius: var(--radius);
  margin-bottom: 16px;
  overflow: hidden;
  box-shadow: var(--shadow-card);
  transition: border-color 0.18s ease, box-shadow 0.18s ease;
}

.category-section:hover {
  border-color: rgba(188, 212, 232, 0.95);
  box-shadow: var(--shadow-card-hover);
}

.category-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 15px 18px;
  background: linear-gradient(180deg, #ffffff 0%, #f7fbfe 100%);
  cursor: pointer;
  list-style: none;
  user-select: none;
  transition: background 0.16s ease;
}

.category-header::-webkit-details-marker {
  display: none;
}

.category-header:hover {
  background: var(--navy-soft);
}

.category-section[open] > .category-header {
  border-bottom: 1px solid var(--border);
}

.category-header-left {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
  flex: 1;
}

.category-header-left img {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  object-fit: cover;
  border: 1px solid var(--border);
  background: var(--surface);
  flex-shrink: 0;
}

.category-header h2 {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: var(--navy);
  letter-spacing: -0.015em;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.category-chevron {
  color: var(--ink-muted);
  flex-shrink: 0;
  transition: transform 0.2s ease, color 0.15s ease;
}

.category-section:not([open]) .category-chevron {
  transform: rotate(-90deg);
}

/* Product list rows */
.product-grid {
  display: flex;
  flex-direction: column;
}

.product-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 14px 18px;
  border-bottom: 1px solid #eef3f8;
  background: var(--surface);
  transition: background 0.15s ease, box-shadow 0.15s ease;
}

.product-card:last-child {
  border-bottom: none;
}

.product-card:hover {
  background: #fbfdff;
}

.product-card.selected {
  background: var(--emerald-soft);
  box-shadow: inset 4px 0 0 var(--emerald);
}

.product-main {
  min-width: 0;
  flex: 1;
}

.product-name {
  margin: 0 0 5px;
  font-size: 14.5px;
  font-weight: 600;
  color: var(--ink);
  line-height: 1.3;
  letter-spacing: -0.01em;
}

.product-meta-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 8px;
  font-size: 12.5px;
  color: var(--ink-muted);
}

.ref-badge {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 11.5px;
  font-weight: 700;
  color: var(--navy);
  background: var(--navy-soft);
  padding: 2px 8px;
  border-radius: 6px;
}

.product-detail {
  color: var(--ink-secondary);
  font-size: 12.5px;
}

.copy-gtin-btn {
  display: inline-flex;
  align-items: center;
  border: 1px solid var(--border);
  background: var(--surface);
  color: var(--ink-muted);
  border-radius: 6px;
  padding: 2px 7px;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 11px;
  font-weight: 500;
  cursor: pointer;
  transition: border-color 0.14s ease, color 0.14s ease, background 0.14s ease;
}

.copy-gtin-btn:hover {
  border-color: var(--teal);
  color: var(--navy);
  background: var(--teal-soft);
}

.product-controls {
  flex-shrink: 0;
}

/* MODERN PILL QUANTITY STEPPER */
.qty-stepper {
  display: inline-flex;
  align-items: center;
  height: 36px;
  padding: 2px;
  background: var(--surface-muted);
  border: 1px solid var(--border);
  border-radius: 999px;
  transition: border-color 0.16s ease, background 0.16s ease, box-shadow 0.16s ease;
}

.product-card.selected .qty-stepper {
  background: #ffffff;
  border-color: var(--emerald);
  box-shadow: 0 2px 8px rgba(0, 110, 96, 0.12);
}

.qty-stepper button {
  width: 30px;
  height: 30px;
  border-radius: 999px;
  border: none;
  background: transparent;
  color: var(--navy);
  font-size: 16px;
  font-weight: 600;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: background 0.14s ease, color 0.14s ease, transform 0.08s ease;
}

.qty-stepper button:hover {
  background: #e2e8f0;
}

.qty-stepper button:active {
  transform: scale(0.92);
}

.product-card.selected .qty-stepper button[data-inc],
.cart-item .qty-stepper button[data-cart-inc] {
  background: var(--emerald);
  color: #ffffff;
}

.product-card.selected .qty-stepper button[data-inc]:hover,
.cart-item .qty-stepper button[data-cart-inc]:hover {
  background: var(--emerald-hover);
}

.qty-stepper input {
  width: 36px;
  height: 100%;
  border: none;
  background: transparent;
  text-align: center;
  font-size: 13.5px;
  font-weight: 700;
  color: var(--ink);
  font-variant-numeric: tabular-nums;
  outline: none;
  -moz-appearance: textfield;
}

.qty-stepper input::-webkit-outer-spin-button,
.qty-stepper input::-webkit-inner-spin-button {
  -webkit-appearance: none;
  margin: 0;
}

/* ==========================================================================
   RIGHT STICKY ORDER PANEL
   ========================================================================== */
.sidebar-panel {
  position: sticky;
  top: calc(var(--header-h) + 22px);
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-width: 0;
}

.card-box {
  background: var(--surface);
  border: 1px solid rgba(218, 230, 242, 0.95);
  border-radius: var(--radius);
  padding: 18px;
  box-shadow: var(--shadow-card);
  min-width: 0;
}

.order-sidebar-card {
  position: relative;
  overflow: hidden;
  padding-top: 22px;
}

.order-sidebar-card::before {
  content: "";
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 4px;
  background: linear-gradient(90deg, #00365b 0%, #009da8 58%, #007d6d 100%);
}

.order-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 14px;
}

.card-title {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.card-title h2 {
  margin: 0;
  font-size: 15.5px;
  font-weight: 700;
  color: var(--navy);
  letter-spacing: -0.015em;
}

.cart-stats-pill {
  font-size: 12px;
  font-weight: 600;
  color: var(--emerald);
  background: var(--emerald-soft);
  border: 1px solid var(--emerald-border);
  border-radius: 999px;
  padding: 2px 9px;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.cart-stats-pill.is-empty {
  color: var(--ink-muted);
  background: var(--surface-muted);
  border-color: var(--border);
}

.cart-list {
  max-height: 270px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-right: 2px;
}

.cart-empty {
  text-align: center;
  padding: 22px 14px;
  color: var(--ink-muted);
  font-size: 13px;
  background: var(--surface-subtle);
  border: 1px dashed var(--border-strong);
  border-radius: 12px;
}

.cart-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 9px 10px 9px 12px;
  border-radius: 12px;
  background: var(--surface-subtle);
  border: 1px solid var(--border);
  min-width: 0;
}

.cart-item-info {
  min-width: 0;
  flex: 1;
}

.cart-item-info strong {
  display: block;
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cart-item-info span {
  display: block;
  font-size: 11px;
  color: var(--ink-muted);
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cart-item .qty-stepper {
  height: 32px;
  background: var(--surface);
}

.cart-item .qty-stepper button {
  width: 26px;
  height: 26px;
  font-size: 14px;
}

.cart-item .qty-stepper input {
  width: 30px;
  font-size: 12.5px;
}

.sidebar-divider {
  height: 1px;
  background: var(--border);
  margin: 16px 0;
}

.form-grid-2 {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.form-group {
  margin-bottom: 12px;
}

.form-group label {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: var(--ink-secondary);
  margin-bottom: 5px;
}

.form-group input,
.form-group textarea,
.form-group select {
  width: 100%;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  padding: 9px 11px;
  font-size: 13.5px;
  color: var(--ink);
  background: var(--surface-subtle);
  transition: border-color 0.15s ease, background 0.15s ease, box-shadow 0.15s ease;
}

.form-group input:focus,
.form-group textarea:focus,
.form-group select:focus {
  border-color: var(--teal);
  background: var(--surface);
  box-shadow: 0 0 0 3px rgba(0, 157, 168, 0.12);
  outline: none;
}

.action-stack {
  display: flex;
  flex-direction: column;
  gap: 9px;
  margin-top: 6px;
}

.action-row-3 {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 7px;
}

/* ==========================================================================
   COLLAPSIBLE HISTORY
   ========================================================================== */
.history-details {
  padding: 0;
  overflow: hidden;
}

.history-summary {
  list-style: none;
  cursor: pointer;
  padding: 13px 18px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 14px;
  font-weight: 700;
  color: var(--navy);
  user-select: none;
}

.history-summary::-webkit-details-marker {
  display: none;
}

.history-chevron {
  transition: transform 0.2s ease;
  color: var(--ink-muted);
}

.history-details[open] .history-chevron {
  transform: rotate(180deg);
}

.history-list {
  padding: 12px 16px 14px;
  border-top: 1px solid var(--border);
}

.history-item {
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 10px 12px;
  background: var(--surface-subtle);
  margin-bottom: 8px;
}

.history-item:last-child {
  margin-bottom: 0;
}

.history-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 12px;
  font-weight: 600;
  color: var(--navy);
  margin-bottom: 3px;
}

.history-meta {
  font-size: 11.5px;
  color: var(--ink-muted);
  margin-bottom: 8px;
}

.history-actions {
  display: flex;
  gap: 6px;
}

/* ==========================================================================
   CONFIGURATION MODAL
   ========================================================================== */
.modal-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
  backdrop-filter: blur(6px);
  display: none;
  align-items: center;
  justify-content: center;
  padding: 16px;
  z-index: 120;
}

.modal-backdrop.open {
  display: flex;
}

.config-modal-card {
  width: 100%;
  max-width: 680px;
  max-height: 88vh;
  background: var(--surface);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border: 1px solid var(--border);
}

.modal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 20px;
  border-bottom: 1px solid var(--border);
}

.modal-header h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--navy);
}

.btn-close-modal {
  width: 34px;
  height: 34px;
  border-radius: 999px;
  border: 1px solid var(--border);
  background: var(--surface-subtle);
  color: var(--ink-secondary);
  font-size: 14px;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: background 0.12s ease, color 0.12s ease;
}

.btn-close-modal:hover {
  background: var(--surface-muted);
  color: var(--ink);
}

.config-tabs {
  display: flex;
  gap: 6px;
  padding: 10px 20px 0;
  border-bottom: 1px solid var(--border);
  background: var(--surface-subtle);
}

.config-tab {
  border: none;
  background: transparent;
  padding: 9px 14px;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink-muted);
  cursor: pointer;
  border-bottom: 2px solid transparent;
  margin-bottom: -1px;
  transition: color 0.14s ease, border-color 0.14s ease;
}

.config-tab:hover {
  color: var(--navy);
}

.config-tab.active {
  color: var(--navy);
  border-bottom-color: var(--emerald);
}

.config-body {
  padding: 18px 20px 20px;
  overflow-y: auto;
  flex: 1;
}

.config-tab-panel {
  display: none;
}

.config-tab-panel.active {
  display: block;
}

.cfg-form-card {
  background: var(--surface-subtle);
  border: 1px solid var(--border);
  border-radius: 14px;
  padding: 15px;
  margin-bottom: 14px;
}

.cfg-form-header {
  margin-bottom: 12px;
}

.cfg-form-header strong {
  font-size: 14px;
  color: var(--navy);
}

.cfg-form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.cfg-form-grid .form-group {
  margin-bottom: 0;
}

.cfg-span-2 {
  grid-column: span 2;
}

.cfg-form-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 14px;
}

.cfg-list-toolbar {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 10px;
}

.cfg-vis-filters {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.cfg-filter-chip {
  height: 30px;
  padding: 0 11px;
  border-radius: 999px;
  border: 1px solid var(--border);
  background: var(--surface);
  color: var(--ink-secondary);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.14s ease;
}

.cfg-filter-chip:hover {
  border-color: var(--border-strong);
  color: var(--navy);
}

.cfg-filter-chip.active {
  background: var(--navy);
  border-color: var(--navy);
  color: #ffffff;
}

.cfg-cat-group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 6px 4px 4px;
  margin-top: 8px;
}

.cfg-cat-group-head:first-child {
  margin-top: 0;
}

.cfg-cat-group-title {
  font-size: 12px;
  font-weight: 700;
  color: var(--navy);
  text-transform: uppercase;
  letter-spacing: 0.03em;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cfg-cat-toggle-btn {
  height: 26px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid var(--border);
  background: var(--surface-subtle);
  color: var(--ink-secondary);
  font-size: 11.5px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
  flex-shrink: 0;
  transition: all 0.14s ease;
}

.cfg-cat-toggle-btn:hover {
  border-color: var(--navy);
  color: var(--navy);
  background: var(--navy-soft);
}

.search-box {
  position: relative;
  width: 100%;
}

.search-icon {
  position: absolute;
  left: 12px;
  top: 50%;
  transform: translateY(-50%);
  color: var(--ink-muted);
  pointer-events: none;
}

.search-box input {
  width: 100%;
  height: 38px;
  padding: 0 12px 0 36px;
  border-radius: 10px;
  border: 1px solid var(--border);
  background: var(--surface-subtle);
  color: var(--ink);
  font-size: 13.5px;
}

.search-box input:focus {
  border-color: var(--teal);
  background: var(--surface);
  box-shadow: 0 0 0 3px rgba(0, 157, 168, 0.12);
  outline: none;
}

.cfg-product-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 290px;
  overflow-y: auto;
  padding-right: 4px;
}

.cfg-product-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 12px;
  transition: opacity 0.15s ease, background 0.15s ease, border-color 0.15s ease;
}

.cfg-product-item.is-hidden-item {
  background: var(--surface-subtle);
  border-style: dashed;
  opacity: 0.72;
}

.cfg-product-item.is-hidden-item .cfg-product-title {
  color: var(--ink-muted);
  text-decoration: line-through;
}

.btn-vis-shown {
  background: var(--emerald-soft);
  color: var(--emerald);
  border-color: var(--emerald-border);
}

.btn-vis-shown:hover:not(:disabled) {
  background: #dff7ef;
}

.btn-vis-hidden {
  background: var(--surface-muted);
  color: var(--ink-muted);
  border-color: var(--border-strong);
}

.btn-vis-hidden:hover:not(:disabled) {
  background: #e2e8f0;
  color: var(--navy);
}

.cfg-product-info {
  min-width: 0;
}

.cfg-product-title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
}

.cfg-product-meta {
  font-size: 11.5px;
  color: var(--ink-muted);
  margin-top: 2px;
}

.cfg-product-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
  flex-wrap: wrap;
}

.cfg-footer-bar {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid var(--border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
}

.cfg-backup-box {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 14px;
  padding: 14px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.cfg-backup-box strong {
  font-size: 13.5px;
  color: var(--navy);
}

.cfg-backup-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.file-upload-btn {
  position: relative;
  overflow: hidden;
}

/* ==========================================================================
   TOAST
   ========================================================================== */
.toast {
  position: fixed;
  bottom: 24px;
  left: 50%;
  transform: translateX(-50%) translateY(16px);
  background: var(--ink);
  color: #ffffff;
  padding: 10px 18px;
  border-radius: 999px;
  font-size: 13px;
  font-weight: 600;
  box-shadow: var(--shadow-lg);
  opacity: 0;
  pointer-events: none;
  transition: opacity 0.18s ease, transform 0.18s ease;
  z-index: 200;
}

.toast.show {
  opacity: 1;
  transform: translateX(-50%) translateY(0);
}

/* MOBILE STICKY BAR */
.mobile-sticky-bar {
  display: none;
}

/* ==========================================================================
   MOBILE-FIRST RESPONSIVE (<= 959px)
   ========================================================================== */
@media (max-width: 959px) {
  :host {
    --header-h: 56px;
  }

  .top-header-inner {
    padding: 0 12px;
  }

  .ha-menu-btn {
    display: inline-flex;
  }

  .brand-thumb {
    width: 30px;
    height: 30px;
    border-radius: 8px;
  }

  .brand-title {
    font-size: 15.5px;
  }

  .btn-desktop-only {
    display: none !important;
  }

  .header-actions .btn {
    height: 36px;
    padding: 0 12px;
    font-size: 13px;
  }

  .app-shell {
    padding: 14px 12px calc(92px + env(safe-area-inset-bottom));
  }

  .workspace-grid {
    grid-template-columns: minmax(0, 1fr);
    gap: 14px;
  }

  .app-shell[data-mobile-view="catalog"] .sidebar-panel {
    display: none;
  }

  .app-shell[data-mobile-view="cart"] .catalog-column {
    display: none;
  }

  .sidebar-panel {
    position: static;
    width: 100%;
    max-width: 100%;
  }

  .card-box {
    width: 100%;
    max-width: 100%;
    padding: 15px;
  }

  .category-section {
    margin-bottom: 12px;
    border-radius: 14px;
  }

  .category-header {
    padding: 13px 14px;
  }

  .category-header-left img {
    width: 30px;
    height: 30px;
  }

  .category-header h2 {
    font-size: 14px;
  }

  .product-card {
    flex-direction: column;
    align-items: stretch;
    gap: 10px;
    padding: 13px 14px;
  }

  .product-name {
    font-size: 14.5px;
  }

  .product-controls {
    display: flex;
    justify-content: flex-end;
  }

  .qty-stepper {
    height: 40px;
  }

  .qty-stepper button {
    width: 36px;
    height: 34px;
    font-size: 18px;
  }

  .qty-stepper input {
    width: 42px;
    font-size: 15px;
  }

  .cart-item .qty-stepper {
    height: 34px;
  }

  .cart-item .qty-stepper button {
    width: 30px;
    height: 28px;
    font-size: 15px;
  }

  .cart-item .qty-stepper input {
    width: 34px;
    font-size: 14px;
  }

  .form-group input,
  .form-group textarea,
  .form-group select,
  .search-box input {
    font-size: 16px;
    min-height: 42px;
  }

  .form-grid-2,
  .cfg-form-grid {
    grid-template-columns: 1fr;
  }

  .cfg-span-2 {
    grid-column: span 1;
  }

  .cfg-product-item {
    flex-direction: column;
    align-items: stretch;
    gap: 8px;
  }

  .cfg-product-actions {
    justify-content: flex-end;
  }

  /* Bottom sheet modal on mobile */
  .modal-backdrop {
    padding: 0;
    align-items: flex-end;
  }

  .config-modal-card {
    max-width: 100%;
    max-height: 92dvh;
    border-radius: 20px 20px 0 0;
  }

  .toast {
    bottom: calc(84px + env(safe-area-inset-bottom));
    max-width: calc(100vw - 24px);
    text-align: center;
  }

  .mobile-sticky-bar {
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    background: rgba(255, 255, 255, 0.94);
    backdrop-filter: blur(14px);
    -webkit-backdrop-filter: blur(14px);
    border-top: 1px solid var(--border);
    padding: 10px 14px calc(10px + env(safe-area-inset-bottom));
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    box-shadow: 0 -6px 22px rgba(15, 23, 42, 0.08);
    z-index: 90;
  }

  .mobile-view-btn {
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    justify-content: center;
    min-height: 46px;
    padding: 6px 14px;
    border-radius: 12px;
    border: 1px solid var(--border);
    background: var(--surface-subtle);
    cursor: pointer;
    text-align: left;
    transition: background 0.14s ease, border-color 0.14s ease;
  }

  .mobile-view-btn.active-cart {
    background: var(--navy-soft);
    border-color: #c5d9ea;
  }

  .mobile-bar-label {
    font-size: 11px;
    color: var(--ink-muted);
    font-weight: 600;
    line-height: 1.2;
  }

  .mobile-bar-stats {
    font-size: 13.5px;
    font-weight: 700;
    color: var(--navy);
    line-height: 1.25;
  }

  .mobile-pdf-btn {
    height: 46px;
    padding: 0 16px;
    font-size: 13.5px;
    border-radius: 12px;
    flex-shrink: 0;
  }
}
`;

const PANEL_TEMPLATE = `
  <header class="top-header">
    <div class="top-header-inner">
      <div class="brand-group">
        <button type="button" class="ha-menu-btn" id="btnHaMenu" aria-label="Menu Home Assistant">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <line x1="3" y1="6" x2="21" y2="6" />
            <line x1="3" y1="12" x2="21" y2="12" />
            <line x1="3" y1="18" x2="21" y2="18" />
          </svg>
        </button>
        <img src="${STATIC_BASE}/assets/cat-pouch.jpg" alt="" class="brand-thumb" width="34" height="34" />
        <span class="brand-title" id="brandTitle">Commande Stomie</span>
      </div>

      <div class="header-actions">
        <button type="button" class="btn btn-outline" id="btnOpenConfig" aria-label="Configuration">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <circle cx="12" cy="12" r="3" />
            <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9c.26.6.85 1 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1Z" />
          </svg>
          <span>Config</span>
        </button>
        <button type="button" class="btn btn-primary btn-desktop-only" id="btnHeaderPdf">
          <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
            <polyline points="14 2 14 8 20 8" />
            <path d="M12 18v-6" />
            <path d="m9 15 3 3 3-3" />
          </svg>
          <span>PDF Pharmacie</span>
        </button>
      </div>
    </div>
  </header>

  <div class="app-shell" id="appShell" data-mobile-view="catalog">
    <div class="loading-box" id="loadingBox">
      <div class="spinner"></div>
      <span>Chargement de la base de données…</span>
    </div>

    <main class="workspace-grid is-hidden" id="workspaceGrid">
      <section class="catalog-column" aria-label="Catalogue matériel">
        <div id="catalogContainer"></div>
      </section>

      <aside class="sidebar-panel" id="orderSidebar" aria-label="Bon de commande">
        <section class="card-box order-sidebar-card">
          <div class="order-header">
            <div class="card-title">
              <h2>Bon de Commande</h2>
              <span class="cart-stats-pill is-empty" id="cartStats">Vide</span>
            </div>
            <button type="button" class="btn-mini btn-mini-danger is-hidden" id="btnClearCart" title="Vider le panier">Vider</button>
          </div>

          <div class="cart-list" id="cartList"></div>

          <div class="sidebar-divider"></div>

          <div class="sidebar-fields">
            <div class="form-group">
              <label for="patientName">Patient</label>
              <input type="text" id="patientName" value="${DEFAULT_PATIENT_NAME}" placeholder="Nom et Prénom" />
            </div>

            <div class="form-group">
              <label for="orderNotes">Consignes</label>
              <textarea id="orderNotes" rows="2" placeholder="Précisions pour la pharmacie…"></textarea>
            </div>
          </div>

          <div class="action-stack">
            <button type="button" class="btn btn-primary btn-full" id="btnDownloadPdf">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
                <polyline points="14 2 14 8 20 8" />
                <path d="M12 18v-6" />
                <path d="m9 15 3 3 3-3" />
              </svg>
              <span>Télécharger PDF Pharmacie</span>
            </button>
            <div class="action-row-3">
              <button type="button" class="btn btn-outline btn-sm" id="btnPrintPdf">Imprimer</button>
              <button type="button" class="btn btn-outline btn-sm" id="btnCopyText">Copier</button>
              <button type="button" class="btn btn-outline btn-sm" id="btnSendEmail">E-mail</button>
            </div>
          </div>
        </section>

        <details class="card-box history-details">
          <summary class="history-summary">
            <span>Historique</span>
            <svg class="history-chevron" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <polyline points="6 9 12 15 18 9" />
            </svg>
          </summary>
          <div id="historyList" class="history-list"></div>
        </details>
      </aside>
    </main>
  </div>

  <nav class="mobile-sticky-bar" aria-label="Navigation mobile">
    <button type="button" class="mobile-view-btn" id="btnMobileToggleView">
      <span class="mobile-bar-label" id="mobileToggleLabel">Voir le panier ▸</span>
      <span id="mobileCartStats" class="mobile-bar-stats">Panier vide</span>
    </button>
    <button type="button" class="btn btn-primary mobile-pdf-btn" id="btnMobileDownloadPdf">
      <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
        <polyline points="14 2 14 8 20 8" />
        <path d="M12 18v-6" />
        <path d="m9 15 3 3 3-3" />
      </svg>
      <span>PDF Pharmacie</span>
    </button>
  </nav>

  <div class="modal-backdrop" id="configModal" role="dialog" aria-modal="true" aria-labelledby="configModalTitle">
    <div class="modal-card config-modal-card">
      <div class="modal-header">
        <h2 id="configModalTitle">Configuration</h2>
        <button type="button" class="btn-close-modal" id="btnCloseConfig" aria-label="Fermer">✕</button>
      </div>

      <div class="config-tabs" role="tablist" aria-label="Sections de configuration">
        <button type="button" class="config-tab active" data-config-tab="catalog" role="tab" aria-selected="true">
          Catalogue
        </button>
        <button type="button" class="config-tab" data-config-tab="settings" role="tab" aria-selected="false">
          Infos &amp; Pharmacie
        </button>
      </div>

      <div class="config-body">
        <section class="config-tab-panel active" data-config-panel="catalog">
          <form id="configProdForm" class="cfg-form-card">
            <input type="hidden" id="cfgProdId" value="" />
            <div class="cfg-form-header">
              <strong id="cfgFormTitle">Ajouter un produit</strong>
            </div>

            <div class="cfg-form-grid">
              <div class="form-group">
                <label for="cfgProdCategory">Catégorie</label>
                <select id="cfgProdCategory">
                  <option value="Mio Click 50mm - Poches fermées">Mio Click 50mm - Poches fermées</option>
                  <option value="Mio Click 50mm - Supports">Mio Click 50mm - Supports</option>
                  <option value="Brava® Support Plus">Brava® Support Plus</option>
                  <option value="Brava® - Prévenir les fuites">Brava® - Prévenir les fuites</option>
                  <option value="Brava® - Protéger la peau">Brava® - Protéger la peau</option>
                  <option value="Brava® - Faciliter le quotidien">Brava® - Faciliter le quotidien</option>
                  <option value="Autres & Compresses">Autres &amp; Compresses</option>
                </select>
              </div>

              <div class="form-group">
                <label for="cfgProdName">Nom *</label>
                <input type="text" id="cfgProdName" required placeholder="Ex : Poche fermée grise Maxi" />
              </div>

              <div class="form-group cfg-span-2">
                <label for="cfgProdDetail">Format / Conditionnement</label>
                <input type="text" id="cfgProdDetail" placeholder="Ex : Anneau 50mm · Boîte de 30" />
              </div>

              <div class="form-group">
                <label for="cfgProdRef">Référence</label>
                <input type="text" id="cfgProdRef" placeholder="Ex : 114139" />
              </div>

              <div class="form-group">
                <label for="cfgProdGtin">GTIN / CIP</label>
                <input type="text" id="cfgProdGtin" placeholder="Ex : 5701780170079" />
              </div>
            </div>

            <div class="cfg-form-actions">
              <button type="submit" class="btn btn-primary btn-sm" id="btnCfgSaveProd">
                + Ajouter au catalogue
              </button>
              <button type="button" class="btn btn-outline btn-sm is-hidden" id="btnCfgCancelEdit">
                Annuler
              </button>
            </div>
          </form>

          <div class="cfg-list-toolbar">
            <div class="search-box">
              <svg class="search-icon" width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <circle cx="11" cy="11" r="8" />
                <path d="m21 21-4.3-4.3" />
              </svg>
              <input type="search" id="cfgSearchInput" placeholder="Filtrer dans la configuration…" autocomplete="off" />
            </div>
            <div class="cfg-vis-filters" role="group" aria-label="Filtrer par visibilité">
              <button type="button" class="cfg-filter-chip active" data-cfg-vis-filter="all">Tous</button>
              <button type="button" class="cfg-filter-chip" data-cfg-vis-filter="visible">Visibles</button>
              <button type="button" class="cfg-filter-chip" data-cfg-vis-filter="hidden">Masqués</button>
            </div>
          </div>

          <div class="cfg-product-list" id="cfgProductList"></div>

          <div class="cfg-footer-bar">
            <button type="button" class="btn btn-outline btn-sm is-hidden" id="btnShowAllProducts">
              Tout afficher
            </button>
            <button type="button" class="btn btn-danger-soft btn-sm" id="btnResetCatalog">
              ↺ Restaurer le catalogue d'origine
            </button>
          </div>
        </section>

        <section class="config-tab-panel" data-config-panel="settings">
          <div class="cfg-form-card">
            <div class="cfg-form-header">
              <strong>Coordonnées par défaut</strong>
            </div>

            <div class="form-group">
              <label for="cfgPatientName">Patient</label>
              <input type="text" id="cfgPatientName" value="${DEFAULT_PATIENT_NAME}" placeholder="Nom et Prénom" />
            </div>

            <div class="form-grid-2">
              <div class="form-group">
                <label for="cfgPharmacyName">Pharmacie</label>
                <input type="text" id="cfgPharmacyName" placeholder="Pharmacie Centrale" />
              </div>
              <div class="form-group">
                <label for="cfgPharmacyEmail">E-mail pharmacie</label>
                <input type="email" id="cfgPharmacyEmail" placeholder="commande@pharmacie.fr" />
              </div>
            </div>

            <div class="form-group">
              <label for="cfgOrderNotes">Consignes par défaut</label>
              <textarea id="cfgOrderNotes" rows="3" placeholder="Retrait vendredi matin…"></textarea>
            </div>

            <div class="cfg-form-actions">
              <button type="button" class="btn btn-primary btn-sm" id="btnCfgSaveDefaults">
                ✓ Enregistrer
              </button>
            </div>
          </div>

          <div class="cfg-backup-box">
            <strong>Sauvegarde JSON</strong>
            <div class="cfg-backup-actions">
              <button type="button" class="btn btn-outline btn-sm" id="btnExportConfig">
                Exporter JSON
              </button>
              <label class="btn btn-outline btn-sm file-upload-btn" for="cfgImportFile">
                Importer JSON
                <input type="file" id="cfgImportFile" accept="application/json,.json" class="sr-only" />
              </label>
            </div>
          </div>
        </section>
      </div>
    </div>
  </div>

  <div id="toast" class="toast" role="status" aria-live="polite"></div>
`;

function escapeHtml(text) {
  return String(text ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

class CommandeStomiePanel extends HTMLElement {
  constructor() {
    super();
    this.attachShadow({ mode: "open" });

    this._hass = null;
    this._narrow = false;
    this._panel = null;
    this._initialized = false;
    this._loaded = false;
    this._loading = false;
    this._isSubmittingOrder = false;

    this._categories = [];
    this._catalog = [];
    this._quantities = {};
    this._profile = {
      patientName: DEFAULT_PATIENT_NAME,
      pharmacyName: "",
      pharmacyEmail: "",
      notes: ""
    };
    this._orderHistory = [];

    this._collapsedCategories = new Set();
    this._mobileView = "catalog";
    this._cfgSearchQuery = "";
    this._cfgVisFilter = "all";

    this._cartChain = Promise.resolve();
    this._profileSaveTimer = null;
    this._toastTimer = null;

    this._onKeyDown = (e) => {
      if (e.key === "Escape" && this._el("configModal")?.classList.contains("open")) {
        this._closeConfigModal();
      }
    };

    this._onVisibilityChange = () => {
      if (document.visibilityState === "visible" && this._hass && this._loaded) {
        const modalOpen = this._el("configModal")?.classList.contains("open");
        const activeTag = this.shadowRoot?.activeElement?.tagName;
        if (!modalOpen && activeTag !== "INPUT" && activeTag !== "TEXTAREA") {
          this._loadState(true);
        }
      }
    };
  }

  set hass(hass) {
    this._hass = hass;
    this._updateMenuButtonVisibility();
    if (this._initialized && !this._loaded && !this._loading && hass) {
      this._loadState(false);
    }
  }

  set narrow(narrow) {
    this._narrow = Boolean(narrow);
    this._updateMenuButtonVisibility();
  }

  set panel(panel) {
    this._panel = panel;
    const titleEl = this._el("brandTitle");
    if (titleEl && panel?.title) {
      titleEl.textContent = panel.title;
    }
  }

  connectedCallback() {
    if (!this._initialized) {
      this._renderShell();
      this._bindEvents();
      this._initialized = true;
    }
    const titleEl = this._el("brandTitle");
    if (titleEl && this._panel?.title) {
      titleEl.textContent = this._panel.title;
    }
    document.addEventListener("keydown", this._onKeyDown);
    document.addEventListener("visibilitychange", this._onVisibilityChange);
    this._updateMenuButtonVisibility();
    if (this._hass && !this._loading) {
      this._loadState(this._loaded);
    }
  }

  disconnectedCallback() {
    document.removeEventListener("keydown", this._onKeyDown);
    document.removeEventListener("visibilitychange", this._onVisibilityChange);
    clearTimeout(this._profileSaveTimer);
    clearTimeout(this._toastTimer);
  }

  _el(id) {
    return this.shadowRoot ? this.shadowRoot.getElementById(id) : null;
  }

  _renderShell() {
    const style = document.createElement("style");
    style.textContent = PANEL_STYLES;
    this.shadowRoot.innerHTML = "";
    this.shadowRoot.appendChild(style);

    const wrapper = document.createElement("div");
    wrapper.innerHTML = PANEL_TEMPLATE;
    while (wrapper.firstChild) {
      this.shadowRoot.appendChild(wrapper.firstChild);
    }
  }

  _updateMenuButtonVisibility() {
    const btn = this._el("btnHaMenu");
    if (!btn) return;
    const alwaysHidden = this._hass?.dockedSidebar === "always_hidden";
    btn.classList.toggle("show-menu", this._narrow || alwaysHidden);
  }

  _showToast(message) {
    const elToast = this._el("toast");
    if (!elToast) return;
    elToast.textContent = message;
    elToast.classList.add("show");
    clearTimeout(this._toastTimer);
    this._toastTimer = setTimeout(() => elToast.classList.remove("show"), 2600);
  }

  _copyToClipboard(text) {
    if (navigator.clipboard && typeof navigator.clipboard.writeText === "function") {
      return navigator.clipboard.writeText(text).catch(() => this._fallbackCopy(text));
    }
    return this._fallbackCopy(text);
  }

  _fallbackCopy(text) {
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

  async _api(method, endpoint, body) {
    if (!this._hass) throw new Error("Home Assistant non prêt");
    return this._hass.callApi(method, `commande_stomie/${endpoint}`, body);
  }

  _applyState(state, preserveInputs = false) {
    if (!state || typeof state !== "object") return;
    if (Array.isArray(state.categories)) this._categories = state.categories;
    if (Array.isArray(state.catalog)) this._catalog = state.catalog;
    if (state.cart && typeof state.cart === "object") {
      this._quantities = { ...state.cart };
    }
    if (state.profile && typeof state.profile === "object") {
      const serverPatient = String(state.profile.patientName || "").trim();
      this._profile = {
        patientName: serverPatient || DEFAULT_PATIENT_NAME,
        pharmacyName: String(state.profile.pharmacyName || ""),
        pharmacyEmail: String(state.profile.pharmacyEmail || ""),
        notes: String(state.profile.notes || "")
      };
      if (!preserveInputs) {
        this._syncProfileInputs();
      }
    }
    if (Array.isArray(state.history)) {
      this._orderHistory = state.history;
    }
    this._renderAll();
  }

  async _loadState(silent = false) {
    if (this._loading) return;
    this._loading = true;
    const loadingBox = this._el("loadingBox");
    const workspace = this._el("workspaceGrid");
    if (!silent && loadingBox && workspace) {
      loadingBox.classList.remove("is-hidden");
      workspace.classList.add("is-hidden");
    }
    try {
      const state = await this._api("GET", "state");
      this._loaded = true;
      this._applyState(state, silent);
      if (loadingBox && workspace) {
        loadingBox.classList.add("is-hidden");
        workspace.classList.remove("is-hidden");
      }
    } catch (err) {
      console.error("[Commande Stomie] Erreur chargement:", err);
      if (!silent && loadingBox) {
        loadingBox.innerHTML = `
          <p style="margin:0; color:var(--danger); font-weight:700;">Impossible de joindre la base de données</p>
          <button type="button" class="btn btn-outline btn-sm" id="btnRetryLoad">Réessayer</button>
        `;
        this._el("btnRetryLoad")?.addEventListener("click", () => this._loadState(false));
      } else {
        this._showToast("Erreur de synchronisation");
      }
    } finally {
      this._loading = false;
    }
  }

  _getSelectedItems() {
    return this._catalog
      .filter((p) => !p.hidden && (this._quantities[p.id] || 0) > 0)
      .map((p) => ({ ...p, quantity: this._quantities[p.id] }));
  }

  _getPatientName() {
    const el = this._el("patientName");
    return (el ? el.value : this._profile.patientName || "").trim() || DEFAULT_PATIENT_NAME;
  }

  _getPharmacyName() {
    return (this._profile.pharmacyName || "").trim();
  }

  _getPharmacyEmail() {
    return (this._profile.pharmacyEmail || "").trim();
  }

  _getOrderNotes() {
    const el = this._el("orderNotes");
    return (el ? el.value : this._profile.notes || "").trim();
  }

  _syncProfileInputs() {
    const elPatient = this._el("patientName");
    const elNotes = this._el("orderNotes");
    if (elPatient) elPatient.value = (this._profile.patientName || "").trim() || DEFAULT_PATIENT_NAME;
    if (elNotes) elNotes.value = this._profile.notes || "";
  }

  _syncConfigProfileInputs() {
    const p = this._el("cfgPatientName");
    const ph = this._el("cfgPharmacyName");
    const em = this._el("cfgPharmacyEmail");
    const nt = this._el("cfgOrderNotes");
    if (p) p.value = (this._profile.patientName || "").trim() || DEFAULT_PATIENT_NAME;
    if (ph) ph.value = this._profile.pharmacyName || "";
    if (em) em.value = this._profile.pharmacyEmail || "";
    if (nt) nt.value = this._profile.notes || "";
  }

  _scheduleProfileSave() {
    const elPatient = this._el("patientName");
    const elNotes = this._el("orderNotes");
    this._profile.patientName = elPatient ? elPatient.value : this._profile.patientName;
    this._profile.notes = elNotes ? elNotes.value : this._profile.notes;

    clearTimeout(this._profileSaveTimer);
    this._profileSaveTimer = setTimeout(() => {
      this._api("POST", "profile", {
        patientName: this._profile.patientName,
        notes: this._profile.notes
      }).catch(() => {
        // Retry silently on next save or order
      });
    }, 450);
  }

  _setQuantity(productId, nextQty) {
    const clean = Math.max(0, Math.min(999, parseInt(nextQty, 10) || 0));
    if (clean === 0) {
      delete this._quantities[productId];
    } else {
      this._quantities[productId] = clean;
    }
    this._renderAll();

    this._cartChain = this._cartChain
      .then(() =>
        this._api("POST", "cart", {
          action: "set",
          productId,
          quantity: clean
        })
      )
      .catch(() => {
        this._showToast("Erreur lors de la sauvegarde du panier");
        return this._loadState(true);
      });
  }

  _setMobileView(view) {
    this._mobileView = view === "cart" ? "cart" : "catalog";
    const shell = this._el("appShell");
    const btn = this._el("btnMobileToggleView");
    const label = this._el("mobileToggleLabel");
    if (shell) shell.dataset.mobileView = this._mobileView;
    if (btn) btn.classList.toggle("active-cart", this._mobileView === "cart");
    if (label) {
      label.textContent = this._mobileView === "cart" ? "← Retour au catalogue" : "Voir le panier ▸";
    }
    this.scrollTo({ top: 0, behavior: "instant" });
    window.scrollTo({ top: 0, behavior: "instant" });
  }

  _renderCatalog() {
    const elCatalog = this._el("catalogContainer");
    if (!elCatalog) return;

    const visibleCatalog = this._catalog.filter((p) => !p.hidden);

    if (visibleCatalog.length === 0) {
      const msg = this._catalog.length === 0 ? "Catalogue vide" : "Tous les articles sont masqués";
      elCatalog.innerHTML = `
        <div class="card-box" style="text-align:center; padding:34px;">
          <p style="margin:0 0 12px; font-weight:700; color:var(--navy);">${escapeHtml(msg)}</p>
          <button type="button" class="btn btn-primary" id="btnOpenConfigFromEmpty">Ouvrir la configuration</button>
        </div>
      `;
      this._el("btnOpenConfigFromEmpty")?.addEventListener("click", () => this._openConfigModal("catalog"));
      return;
    }

    const catMetaMap = new Map(this._categories.map((c) => [c.id, c]));
    const grouped = new Map();
    this._categories.forEach((c) => grouped.set(c.id, []));
    visibleCatalog.forEach((p) => {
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
        image: DEFAULT_CAT_IMAGE
      };
      const isOpen = !this._collapsedCategories.has(catName);

      html += `
        <details class="category-section" data-section="${escapeHtml(catName)}" ${isOpen ? "open" : ""}>
          <summary class="category-header">
            <div class="category-header-left">
              <img src="${escapeHtml(meta.image || DEFAULT_CAT_IMAGE)}" alt="" />
              <h2>${escapeHtml(meta.title)}</h2>
            </div>
            ${chevronSvg}
          </summary>
          <div class="product-grid">
      `;

      items.forEach((p) => {
        const qty = this._quantities[p.id] || 0;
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
        if (det.open) this._collapsedCategories.delete(sec);
        else this._collapsedCategories.add(sec);
      });
    });

    elCatalog.querySelectorAll("[data-inc]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const id = btn.dataset.inc;
        this._setQuantity(id, (this._quantities[id] || 0) + 1);
      });
    });

    elCatalog.querySelectorAll("[data-dec]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const id = btn.dataset.dec;
        this._setQuantity(id, Math.max(0, (this._quantities[id] || 0) - 1));
      });
    });

    elCatalog.querySelectorAll("[data-input]").forEach((inp) => {
      inp.addEventListener("change", () => this._setQuantity(inp.dataset.input, inp.value));
    });

    elCatalog.querySelectorAll("[data-gtin]").forEach((btn) => {
      btn.addEventListener("click", () => {
        this._copyToClipboard(btn.dataset.gtin).then(
          () => this._showToast(`GTIN ${btn.dataset.gtin} copié ✓`),
          () => this._showToast("Impossible de copier")
        );
      });
    });
  }

  _renderCart() {
    const selected = this._getSelectedItems();
    const totalBoxes = selected.reduce((s, x) => s + x.quantity, 0);

    const elCartStats = this._el("cartStats");
    if (elCartStats) {
      if (totalBoxes > 0) {
        elCartStats.textContent = `${totalBoxes} boîte${totalBoxes > 1 ? "s" : ""}`;
        elCartStats.classList.remove("is-empty");
      } else {
        elCartStats.textContent = "Vide";
        elCartStats.classList.add("is-empty");
      }
    }

    const elBtnClear = this._el("btnClearCart");
    if (elBtnClear) {
      elBtnClear.classList.toggle("is-hidden", selected.length === 0);
    }

    const elMobileStats = this._el("mobileCartStats");
    if (elMobileStats) {
      elMobileStats.textContent = totalBoxes > 0
        ? `${totalBoxes} boîte${totalBoxes > 1 ? "s" : ""} · ${selected.length} article${selected.length > 1 ? "s" : ""}`
        : "Panier vide";
    }

    const elCartList = this._el("cartList");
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
      btn.addEventListener("click", () => {
        const id = btn.dataset.cartInc;
        this._setQuantity(id, (this._quantities[id] || 0) + 1);
      });
    });

    elCartList.querySelectorAll("[data-cart-dec]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const id = btn.dataset.cartDec;
        this._setQuantity(id, Math.max(0, (this._quantities[id] || 0) - 1));
      });
    });

    elCartList.querySelectorAll("[data-cart-inp]").forEach((inp) => {
      inp.addEventListener("change", () => this._setQuantity(inp.dataset.cartInp, inp.value));
    });
  }

  _renderHistory() {
    const elHistoryList = this._el("historyList");
    if (!elHistoryList) return;

    if (!this._orderHistory || this._orderHistory.length === 0) {
      elHistoryList.innerHTML = `<p style="margin:0; font-size:13px; color:var(--ink-muted);">Aucune commande enregistrée.</p>`;
      return;
    }

    elHistoryList.innerHTML = this._orderHistory
      .slice(0, 12)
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
              <button type="button" class="btn btn-outline btn-sm" data-reorder="${escapeHtml(entry.id)}">↻ Recommander</button>
              <button type="button" class="btn btn-primary btn-sm" data-repdf="${escapeHtml(entry.id)}">PDF</button>
              <button type="button" class="btn btn-danger-soft btn-sm" data-delhist="${escapeHtml(entry.id)}" aria-label="Supprimer">✕</button>
            </div>
          </div>
        `;
      })
      .join("");

    elHistoryList.querySelectorAll("[data-reorder]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        try {
          const state = await this._api("POST", "cart", {
            action: "reorder",
            orderId: btn.dataset.reorder
          });
          this._applyState(state, true);
          this._showToast("Commande rechargée ✓");
        } catch {
          this._showToast("Impossible de recharger la commande");
        }
      });
    });

    elHistoryList.querySelectorAll("[data-repdf]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        try {
          const res = await this._api(
            "POST",
            `orders/${encodeURIComponent(btn.dataset.repdf)}/pdf_link`,
            {}
          );
          this._triggerFileDownload(res.pdf_url, res.filename);
          this._showToast("PDF Pharmacie téléchargé ✓");
        } catch {
          this._showToast("Impossible de générer le PDF");
        }
      });
    });

    elHistoryList.querySelectorAll("[data-delhist]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        try {
          const res = await this._api(
            "DELETE",
            `orders/${encodeURIComponent(btn.dataset.delhist)}`
          );
          if (res?.state) this._applyState(res.state, true);
        } catch {
          this._showToast("Impossible de supprimer la commande");
        }
      });
    });
  }

  _triggerFileDownload(url, filename) {
    const a = document.createElement("a");
    a.href = url;
    if (filename) a.download = filename;
    a.rel = "noopener";
    document.body.appendChild(a);
    a.click();
    a.remove();
  }

  async _createOrderOnServer() {
    const items = this._getSelectedItems();
    if (items.length === 0) {
      this._showToast("Ajoutez au moins un article au panier");
      return null;
    }
    if (this._isSubmittingOrder) return null;
    this._isSubmittingOrder = true;
    try {
      clearTimeout(this._profileSaveTimer);
      await this._cartChain;
      const res = await this._api("POST", "orders", {
        patientName: this._getPatientName(),
        pharmacyName: this._getPharmacyName(),
        notes: this._getOrderNotes(),
        items
      });
      if (res?.state) {
        this._applyState(res.state, true);
      }
      return res;
    } catch (err) {
      console.error("[Commande Stomie] Erreur création commande:", err);
      this._showToast("Erreur lors de l'enregistrement de la commande");
      return null;
    } finally {
      this._isSubmittingOrder = false;
    }
  }

  async _handleDownloadPdf() {
    const res = await this._createOrderOnServer();
    if (!res) return;
    this._triggerFileDownload(res.pdf_url, res.filename);
    this._showToast("PDF Pharmacie téléchargé ✓");
  }

  async _handlePrintView() {
    const res = await this._createOrderOnServer();
    if (!res) return;
    const popup = window.open(res.inline_pdf_url, "_blank", "noopener");
    if (!popup) {
      this._triggerFileDownload(res.pdf_url, res.filename);
    }
    this._showToast("Bon de commande prêt pour impression ✓");
  }

  _buildPlainTextOrder(items) {
    const today = new Date().toLocaleDateString("fr-FR");
    const patient = (this._getPatientName() || "Non renseigné").toUpperCase();
    const pharmacy = this._getPharmacyName();
    const notes = this._getOrderNotes();
    const totalBoxes = items.reduce((s, i) => s + i.quantity, 0);

    return [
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
      "Document généré via Home Assistant"
    ]
      .filter((x) => x !== null)
      .join("\n");
  }

  _handleCopyText() {
    const items = this._getSelectedItems();
    if (items.length === 0) {
      this._showToast("Ajoutez au moins un article");
      return;
    }
    this._scheduleProfileSave();
    const summary = this._buildPlainTextOrder(items);
    this._copyToClipboard(summary).then(
      () => this._showToast("Texte copié pour SMS / WhatsApp ✓"),
      () => this._showToast("Impossible de copier")
    );
  }

  async _handleSendEmail() {
    const items = this._getSelectedItems();
    if (items.length === 0) {
      this._showToast("Ajoutez au moins un article");
      return;
    }
    const res = await this._createOrderOnServer();
    if (!res) return;
    const today = new Date().toLocaleDateString("fr-FR");
    const patient = this._getPatientName() || "Patient";
    const to = encodeURIComponent(this._getPharmacyEmail());
    const subject = encodeURIComponent(`Commande Matériel de Stomie - ${patient} (${today})`);
    const body = encodeURIComponent(this._buildPlainTextOrder(items));
    window.location.href = `mailto:${to}?subject=${subject}&body=${body}`;
  }

  // =========================================================================
  // CONFIGURATION MODAL
  // =========================================================================
  _switchConfigTab(tabName) {
    this.shadowRoot.querySelectorAll(".config-tab").forEach((btn) => {
      const isActive = btn.dataset.configTab === tabName;
      btn.classList.toggle("active", isActive);
      btn.setAttribute("aria-selected", isActive ? "true" : "false");
    });
    this.shadowRoot.querySelectorAll(".config-tab-panel").forEach((panel) => {
      panel.classList.toggle("active", panel.dataset.configPanel === tabName);
    });
  }

  _ensureCategoryOption(categoryName) {
    const sel = this._el("cfgProdCategory");
    if (!sel || !categoryName) return;
    const exists = Array.from(sel.options).some((opt) => opt.value === categoryName);
    if (!exists) {
      const opt = document.createElement("option");
      opt.value = categoryName;
      opt.textContent = categoryName;
      sel.appendChild(opt);
    }
  }

  _resetConfigProdForm() {
    const form = this._el("configProdForm");
    if (!form) return;
    form.reset();
    const elId = this._el("cfgProdId");
    const elTitle = this._el("cfgFormTitle");
    const elBtnSave = this._el("btnCfgSaveProd");
    const elBtnCancel = this._el("btnCfgCancelEdit");
    if (elId) elId.value = "";
    if (elTitle) elTitle.textContent = "Ajouter un produit";
    if (elBtnSave) elBtnSave.textContent = "+ Ajouter au catalogue";
    if (elBtnCancel) elBtnCancel.classList.add("is-hidden");
  }

  _startEditingProduct(productId) {
    const prod = this._catalog.find((p) => p.id === productId);
    if (!prod) return;
    this._ensureCategoryOption(prod.category);
    this._el("cfgProdId").value = prod.id;
    this._el("cfgProdCategory").value = prod.category;
    this._el("cfgProdName").value = prod.name;
    this._el("cfgProdDetail").value = prod.detail;
    this._el("cfgProdRef").value = prod.ref === "---" ? "" : prod.ref;
    this._el("cfgProdGtin").value = prod.gtin === "---" ? "" : prod.gtin;
    this._el("cfgFormTitle").textContent = "Modifier le produit";
    this._el("btnCfgSaveProd").textContent = "✓ Enregistrer";
    this._el("btnCfgCancelEdit").classList.remove("is-hidden");
    this._el("configProdForm")?.scrollIntoView({ behavior: "smooth", block: "nearest" });
    this._el("cfgProdName")?.focus();
  }

  async _deleteProductById(productId) {
    const prod = this._catalog.find((p) => p.id === productId);
    if (!prod) return;
    if (!window.confirm(`Supprimer « ${prod.name} » du catalogue ?`)) return;

    try {
      const res = await this._api("DELETE", `products/${encodeURIComponent(productId)}`);
      if (this._el("cfgProdId")?.value === productId) {
        this._resetConfigProdForm();
      }
      if (res?.state) this._applyState(res.state, true);
      this._renderConfigProductList();
      this._showToast(`« ${prod.name} » supprimé`);
    } catch {
      this._showToast("Erreur lors de la suppression");
    }
  }

  async _toggleProductVisibility(productId) {
    const prod = this._catalog.find((p) => p.id === productId);
    if (!prod) return;
    const nextHidden = !prod.hidden;
    try {
      const state = await this._api("POST", "products/visibility", {
        productId,
        hidden: nextHidden
      });
      this._applyState(state, true);
      this._renderConfigProductList();
      this._showToast(nextHidden ? `« ${prod.name} » masqué` : `« ${prod.name} » affiché ✓`);
    } catch {
      this._showToast("Erreur lors de la mise à jour");
    }
  }

  async _toggleCategoryVisibility(categoryName, nextHidden) {
    try {
      const state = await this._api("POST", "products/visibility", {
        category: categoryName,
        hidden: nextHidden
      });
      this._applyState(state, true);
      this._renderConfigProductList();
      this._showToast(nextHidden ? "Catégorie masquée" : "Catégorie affichée ✓");
    } catch {
      this._showToast("Erreur lors de la mise à jour");
    }
  }

  _renderConfigProductList() {
    const elList = this._el("cfgProductList");
    if (!elList) return;
    const prevScroll = elList.scrollTop;

    const hiddenCount = this._catalog.filter((p) => p.hidden).length;
    const btnShowAll = this._el("btnShowAllProducts");
    if (btnShowAll) {
      btnShowAll.classList.toggle("is-hidden", hiddenCount === 0);
    }

    const q = this._cfgSearchQuery.trim().toLowerCase();
    const list = this._catalog.filter((p) => {
      if (this._cfgVisFilter === "visible" && p.hidden) return false;
      if (this._cfgVisFilter === "hidden" && !p.hidden) return false;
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
      elList.innerHTML = `<div class="cart-empty">Aucun article ne correspond à ce filtre.</div>`;
      return;
    }

    const eyeSvg = `
      <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7Z" />
        <circle cx="12" cy="12" r="3" />
      </svg>
    `;
    const eyeOffSvg = `
      <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <path d="M9.88 9.88a3 3 0 1 0 4.24 4.24" />
        <path d="M10.73 5.08A10.43 10.43 0 0 1 12 5c7 0 10 7 10 7a13.16 13.16 0 0 1-1.67 2.68" />
        <path d="M6.61 6.61A13.526 13.526 0 0 0 2 12s3 7 10 7a9.74 9.74 0 0 0 5.39-1.61" />
        <line x1="2" y1="2" x2="22" y2="22" />
      </svg>
    `;

    // Group displayed items by category order
    const catMetaMap = new Map(this._categories.map((c) => [c.id, c]));
    const grouped = new Map();
    this._categories.forEach((c) => grouped.set(c.id, []));
    list.forEach((p) => {
      if (!grouped.has(p.category)) grouped.set(p.category, []);
      grouped.get(p.category).push(p);
    });

    let html = "";
    grouped.forEach((items, catName) => {
      if (items.length === 0) return;
      const meta = catMetaMap.get(catName);
      const title = meta ? meta.title : catName;
      const allInCat = this._catalog.filter((p) => p.category === catName);
      const allHidden = allInCat.length > 0 && allInCat.every((p) => p.hidden);

      html += `
        <div class="cfg-cat-group-head">
          <span class="cfg-cat-group-title">${escapeHtml(title)}</span>
          <button type="button" class="cfg-cat-toggle-btn" data-cfg-cat-toggle="${escapeHtml(catName)}" data-cfg-cat-hide="${allHidden ? "0" : "1"}">
            ${allHidden ? "Tout afficher" : "Tout masquer"}
          </button>
        </div>
      `;

      items.forEach((p) => {
        const isHidden = Boolean(p.hidden);
        html += `
          <div class="cfg-product-item ${isHidden ? "is-hidden-item" : ""}">
            <div class="cfg-product-info">
              <div class="cfg-product-title">${escapeHtml(p.name)}</div>
              <div class="cfg-product-meta">
                Réf. ${escapeHtml(p.ref)} · ${escapeHtml(p.detail)}
              </div>
            </div>
            <div class="cfg-product-actions">
              <button type="button" class="btn btn-sm ${isHidden ? "btn-vis-hidden" : "btn-vis-shown"}" data-cfg-vis="${escapeHtml(p.id)}" aria-pressed="${isHidden ? "false" : "true"}" title="${isHidden ? "Afficher dans le catalogue" : "Masquer sans supprimer"}">
                ${isHidden ? eyeOffSvg : eyeSvg}
                <span>${isHidden ? "Masqué" : "Visible"}</span>
              </button>
              <button type="button" class="btn btn-sm btn-outline" data-cfg-edit="${escapeHtml(p.id)}">Modifier</button>
              <button type="button" class="btn btn-sm btn-danger-soft" data-cfg-del="${escapeHtml(p.id)}">Supprimer</button>
            </div>
          </div>
        `;
      });
    });

    elList.innerHTML = html;
    elList.scrollTop = prevScroll;

    elList.querySelectorAll("[data-cfg-cat-toggle]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const cat = btn.dataset.cfgCatToggle;
        const hide = btn.dataset.cfgCatHide === "1";
        this._toggleCategoryVisibility(cat, hide);
      });
    });
    elList.querySelectorAll("[data-cfg-vis]").forEach((btn) => {
      btn.addEventListener("click", () => this._toggleProductVisibility(btn.dataset.cfgVis));
    });
    elList.querySelectorAll("[data-cfg-edit]").forEach((btn) => {
      btn.addEventListener("click", () => this._startEditingProduct(btn.dataset.cfgEdit));
    });
    elList.querySelectorAll("[data-cfg-del]").forEach((btn) => {
      btn.addEventListener("click", () => this._deleteProductById(btn.dataset.cfgDel));
    });
  }

  _openConfigModal(initialTab = "catalog") {
    const modal = this._el("configModal");
    if (!modal) return;
    this._catalog.forEach((p) => this._ensureCategoryOption(p.category));
    this._resetConfigProdForm();
    this._syncConfigProfileInputs();
    this._renderConfigProductList();
    this._switchConfigTab(initialTab);
    modal.classList.add("open");
    this.style.overflowY = "hidden";
  }

  _closeConfigModal() {
    const modal = this._el("configModal");
    if (!modal) return;
    modal.classList.remove("open");
    this.style.overflowY = "auto";
    this._resetConfigProdForm();
  }

  _renderAll() {
    this._renderCatalog();
    this._renderCart();
    this._renderHistory();
  }

  _bindEvents() {
    // Home Assistant Sidebar Menu button
    this._el("btnHaMenu")?.addEventListener("click", () => {
      this.dispatchEvent(new CustomEvent("hass-toggle-menu", { bubbles: true, composed: true }));
    });

    // Profile inline inputs
    [this._el("patientName"), this._el("orderNotes")].forEach((el) => {
      el?.addEventListener("input", () => this._scheduleProfileSave());
    });

    // Mobile view switch
    this._el("btnMobileToggleView")?.addEventListener("click", () => {
      this._setMobileView(this._mobileView === "cart" ? "catalog" : "cart");
    });

    // Clear cart
    this._el("btnClearCart")?.addEventListener("click", async () => {
      this._quantities = {};
      this._renderAll();
      try {
        await this._api("POST", "cart", { action: "clear" });
        this._showToast("Panier vidé");
      } catch {
        this._loadState(true);
      }
    });

    // Primary order actions
    this._el("btnHeaderPdf")?.addEventListener("click", () => this._handleDownloadPdf());
    this._el("btnDownloadPdf")?.addEventListener("click", () => this._handleDownloadPdf());
    this._el("btnMobileDownloadPdf")?.addEventListener("click", () => this._handleDownloadPdf());
    this._el("btnPrintPdf")?.addEventListener("click", () => this._handlePrintView());
    this._el("btnCopyText")?.addEventListener("click", () => this._handleCopyText());
    this._el("btnSendEmail")?.addEventListener("click", () => this._handleSendEmail());

    // Config Modal open/close/tabs
    this._el("btnOpenConfig")?.addEventListener("click", () => this._openConfigModal("catalog"));
    this._el("btnCloseConfig")?.addEventListener("click", () => this._closeConfigModal());
    this._el("configModal")?.addEventListener("click", (e) => {
      if (e.target === this._el("configModal")) this._closeConfigModal();
    });

    this.shadowRoot.querySelectorAll(".config-tab").forEach((btn) => {
      btn.addEventListener("click", () => this._switchConfigTab(btn.dataset.configTab || "catalog"));
    });

    this._el("cfgSearchInput")?.addEventListener("input", (e) => {
      this._cfgSearchQuery = e.target.value;
      this._renderConfigProductList();
    });

    this.shadowRoot.querySelectorAll("[data-cfg-vis-filter]").forEach((btn) => {
      btn.addEventListener("click", () => {
        this._cfgVisFilter = btn.dataset.cfgVisFilter || "all";
        this.shadowRoot.querySelectorAll("[data-cfg-vis-filter]").forEach((b) => {
          b.classList.toggle("active", b === btn);
        });
        this._renderConfigProductList();
      });
    });

    this._el("btnShowAllProducts")?.addEventListener("click", async () => {
      try {
        const state = await this._api("POST", "products/visibility", { all: true, hidden: false });
        this._applyState(state, true);
        this._renderConfigProductList();
        this._showToast("Tous les articles sont affichés ✓");
      } catch {
        this._showToast("Erreur lors de la mise à jour");
      }
    });

    this._el("btnCfgCancelEdit")?.addEventListener("click", () => this._resetConfigProdForm());

    // Add / Edit product
    this._el("configProdForm")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      const editId = (this._el("cfgProdId")?.value || "").trim();
      const name = (this._el("cfgProdName")?.value || "").trim();
      if (!name) return;

      const payload = {
        id: editId || `custom_${Date.now()}`,
        category: this._el("cfgProdCategory")?.value || "Autres & Compresses",
        name,
        detail: this._el("cfgProdDetail")?.value || "Boîte",
        ref: this._el("cfgProdRef")?.value || "---",
        gtin: this._el("cfgProdGtin")?.value || "---"
      };

      try {
        const res = await this._api("POST", "products", payload);
        if (res?.state) this._applyState(res.state, true);
        this._resetConfigProdForm();
        this._renderConfigProductList();
        this._showToast(res?.created ? "Produit ajouté au catalogue ✓" : "Produit modifié ✓");
      } catch {
        this._showToast("Erreur lors de l'enregistrement du produit");
      }
    });

    // Restore defaults
    this._el("btnResetCatalog")?.addEventListener("click", async () => {
      if (
        !window.confirm(
          "Restaurer les 57 références d'origine ? Vos ajouts et suppressions seront réinitialisés."
        )
      ) {
        return;
      }
      try {
        const state = await this._api("POST", "products/reset", {});
        this._cfgSearchQuery = "";
        this._cfgVisFilter = "all";
        this.shadowRoot.querySelectorAll("[data-cfg-vis-filter]").forEach((b) => {
          b.classList.toggle("active", b.dataset.cfgVisFilter === "all");
        });
        const searchEl = this._el("cfgSearchInput");
        if (searchEl) searchEl.value = "";
        this._resetConfigProdForm();
        this._applyState(state, true);
        this._renderConfigProductList();
        this._showToast("Catalogue d'origine restauré ✓");
      } catch {
        this._showToast("Erreur lors de la restauration");
      }
    });

    // Save defaults
    this._el("btnCfgSaveDefaults")?.addEventListener("click", async () => {
      const payload = {
        patientName: this._el("cfgPatientName")?.value || "",
        pharmacyName: this._el("cfgPharmacyName")?.value || "",
        pharmacyEmail: this._el("cfgPharmacyEmail")?.value || "",
        notes: this._el("cfgOrderNotes")?.value || ""
      };
      try {
        const res = await this._api("POST", "profile", payload);
        if (res?.profile) {
          this._profile = { ...res.profile };
          this._syncProfileInputs();
        }
        this._showToast("Coordonnées enregistrées ✓");
      } catch {
        this._showToast("Erreur lors de l'enregistrement");
      }
    });

    // Export JSON
    this._el("btnExportConfig")?.addEventListener("click", async () => {
      try {
        const payload = await this._api("GET", "config/export");
        const blob = new Blob([JSON.stringify(payload, null, 2)], { type: "application/json" });
        const dateSlug = new Date().toISOString().slice(0, 10);
        const url = URL.createObjectURL(blob);
        this._triggerFileDownload(url, `config_commande_stomie_${dateSlug}.json`);
        setTimeout(() => URL.revokeObjectURL(url), 4000);
        this._showToast("Configuration exportée ✓");
      } catch {
        this._showToast("Erreur lors de l'export JSON");
      }
    });

    // Import JSON
    this._el("cfgImportFile")?.addEventListener("change", (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      const reader = new FileReader();
      reader.onload = async () => {
        try {
          const parsed = JSON.parse(String(reader.result || ""));
          const state = await this._api("POST", "config/import", parsed);
          this._applyState(state, false);
          this._catalog.forEach((p) => this._ensureCategoryOption(p.category));
          this._syncConfigProfileInputs();
          this._resetConfigProdForm();
          this._renderConfigProductList();
          this._showToast("Configuration importée ✓");
        } catch {
          this._showToast("Fichier JSON invalide");
        } finally {
          e.target.value = "";
        }
      };
      reader.readAsText(file, "UTF-8");
    });
  }
}

if (!customElements.get("commande-stomie-panel")) {
  customElements.define("commande-stomie-panel", CommandeStomiePanel);
}
