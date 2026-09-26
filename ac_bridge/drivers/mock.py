from . import Driver


class MockDriver(Driver):
    """In-memory driver for testing the Siri setup without real hardware."""

    def __init__(self):
        self._state = "off"

    def turn_on(self):
        self._state = "on"

    def turn_off(self):
        self._state = "off"

    def state(self):
        return self._state
