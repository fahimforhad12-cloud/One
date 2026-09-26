"""Control an IR-remote AC through a Broadlink RM blaster (RM4 mini, RM4 pro, ...).

IR is one-way, so the state reported is the last command sent, not what the
AC is actually doing. Capture the codes with `python -m ac_bridge.learn`.
"""
import base64

from . import Driver


class BroadlinkDriver(Driver):
    def __init__(self, host, on_code, off_code, timeout=5):
        try:
            import broadlink
        except ImportError as e:
            raise RuntimeError("Install the broadlink package: pip install broadlink") from e
        self._device = broadlink.hello(host, timeout=timeout)
        self._device.auth()
        self._on = base64.b64decode(on_code)
        self._off = base64.b64decode(off_code)
        self._state = "unknown"

    def turn_on(self):
        self._device.send_data(self._on)
        self._state = "on"

    def turn_off(self):
        self._device.send_data(self._off)
        self._state = "off"

    def state(self):
        return self._state
