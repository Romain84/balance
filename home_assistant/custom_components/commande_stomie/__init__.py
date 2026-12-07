"""Commande Stomie custom integration for Home Assistant.

Provides an integrated SQLite database (/config/commande_stomie.db), authenticated
HTTP API endpoints, server-side A4 vector PDF generation, and a native mobile-first
Home Assistant sidebar panel.
"""

from __future__ import annotations

import logging
from pathlib import Path
from typing import Any

from homeassistant.components import frontend, panel_custom
from homeassistant.components.http import StaticPathConfig
from homeassistant.config_entries import ConfigEntry
from homeassistant.const import EVENT_HOMEASSISTANT_STOP
from homeassistant.core import Event, HomeAssistant
from homeassistant.helpers import config_validation as cv
from homeassistant.helpers.typing import ConfigType

from .api import register_api_views
from .const import (
    CONF_SIDEBAR_TITLE,
    DB_FILENAME,
    DEFAULT_SIDEBAR_TITLE,
    DOMAIN,
    PANEL_ICON,
    PANEL_URL_PATH,
    STATIC_URL_PATH,
    VERSION,
    WEBCOMPONENT_NAME,
)
from .database import StomaDatabase

_LOGGER = logging.getLogger(__name__)

CONFIG_SCHEMA = cv.config_entry_only_config_schema(DOMAIN)


async def async_setup(hass: HomeAssistant, config: ConfigType) -> bool:
    """Set up Commande Stomie domain storage."""
    hass.data.setdefault(DOMAIN, {})
    return True


async def async_setup_entry(hass: HomeAssistant, entry: ConfigEntry) -> bool:
    """Set up Commande Stomie from a config entry."""
    domain_data: dict[str, Any] = hass.data.setdefault(DOMAIN, {})

    db_path = hass.config.path(DB_FILENAME)
    db = StomaDatabase(db_path)
    await hass.async_add_executor_job(db.initialize)
    domain_data["db"] = db

    if not domain_data.get("routes_registered"):
        frontend_dir = Path(__file__).parent / "frontend"
        await hass.http.async_register_static_paths(
            [
                StaticPathConfig(
                    url_path=STATIC_URL_PATH,
                    path=str(frontend_dir),
                    cache_headers=False,
                )
            ]
        )
        register_api_views(hass)
        domain_data["routes_registered"] = True

    sidebar_title = (
        str(entry.data.get(CONF_SIDEBAR_TITLE) or DEFAULT_SIDEBAR_TITLE).strip()
        or DEFAULT_SIDEBAR_TITLE
    )

    if domain_data.get("panel_registered"):
        frontend.async_remove_panel(hass, PANEL_URL_PATH)

    await panel_custom.async_register_panel(
        hass,
        frontend_url_path=PANEL_URL_PATH,
        webcomponent_name=WEBCOMPONENT_NAME,
        sidebar_title=sidebar_title,
        sidebar_icon=PANEL_ICON,
        module_url=f"{STATIC_URL_PATH}/commande-stomie-panel.js?v={VERSION}",
        require_admin=False,
    )
    domain_data["panel_registered"] = True

    async def _async_close_db(_event: Event) -> None:
        await hass.async_add_executor_job(db.close)

    entry.async_on_unload(
        hass.bus.async_listen_once(EVENT_HOMEASSISTANT_STOP, _async_close_db)
    )

    _LOGGER.info(
        "Commande Stomie initialisé (SQLite: %s, panneau: /%s)",
        db_path,
        PANEL_URL_PATH,
    )
    return True


async def async_unload_entry(hass: HomeAssistant, entry: ConfigEntry) -> bool:
    """Unload Commande Stomie config entry."""
    domain_data: dict[str, Any] = hass.data.get(DOMAIN, {})

    if domain_data.get("panel_registered"):
        frontend.async_remove_panel(hass, PANEL_URL_PATH)
        domain_data["panel_registered"] = False

    db: StomaDatabase | None = domain_data.pop("db", None)
    if db is not None:
        await hass.async_add_executor_job(db.close)

    return True
