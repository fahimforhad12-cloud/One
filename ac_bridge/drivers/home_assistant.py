"""Control any AC that Home Assistant already knows about (a `climate.*` entity).

This covers Wi-Fi ACs from Daikin, LG ThinQ, Midea, Tuya, Sensibo, ESPHome, etc.
"""
import json
import urllib.request

from . import Driver


class HomeAssistantDriver(Driver):
    def __init__(self, url, token, entity_id, on_mode="cool", timeout=10):
        self._url = url.rstrip("/")
        self._token = token
        self._entity_id = entity_id
        self._on_mode = on_mode
        self._timeout = timeout

    def _request(self, method, path, body=None):
        data = json.dumps(body).encode() if body is not None else None
        req = urllib.request.Request(
            f"{self._url}{path}",
            data=data,
            method=method,
            headers={
                "Authorization": f"Bearer {self._token}",
                "Content-Type": "application/json",
            },
        )
        with urllib.request.urlopen(req, timeout=self._timeout) as resp:
            return json.loads(resp.read() or b"null")

    def _set_mode(self, mode):
        self._request(
            "POST",
            "/api/services/climate/set_hvac_mode",
            {"entity_id": self._entity_id, "hvac_mode": mode},
        )

    def turn_on(self):
        self._set_mode(self._on_mode)

    def turn_off(self):
        self._set_mode("off")

    def state(self):
        data = self._request("GET", f"/api/states/{self._entity_id}")
        mode = data.get("state") if data else None
        if mode in (None, "unavailable", "unknown"):
            return "unknown"
        return "off" if mode == "off" else "on"
