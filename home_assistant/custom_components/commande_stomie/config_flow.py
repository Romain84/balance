"""Config flow for Commande Stomie."""

from __future__ import annotations

from typing import Any

import voluptuous as vol

from homeassistant.config_entries import ConfigFlow, ConfigFlowResult

from .const import CONF_SIDEBAR_TITLE, DEFAULT_SIDEBAR_TITLE, DOMAIN


class CommandeStomieConfigFlow(ConfigFlow, domain=DOMAIN):
    """Handle a single-instance config flow for Commande Stomie."""

    VERSION = 1

    async def async_step_user(
        self, user_input: dict[str, Any] | None = None
    ) -> ConfigFlowResult:
        """Handle the initial UI setup step."""
        await self.async_set_unique_id(DOMAIN)
        self._abort_if_unique_id_configured()

        if user_input is not None:
            title = (
                str(user_input.get(CONF_SIDEBAR_TITLE) or DEFAULT_SIDEBAR_TITLE).strip()
                or DEFAULT_SIDEBAR_TITLE
            )
            return self.async_create_entry(
                title=title,
                data={CONF_SIDEBAR_TITLE: title},
            )

        schema = vol.Schema(
            {
                vol.Optional(
                    CONF_SIDEBAR_TITLE, default=DEFAULT_SIDEBAR_TITLE
                ): str,
            }
        )
        return self.async_show_form(step_id="user", data_schema=schema)
