"""Authenticated HTTP API views for the Commande Stomie integration."""

from __future__ import annotations

from datetime import timedelta
from http import HTTPStatus
from typing import Any

from aiohttp import web

from homeassistant.components.http import HomeAssistantView
from homeassistant.components.http.auth import async_sign_path
from homeassistant.core import HomeAssistant

from .const import DOMAIN
from .database import StomaDatabase
from .pdf_generator import build_pdf_filename, generate_pharmacy_order_pdf


def _get_db(hass: HomeAssistant) -> StomaDatabase | None:
    domain_data = hass.data.get(DOMAIN)
    if not isinstance(domain_data, dict):
        return None
    return domain_data.get("db")


def _sign_order_pdf_urls(
    hass: HomeAssistant, order: dict[str, Any]
) -> dict[str, str]:
    order_id = order["id"]
    expiration = timedelta(minutes=10)
    download_path = f"/api/{DOMAIN}/orders/{order_id}/pdf"
    preview_path = f"/api/{DOMAIN}/orders/{order_id}/pdf/preview"
    return {
        "pdf_url": async_sign_path(hass, download_path, expiration),
        "inline_pdf_url": async_sign_path(hass, preview_path, expiration),
        "filename": build_pdf_filename(
            order.get("patientName") or "", order.get("timestamp")
        ),
    }


class StomaStateView(HomeAssistantView):
    """Return complete synchronized state (catalog, cart, profile, history)."""

    url = f"/api/{DOMAIN}/state"
    name = f"api:{DOMAIN}:state"
    requires_auth = True

    async def get(self, request: web.Request) -> web.Response:
        hass: HomeAssistant = request.app["hass"]
        db = _get_db(hass)
        if db is None:
            return self.json_message(
                "Intégration non initialisée", HTTPStatus.SERVICE_UNAVAILABLE
            )
        state = await hass.async_add_executor_job(db.get_state)
        return self.json(state)


class StomaCartView(HomeAssistantView):
    """Update cart quantity, clear cart, or reorder from history."""

    url = f"/api/{DOMAIN}/cart"
    name = f"api:{DOMAIN}:cart"
    requires_auth = True

    async def post(self, request: web.Request) -> web.Response:
        hass: HomeAssistant = request.app["hass"]
        db = _get_db(hass)
        if db is None:
            return self.json_message(
                "Intégration non initialisée", HTTPStatus.SERVICE_UNAVAILABLE
            )
        try:
            body = await request.json()
        except ValueError:
            return self.json_message("JSON invalide", HTTPStatus.BAD_REQUEST)

        action = str(body.get("action") or "set")
        if action == "clear":
            cart = await hass.async_add_executor_job(db.clear_cart)
            return self.json({"cart": cart})

        if action == "reorder":
            order_id = str(body.get("orderId") or "").strip()
            if not order_id:
                return self.json_message("orderId requis", HTTPStatus.BAD_REQUEST)
            state = await hass.async_add_executor_job(
                db.reorder_from_history, order_id
            )
            if state is None:
                return self.json_message(
                    "Commande introuvable", HTTPStatus.NOT_FOUND
                )
            return self.json(state)

        product_id = str(body.get("productId") or "").strip()
        if not product_id:
            return self.json_message("productId requis", HTTPStatus.BAD_REQUEST)
        quantity = body.get("quantity", 0)
        cart = await hass.async_add_executor_job(
            db.set_cart_item, product_id, quantity
        )
        return self.json({"cart": cart})


class StomaProductsView(HomeAssistantView):
    """Add or update a catalog product."""

    url = f"/api/{DOMAIN}/products"
    name = f"api:{DOMAIN}:products"
    requires_auth = True

    async def post(self, request: web.Request) -> web.Response:
        hass: HomeAssistant = request.app["hass"]
        db = _get_db(hass)
        if db is None:
            return self.json_message(
                "Intégration non initialisée", HTTPStatus.SERVICE_UNAVAILABLE
            )
        try:
            body = await request.json()
        except ValueError:
            return self.json_message("JSON invalide", HTTPStatus.BAD_REQUEST)

        try:
            product, created = await hass.async_add_executor_job(
                db.upsert_product, body
            )
        except ValueError as err:
            return self.json_message(str(err), HTTPStatus.BAD_REQUEST)

        state = await hass.async_add_executor_job(db.get_state)
        return self.json({"product": product, "created": created, "state": state})


class StomaProductDeleteView(HomeAssistantView):
    """Delete a catalog product by ID."""

    url = f"/api/{DOMAIN}/products/{{product_id}}"
    name = f"api:{DOMAIN}:product_delete"
    requires_auth = True

    async def delete(
        self, request: web.Request, product_id: str
    ) -> web.Response:
        hass: HomeAssistant = request.app["hass"]
        db = _get_db(hass)
        if db is None:
            return self.json_message(
                "Intégration non initialisée", HTTPStatus.SERVICE_UNAVAILABLE
            )
        deleted_name = await hass.async_add_executor_job(
            db.delete_product, product_id
        )
        if deleted_name is None:
            return self.json_message("Produit introuvable", HTTPStatus.NOT_FOUND)
        state = await hass.async_add_executor_job(db.get_state)
        return self.json({"deletedName": deleted_name, "state": state})


class StomaProductsResetView(HomeAssistantView):
    """Restore the 57 default references."""

    url = f"/api/{DOMAIN}/products/reset"
    name = f"api:{DOMAIN}:products_reset"
    requires_auth = True

    async def post(self, request: web.Request) -> web.Response:
        hass: HomeAssistant = request.app["hass"]
        db = _get_db(hass)
        if db is None:
            return self.json_message(
                "Intégration non initialisée", HTTPStatus.SERVICE_UNAVAILABLE
            )
        state = await hass.async_add_executor_job(db.reset_catalog)
        return self.json(state)


class StomaProductsVisibilityView(HomeAssistantView):
    """Hide or show products (single item, whole category, or all) without deleting them."""

    url = f"/api/{DOMAIN}/products/visibility"
    name = f"api:{DOMAIN}:products_visibility"
    requires_auth = True

    async def post(self, request: web.Request) -> web.Response:
        hass: HomeAssistant = request.app["hass"]
        db = _get_db(hass)
        if db is None:
            return self.json_message(
                "Intégration non initialisée", HTTPStatus.SERVICE_UNAVAILABLE
            )
        try:
            body = await request.json()
        except ValueError:
            return self.json_message("JSON invalide", HTTPStatus.BAD_REQUEST)
        if not isinstance(body, dict):
            return self.json_message("Objet JSON attendu", HTTPStatus.BAD_REQUEST)

        hidden = bool(body.get("hidden", False))

        if body.get("all"):
            await hass.async_add_executor_job(db.set_all_hidden, hidden)
        elif body.get("category"):
            category = str(body.get("category")).strip()
            await hass.async_add_executor_job(
                db.set_category_hidden, category, hidden
            )
        elif body.get("productId"):
            product_id = str(body.get("productId")).strip()
            found = await hass.async_add_executor_job(
                db.set_product_hidden, product_id, hidden
            )
            if not found:
                return self.json_message("Produit introuvable", HTTPStatus.NOT_FOUND)
        else:
            return self.json_message(
                "productId, category ou all requis", HTTPStatus.BAD_REQUEST
            )

        state = await hass.async_add_executor_job(db.get_state)
        return self.json(state)


class StomaProfileView(HomeAssistantView):
    """Save default patient/pharmacy/notes profile."""

    url = f"/api/{DOMAIN}/profile"
    name = f"api:{DOMAIN}:profile"
    requires_auth = True

    async def post(self, request: web.Request) -> web.Response:
        hass: HomeAssistant = request.app["hass"]
        db = _get_db(hass)
        if db is None:
            return self.json_message(
                "Intégration non initialisée", HTTPStatus.SERVICE_UNAVAILABLE
            )
        try:
            body = await request.json()
        except ValueError:
            return self.json_message("JSON invalide", HTTPStatus.BAD_REQUEST)
        if not isinstance(body, dict):
            return self.json_message("Objet JSON attendu", HTTPStatus.BAD_REQUEST)

        profile = await hass.async_add_executor_job(db.save_profile, body)
        return self.json({"profile": profile})


class StomaOrdersView(HomeAssistantView):
    """Create a new order in SQLite and return signed PDF download URLs."""

    url = f"/api/{DOMAIN}/orders"
    name = f"api:{DOMAIN}:orders"
    requires_auth = True

    async def post(self, request: web.Request) -> web.Response:
        hass: HomeAssistant = request.app["hass"]
        db = _get_db(hass)
        if db is None:
            return self.json_message(
                "Intégration non initialisée", HTTPStatus.SERVICE_UNAVAILABLE
            )
        try:
            body = await request.json()
        except ValueError:
            body = {}

        if not isinstance(body, dict):
            body = {}

        # Optional inline profile save (patientName / notes edited right before ordering)
        profile_patch = {
            k: body[k]
            for k in ("patientName", "pharmacyName", "pharmacyEmail", "notes")
            if k in body
        }
        if profile_patch:
            await hass.async_add_executor_job(db.save_profile, profile_patch)

        try:
            order = await hass.async_add_executor_job(
                db.create_order,
                body.get("patientName"),
                body.get("pharmacyName"),
                body.get("notes"),
                body.get("items"),
            )
        except ValueError as err:
            return self.json_message(str(err), HTTPStatus.BAD_REQUEST)

        state = await hass.async_add_executor_job(db.get_state)
        urls = _sign_order_pdf_urls(hass, order)
        return self.json({"order": order, **urls, "state": state})


class StomaOrderDeleteView(HomeAssistantView):
    """Delete a historical order by ID."""

    url = f"/api/{DOMAIN}/orders/{{order_id}}"
    name = f"api:{DOMAIN}:order_delete"
    requires_auth = True

    async def delete(
        self, request: web.Request, order_id: str
    ) -> web.Response:
        hass: HomeAssistant = request.app["hass"]
        db = _get_db(hass)
        if db is None:
            return self.json_message(
                "Intégration non initialisée", HTTPStatus.SERVICE_UNAVAILABLE
            )
        deleted = await hass.async_add_executor_job(db.delete_order, order_id)
        if not deleted:
            return self.json_message("Commande introuvable", HTTPStatus.NOT_FOUND)
        state = await hass.async_add_executor_job(db.get_state)
        return self.json({"deleted": True, "state": state})


class StomaOrderPdfLinkView(HomeAssistantView):
    """Return short-lived signed download & preview PDF URLs for an existing order."""

    url = f"/api/{DOMAIN}/orders/{{order_id}}/pdf_link"
    name = f"api:{DOMAIN}:order_pdf_link"
    requires_auth = True

    async def post(
        self, request: web.Request, order_id: str
    ) -> web.Response:
        hass: HomeAssistant = request.app["hass"]
        db = _get_db(hass)
        if db is None:
            return self.json_message(
                "Intégration non initialisée", HTTPStatus.SERVICE_UNAVAILABLE
            )
        order = await hass.async_add_executor_job(db.get_order, order_id)
        if order is None:
            return self.json_message("Commande introuvable", HTTPStatus.NOT_FOUND)
        return self.json(_sign_order_pdf_urls(hass, order))


class _BaseStomaOrderPdfView(HomeAssistantView):
    """Generate and stream an A4 vector PDF for an order (works with authSig)."""

    requires_auth = True
    disposition = "attachment"

    async def get(
        self, request: web.Request, order_id: str
    ) -> web.StreamResponse:
        hass: HomeAssistant = request.app["hass"]
        db = _get_db(hass)
        if db is None:
            return self.json_message(
                "Intégration non initialisée", HTTPStatus.SERVICE_UNAVAILABLE
            )
        order = await hass.async_add_executor_job(db.get_order, order_id)
        if order is None:
            return self.json_message("Commande introuvable", HTTPStatus.NOT_FOUND)

        pdf_bytes = await hass.async_add_executor_job(
            lambda: generate_pharmacy_order_pdf(
                patient_name=order.get("patientName") or "",
                pharmacy_info=order.get("pharmacyName") or "",
                notes=order.get("notes") or "",
                items=order.get("items") or [],
                timestamp_ms=order.get("timestamp"),
                period_label="Commande Pharmacie",
            )
        )
        filename = build_pdf_filename(
            order.get("patientName") or "", order.get("timestamp")
        )
        return web.Response(
            body=pdf_bytes,
            status=HTTPStatus.OK,
            headers={
                "Content-Type": "application/pdf",
                "Content-Disposition": f'{self.disposition}; filename="{filename}"',
                "Cache-Control": "no-store",
            },
        )


class StomaOrderPdfDownloadView(_BaseStomaOrderPdfView):
    """Download A4 vector PDF as attachment."""

    url = f"/api/{DOMAIN}/orders/{{order_id}}/pdf"
    name = f"api:{DOMAIN}:order_pdf"
    disposition = "attachment"


class StomaOrderPdfPreviewView(_BaseStomaOrderPdfView):
    """Open A4 vector PDF inline for clean viewing / printing."""

    url = f"/api/{DOMAIN}/orders/{{order_id}}/pdf/preview"
    name = f"api:{DOMAIN}:order_pdf_preview"
    disposition = "inline"


class StomaConfigExportView(HomeAssistantView):
    """Export catalog and profile as JSON."""

    url = f"/api/{DOMAIN}/config/export"
    name = f"api:{DOMAIN}:config_export"
    requires_auth = True

    async def get(self, request: web.Request) -> web.Response:
        hass: HomeAssistant = request.app["hass"]
        db = _get_db(hass)
        if db is None:
            return self.json_message(
                "Intégration non initialisée", HTTPStatus.SERVICE_UNAVAILABLE
            )
        payload = await hass.async_add_executor_job(db.export_config)
        return self.json(payload)


class StomaConfigImportView(HomeAssistantView):
    """Import catalog and/or profile JSON backup."""

    url = f"/api/{DOMAIN}/config/import"
    name = f"api:{DOMAIN}:config_import"
    requires_auth = True

    async def post(self, request: web.Request) -> web.Response:
        hass: HomeAssistant = request.app["hass"]
        db = _get_db(hass)
        if db is None:
            return self.json_message(
                "Intégration non initialisée", HTTPStatus.SERVICE_UNAVAILABLE
            )
        try:
            body = await request.json()
        except ValueError:
            return self.json_message("Fichier JSON invalide", HTTPStatus.BAD_REQUEST)

        try:
            state = await hass.async_add_executor_job(db.import_config, body)
        except ValueError as err:
            return self.json_message(str(err), HTTPStatus.BAD_REQUEST)
        return self.json(state)


def register_api_views(hass: HomeAssistant) -> None:
    """Register all HTTP API views once."""
    views = (
        StomaStateView(),
        StomaCartView(),
        StomaProductsView(),
        StomaProductsResetView(),
        StomaProductsVisibilityView(),
        StomaProductDeleteView(),
        StomaProfileView(),
        StomaOrdersView(),
        StomaOrderDeleteView(),
        StomaOrderPdfLinkView(),
        StomaOrderPdfDownloadView(),
        StomaOrderPdfPreviewView(),
        StomaConfigExportView(),
        StomaConfigImportView(),
    )
    for view in views:
        hass.http.register_view(view)
