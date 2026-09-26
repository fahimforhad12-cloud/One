"""AC drivers. Each driver exposes turn_on(), turn_off() and state()."""


class Driver:
    def turn_on(self):
        raise NotImplementedError

    def turn_off(self):
        raise NotImplementedError

    def state(self):
        """Return "on", "off", or "unknown"."""
        return "unknown"


def load_driver(config):
    kind = config.get("driver", "mock")
    options = config.get(kind, {})
    if kind == "mock":
        from .mock import MockDriver
        return MockDriver()
    if kind == "broadlink":
        from .broadlink_ir import BroadlinkDriver
        return BroadlinkDriver(**options)
    if kind == "home_assistant":
        from .home_assistant import HomeAssistantDriver
        return HomeAssistantDriver(**options)
    raise ValueError(f"Unknown driver: {kind!r}")
