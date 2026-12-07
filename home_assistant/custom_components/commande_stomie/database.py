"""Integrated SQLite database for the Commande Stomie Home Assistant integration."""

from __future__ import annotations

from datetime import UTC, datetime
import json
from pathlib import Path
import sqlite3
import threading
import time
from typing import Any

from .catalog_defaults import DEFAULT_CATEGORIES, DEFAULT_PRODUCTS
from .const import DEFAULT_PATIENT_NAME

PROFILE_KEYS = ("patientName", "pharmacyName", "pharmacyEmail", "notes")
MAX_HISTORY_ORDERS = 100


def sanitize_product(raw: Any, fallback_idx: int = 0) -> dict[str, Any] | None:
    """Validate and normalize a catalog product dict."""
    if not isinstance(raw, dict):
        return None
    name = str(raw.get("name") or "").strip()
    if not name:
        return None
    prod_id = str(raw.get("id") or "").strip()
    if not prod_id:
        prod_id = f"custom_{int(time.time() * 1000)}_{fallback_idx}"
    category = str(raw.get("category") or "Autres & Compresses").strip() or "Autres & Compresses"
    detail = str(raw.get("detail") or "").strip() or "Boîte"
    ref = str(raw.get("ref") or "").strip() or "---"
    gtin = str(raw.get("gtin") or "").strip() or "---"
    hidden = bool(raw.get("hidden", False))
    return {
        "id": prod_id,
        "category": category,
        "name": name,
        "detail": detail,
        "ref": ref,
        "gtin": gtin,
        "hidden": hidden,
    }


def _clamp_qty(value: Any) -> int:
    try:
        qty = int(value)
    except (TypeError, ValueError):
        return 0
    return max(0, min(999, qty))


class StomaDatabase:
    """Thread-safe SQLite storage for catalog, cart, profile, and order history."""

    def __init__(self, db_path: str) -> None:
        self._db_path = db_path
        self._lock = threading.RLock()
        self._conn: sqlite3.Connection | None = None

    @property
    def db_path(self) -> str:
        """Return the SQLite file path."""
        return self._db_path

    def _get_conn(self) -> sqlite3.Connection:
        if self._conn is None:
            Path(self._db_path).parent.mkdir(parents=True, exist_ok=True)
            conn = sqlite3.connect(self._db_path, check_same_thread=False)
            conn.row_factory = sqlite3.Row
            conn.execute("PRAGMA journal_mode=WAL;")
            conn.execute("PRAGMA synchronous=NORMAL;")
            self._conn = conn
        return self._conn

    def initialize(self) -> None:
        """Create schema and seed default 57-item catalog on first run."""
        with self._lock:
            conn = self._get_conn()
            with conn:
                conn.execute(
                    """
                    CREATE TABLE IF NOT EXISTS meta (
                        key TEXT PRIMARY KEY,
                        value TEXT NOT NULL
                    )
                    """
                )
                conn.execute(
                    """
                    CREATE TABLE IF NOT EXISTS products (
                        id TEXT PRIMARY KEY,
                        category TEXT NOT NULL,
                        name TEXT NOT NULL,
                        detail TEXT NOT NULL,
                        ref TEXT NOT NULL,
                        gtin TEXT NOT NULL,
                        sort_order INTEGER NOT NULL DEFAULT 0,
                        hidden INTEGER NOT NULL DEFAULT 0
                    )
                    """
                )
                conn.execute(
                    """
                    CREATE TABLE IF NOT EXISTS cart (
                        product_id TEXT PRIMARY KEY,
                        quantity INTEGER NOT NULL CHECK(quantity > 0)
                    )
                    """
                )
                conn.execute(
                    """
                    CREATE TABLE IF NOT EXISTS profile (
                        key TEXT PRIMARY KEY,
                        value TEXT NOT NULL
                    )
                    """
                )
                conn.execute(
                    """
                    CREATE TABLE IF NOT EXISTS orders (
                        id TEXT PRIMARY KEY,
                        timestamp INTEGER NOT NULL,
                        patient_name TEXT NOT NULL,
                        pharmacy_name TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        total_boxes INTEGER NOT NULL,
                        items_json TEXT NOT NULL
                    )
                    """
                )
                conn.execute(
                    """
                    CREATE INDEX IF NOT EXISTS idx_products_sort
                        ON products(sort_order ASC)
                    """
                )
                conn.execute(
                    """
                    CREATE INDEX IF NOT EXISTS idx_orders_timestamp
                        ON orders(timestamp DESC)
                    """
                )

                # Migrate existing v1 databases safely to add `hidden` column
                cols = {
                    row["name"]
                    for row in conn.execute("PRAGMA table_info(products)").fetchall()
                }
                if "hidden" not in cols:
                    conn.execute(
                        "ALTER TABLE products ADD COLUMN hidden INTEGER NOT NULL DEFAULT 0"
                    )

                row = conn.execute(
                    "SELECT value FROM meta WHERE key = 'seeded'"
                ).fetchone()
                if row is None:
                    self._seed_default_products_locked(conn)
                    conn.execute(
                        "INSERT OR REPLACE INTO meta (key, value) VALUES ('seeded', '1')"
                    )
                conn.execute(
                    "INSERT OR REPLACE INTO meta (key, value) VALUES ('schema_version', '2')"
                )

                for key in PROFILE_KEYS:
                    default_val = DEFAULT_PATIENT_NAME if key == "patientName" else ""
                    conn.execute(
                        "INSERT OR IGNORE INTO profile (key, value) VALUES (?, ?)",
                        (key, default_val),
                    )
                # Ensure permanent default patient name is populated if currently blank
                pat_row = conn.execute(
                    "SELECT value FROM profile WHERE key = 'patientName'"
                ).fetchone()
                if pat_row is None or not str(pat_row["value"]).strip():
                    conn.execute(
                        "INSERT OR REPLACE INTO profile (key, value) VALUES ('patientName', ?)",
                        (DEFAULT_PATIENT_NAME,),
                    )

    def close(self) -> None:
        """Close the SQLite connection cleanly."""
        with self._lock:
            if self._conn is not None:
                self._conn.close()
                self._conn = None

    def _seed_default_products_locked(self, conn: sqlite3.Connection) -> None:
        conn.executemany(
            """
            INSERT OR REPLACE INTO products (id, category, name, detail, ref, gtin, sort_order, hidden)
            VALUES (?, ?, ?, ?, ?, ?, ?, 0)
            """,
            [
                (
                    str(p["id"]),
                    str(p["category"]),
                    str(p["name"]),
                    str(p["detail"]),
                    str(p["ref"]),
                    str(p["gtin"]),
                    int(p["sort_order"]),
                )
                for p in DEFAULT_PRODUCTS
            ],
        )

    def _read_catalog_locked(self, conn: sqlite3.Connection) -> list[dict[str, Any]]:
        rows = conn.execute(
            """
            SELECT id, category, name, detail, ref, gtin, hidden
            FROM products
            ORDER BY sort_order ASC, rowid ASC
            """
        ).fetchall()
        return [
            {
                "id": row["id"],
                "category": row["category"],
                "name": row["name"],
                "detail": row["detail"],
                "ref": row["ref"],
                "gtin": row["gtin"],
                "hidden": bool(row["hidden"]),
            }
            for row in rows
        ]

    def _read_cart_locked(self, conn: sqlite3.Connection) -> dict[str, int]:
        rows = conn.execute(
            """
            SELECT c.product_id, c.quantity
            FROM cart c
            INNER JOIN products p ON p.id = c.product_id
            WHERE c.quantity > 0 AND p.hidden = 0
            """
        ).fetchall()
        return {row["product_id"]: int(row["quantity"]) for row in rows}

    def _read_profile_locked(self, conn: sqlite3.Connection) -> dict[str, str]:
        result = {k: "" for k in PROFILE_KEYS}
        rows = conn.execute("SELECT key, value FROM profile").fetchall()
        for row in rows:
            if row["key"] in result:
                result[row["key"]] = row["value"]
        if not result["patientName"].strip():
            result["patientName"] = DEFAULT_PATIENT_NAME
        return result

    def _row_to_order(self, row: sqlite3.Row) -> dict[str, Any]:
        try:
            items = json.loads(row["items_json"])
            if not isinstance(items, list):
                items = []
        except json.JSONDecodeError:
            items = []
        return {
            "id": row["id"],
            "timestamp": int(row["timestamp"]),
            "patientName": row["patient_name"],
            "pharmacyName": row["pharmacy_name"],
            "notes": row["notes"],
            "totalBoxes": int(row["total_boxes"]),
            "items": items,
        }

    def _read_history_locked(self, conn: sqlite3.Connection) -> list[dict[str, Any]]:
        rows = conn.execute(
            """
            SELECT id, timestamp, patient_name, pharmacy_name, notes, total_boxes, items_json
            FROM orders
            ORDER BY timestamp DESC
            LIMIT 30
            """
        ).fetchall()
        return [self._row_to_order(row) for row in rows]

    def get_state(self) -> dict[str, Any]:
        """Return full synchronized state from SQLite."""
        with self._lock:
            conn = self._get_conn()
            return {
                "categories": DEFAULT_CATEGORIES,
                "catalog": self._read_catalog_locked(conn),
                "cart": self._read_cart_locked(conn),
                "profile": self._read_profile_locked(conn),
                "history": self._read_history_locked(conn),
            }

    def set_cart_item(self, product_id: str, quantity: Any) -> dict[str, int]:
        """Set or remove a single product quantity in the cart."""
        clean_id = str(product_id or "").strip()
        qty = _clamp_qty(quantity)
        with self._lock:
            conn = self._get_conn()
            with conn:
                if not clean_id or qty == 0:
                    if clean_id:
                        conn.execute("DELETE FROM cart WHERE product_id = ?", (clean_id,))
                else:
                    exists = conn.execute(
                        "SELECT 1 FROM products WHERE id = ?", (clean_id,)
                    ).fetchone()
                    if exists is not None:
                        conn.execute(
                            """
                            INSERT INTO cart (product_id, quantity)
                            VALUES (?, ?)
                            ON CONFLICT(product_id) DO UPDATE SET quantity = excluded.quantity
                            """,
                            (clean_id, qty),
                        )
            return self._read_cart_locked(conn)

    def clear_cart(self) -> dict[str, int]:
        """Empty the cart."""
        with self._lock:
            conn = self._get_conn()
            with conn:
                conn.execute("DELETE FROM cart")
            return {}

    def reorder_from_history(self, order_id: str) -> dict[str, Any] | None:
        """Load a historical order back into the cart, restoring deleted items if needed."""
        with self._lock:
            conn = self._get_conn()
            row = conn.execute(
                """
                SELECT id, timestamp, patient_name, pharmacy_name, notes, total_boxes, items_json
                FROM orders
                WHERE id = ?
                """,
                (order_id,),
            ).fetchone()
            if row is None:
                return None

            order = self._row_to_order(row)
            with conn:
                conn.execute("DELETE FROM cart")
                max_row = conn.execute(
                    "SELECT COALESCE(MAX(sort_order), 0) AS m FROM products"
                ).fetchone()
                next_sort = int(max_row["m"]) + 1

                for idx, item in enumerate(order["items"]):
                    qty = _clamp_qty(item.get("quantity"))
                    if qty <= 0:
                        continue
                    clean = sanitize_product(item, idx)
                    if clean is None:
                        continue
                    exists = conn.execute(
                        "SELECT 1 FROM products WHERE id = ?", (clean["id"],)
                    ).fetchone()
                    if exists is None:
                        conn.execute(
                            """
                            INSERT INTO products (id, category, name, detail, ref, gtin, sort_order, hidden)
                            VALUES (?, ?, ?, ?, ?, ?, ?, 0)
                            """,
                            (
                                clean["id"],
                                clean["category"],
                                clean["name"],
                                clean["detail"],
                                clean["ref"],
                                clean["gtin"],
                                next_sort,
                            ),
                        )
                        next_sort += 1
                    else:
                        # Make sure reordered products become visible again
                        conn.execute(
                            "UPDATE products SET hidden = 0 WHERE id = ?",
                            (clean["id"],),
                        )
                    conn.execute(
                        """
                        INSERT INTO cart (product_id, quantity)
                        VALUES (?, ?)
                        ON CONFLICT(product_id) DO UPDATE SET quantity = excluded.quantity
                        """,
                        (clean["id"], qty),
                    )
            return self.get_state()

    def upsert_product(self, raw: dict[str, Any]) -> tuple[dict[str, Any], bool]:
        """Insert a new product at the top or update an existing one. Returns (product, created)."""
        clean = sanitize_product(raw)
        if clean is None:
            raise ValueError("Le nom du produit est obligatoire")

        with self._lock:
            conn = self._get_conn()
            with conn:
                existing = conn.execute(
                    "SELECT sort_order, hidden FROM products WHERE id = ?",
                    (clean["id"],),
                ).fetchone()
                if existing is not None:
                    if "hidden" in raw:
                        hidden_val = 1 if bool(raw["hidden"]) else 0
                    else:
                        hidden_val = int(existing["hidden"])
                    conn.execute(
                        """
                        UPDATE products
                        SET category = ?, name = ?, detail = ?, ref = ?, gtin = ?, hidden = ?
                        WHERE id = ?
                        """,
                        (
                            clean["category"],
                            clean["name"],
                            clean["detail"],
                            clean["ref"],
                            clean["gtin"],
                            hidden_val,
                            clean["id"],
                        ),
                    )
                    if hidden_val:
                        conn.execute("DELETE FROM cart WHERE product_id = ?", (clean["id"],))
                    clean["hidden"] = bool(hidden_val)
                    return clean, False

                min_row = conn.execute(
                    "SELECT COALESCE(MIN(sort_order), 1) AS m FROM products"
                ).fetchone()
                new_sort = int(min_row["m"]) - 1
                hidden_val = 1 if clean["hidden"] else 0
                conn.execute(
                    """
                    INSERT INTO products (id, category, name, detail, ref, gtin, sort_order, hidden)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    (
                        clean["id"],
                        clean["category"],
                        clean["name"],
                        clean["detail"],
                        clean["ref"],
                        clean["gtin"],
                        new_sort,
                        hidden_val,
                    ),
                )
                return clean, True

    def set_product_hidden(self, product_id: str, hidden: bool) -> bool:
        """Hide or show a single product without deleting it."""
        hidden_int = 1 if hidden else 0
        with self._lock:
            conn = self._get_conn()
            with conn:
                cur = conn.execute(
                    "UPDATE products SET hidden = ? WHERE id = ?",
                    (hidden_int, product_id),
                )
                if cur.rowcount == 0:
                    return False
                if hidden_int:
                    conn.execute("DELETE FROM cart WHERE product_id = ?", (product_id,))
                return True

    def set_category_hidden(self, category: str, hidden: bool) -> int:
        """Hide or show all products in a given category."""
        hidden_int = 1 if hidden else 0
        with self._lock:
            conn = self._get_conn()
            with conn:
                cur = conn.execute(
                    "UPDATE products SET hidden = ? WHERE category = ?",
                    (hidden_int, category),
                )
                if hidden_int:
                    conn.execute(
                        "DELETE FROM cart WHERE product_id IN (SELECT id FROM products WHERE category = ?)",
                        (category,),
                    )
                return int(cur.rowcount)

    def set_all_hidden(self, hidden: bool) -> int:
        """Hide or show every product in the catalog."""
        hidden_int = 1 if hidden else 0
        with self._lock:
            conn = self._get_conn()
            with conn:
                cur = conn.execute("UPDATE products SET hidden = ?", (hidden_int,))
                if hidden_int:
                    conn.execute("DELETE FROM cart")
                return int(cur.rowcount)

    def delete_product(self, product_id: str) -> str | None:
        """Delete a product from catalog and cart. Returns deleted product name if found."""
        with self._lock:
            conn = self._get_conn()
            with conn:
                row = conn.execute(
                    "SELECT name FROM products WHERE id = ?", (product_id,)
                ).fetchone()
                if row is None:
                    return None
                conn.execute("DELETE FROM products WHERE id = ?", (product_id,))
                conn.execute("DELETE FROM cart WHERE product_id = ?", (product_id,))
                return str(row["name"])

    def reset_catalog(self) -> dict[str, Any]:
        """Restore the 57 default Coloplast/Brava/Autres references."""
        with self._lock:
            conn = self._get_conn()
            with conn:
                conn.execute("DELETE FROM products")
                self._seed_default_products_locked(conn)
                conn.execute(
                    "DELETE FROM cart WHERE product_id NOT IN (SELECT id FROM products)"
                )
            return self.get_state()

    def save_profile(self, data: dict[str, Any]) -> dict[str, str]:
        """Persist default patient/pharmacy/notes fields."""
        with self._lock:
            conn = self._get_conn()
            with conn:
                for key in PROFILE_KEYS:
                    if key in data:
                        val = str(data.get(key) or "")
                        if key == "patientName" and not val.strip():
                            val = DEFAULT_PATIENT_NAME
                        conn.execute(
                            "INSERT OR REPLACE INTO profile (key, value) VALUES (?, ?)",
                            (key, val),
                        )
            return self._read_profile_locked(conn)

    def create_order(
        self,
        patient_name: str | None = None,
        pharmacy_name: str | None = None,
        notes: str | None = None,
        items: list[dict[str, Any]] | None = None,
    ) -> dict[str, Any]:
        """Record an order in SQLite and return the stored order entry."""
        with self._lock:
            conn = self._get_conn()
            profile = self._read_profile_locked(conn)

            final_patient = (
                str(patient_name).strip()
                if patient_name is not None
                else profile["patientName"].strip()
            ) or DEFAULT_PATIENT_NAME
            final_pharmacy = (
                str(pharmacy_name).strip()
                if pharmacy_name is not None
                else profile["pharmacyName"].strip()
            )
            final_notes = (
                str(notes).strip()
                if notes is not None
                else profile["notes"].strip()
            )

            normalized_items: list[dict[str, Any]] = []
            if items is None:
                rows = conn.execute(
                    """
                    SELECT p.id, p.ref, p.name, p.detail, p.gtin, p.category, c.quantity
                    FROM cart c
                    INNER JOIN products p ON p.id = c.product_id
                    WHERE c.quantity > 0 AND p.hidden = 0
                    ORDER BY p.sort_order ASC, p.rowid ASC
                    """
                ).fetchall()
                for row in rows:
                    normalized_items.append(
                        {
                            "id": row["id"],
                            "ref": row["ref"],
                            "name": row["name"],
                            "detail": row["detail"],
                            "gtin": row["gtin"],
                            "category": row["category"],
                            "quantity": int(row["quantity"]),
                        }
                    )
            else:
                for idx, raw_item in enumerate(items):
                    qty = _clamp_qty(raw_item.get("quantity"))
                    if qty <= 0:
                        continue
                    clean = sanitize_product(raw_item, idx)
                    if clean is None:
                        continue
                    normalized_items.append({**clean, "quantity": qty})

            if not normalized_items:
                raise ValueError("Ajoutez au moins un article au panier")

            ts_ms = int(time.time() * 1000)
            order_id = f"ord_{ts_ms}"
            total_boxes = sum(int(i["quantity"]) for i in normalized_items)
            items_json = json.dumps(normalized_items, ensure_ascii=False)

            with conn:
                # Ensure uniqueness if two orders happen in the same millisecond
                while (
                    conn.execute(
                        "SELECT 1 FROM orders WHERE id = ?", (order_id,)
                    ).fetchone()
                    is not None
                ):
                    ts_ms += 1
                    order_id = f"ord_{ts_ms}"

                conn.execute(
                    """
                    INSERT INTO orders (
                        id, timestamp, patient_name, pharmacy_name, notes, total_boxes, items_json
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """,
                    (
                        order_id,
                        ts_ms,
                        final_patient,
                        final_pharmacy,
                        final_notes,
                        total_boxes,
                        items_json,
                    ),
                )
                # Keep newest MAX_HISTORY_ORDERS rows
                conn.execute(
                    """
                    DELETE FROM orders
                    WHERE id NOT IN (
                        SELECT id FROM orders ORDER BY timestamp DESC LIMIT ?
                    )
                    """,
                    (MAX_HISTORY_ORDERS,),
                )

            return {
                "id": order_id,
                "timestamp": ts_ms,
                "patientName": final_patient,
                "pharmacyName": final_pharmacy,
                "notes": final_notes,
                "totalBoxes": total_boxes,
                "items": normalized_items,
            }

    def get_order(self, order_id: str) -> dict[str, Any] | None:
        """Fetch a single order by ID."""
        with self._lock:
            conn = self._get_conn()
            row = conn.execute(
                """
                SELECT id, timestamp, patient_name, pharmacy_name, notes, total_boxes, items_json
                FROM orders
                WHERE id = ?
                """,
                (order_id,),
            ).fetchone()
            return self._row_to_order(row) if row is not None else None

    def delete_order(self, order_id: str) -> bool:
        """Delete an order from history."""
        with self._lock:
            conn = self._get_conn()
            with conn:
                cur = conn.execute("DELETE FROM orders WHERE id = ?", (order_id,))
                return cur.rowcount > 0

    def export_config(self) -> dict[str, Any]:
        """Export catalog and profile in JSON backup format."""
        with self._lock:
            conn = self._get_conn()
            return {
                "version": 2,
                "exportedAt": datetime.now(UTC).isoformat(),
                "profile": self._read_profile_locked(conn),
                "catalog": self._read_catalog_locked(conn),
            }

    def import_config(self, parsed: Any) -> dict[str, Any]:
        """Import catalog and/or profile JSON backup into SQLite."""
        imported_catalog: list[Any] | None = None
        imported_profile: dict[str, Any] | None = None

        if isinstance(parsed, list):
            imported_catalog = parsed
        elif isinstance(parsed, dict):
            if isinstance(parsed.get("catalog"), list):
                imported_catalog = parsed["catalog"]
            if isinstance(parsed.get("profile"), dict):
                imported_profile = parsed["profile"]
        else:
            raise ValueError("Format JSON invalide")

        if imported_catalog is None and imported_profile is None:
            raise ValueError("Format JSON invalide")

        clean_catalog: list[dict[str, str]] | None = None
        if imported_catalog is not None:
            seen_ids: set[str] = set()
            clean_catalog = []
            for idx, raw in enumerate(imported_catalog):
                clean = sanitize_product(raw, idx)
                if clean is None or clean["id"] in seen_ids:
                    continue
                seen_ids.add(clean["id"])
                clean_catalog.append(clean)
            if not clean_catalog:
                raise ValueError("Catalogue vide")

        with self._lock:
            conn = self._get_conn()
            with conn:
                if clean_catalog is not None:
                    conn.execute("DELETE FROM products")
                    conn.executemany(
                        """
                        INSERT INTO products (id, category, name, detail, ref, gtin, sort_order, hidden)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                        [
                            (
                                p["id"],
                                p["category"],
                                p["name"],
                                p["detail"],
                                p["ref"],
                                p["gtin"],
                                idx + 1,
                                1 if p.get("hidden") else 0,
                            )
                            for idx, p in enumerate(clean_catalog)
                        ],
                    )
                    conn.execute(
                        "DELETE FROM cart WHERE product_id NOT IN (SELECT id FROM products WHERE hidden = 0)"
                    )

                if imported_profile is not None:
                    for key in PROFILE_KEYS:
                        val = str(imported_profile.get(key) or "")
                        if key == "patientName" and not val.strip():
                            val = DEFAULT_PATIENT_NAME
                        conn.execute(
                            "INSERT OR REPLACE INTO profile (key, value) VALUES (?, ?)",
                            (key, val),
                        )

            return self.get_state()
