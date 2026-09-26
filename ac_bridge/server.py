"""Tiny HTTP API that Siri Shortcuts calls to switch the AC.

Endpoints (all require the header `Authorization: Bearer <token>`):
    POST /ac/on      turn the AC on
    POST /ac/off     turn the AC off
    POST /ac/toggle  flip the current state
    GET  /ac/status  report the current state
Every response is JSON: {"ok": true, "state": "on", "message": "AC is on"}.
The "message" field is short enough for Siri to read aloud.
"""
import argparse
import hmac
import json
import logging
import os
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

from .drivers import load_driver

log = logging.getLogger("ac_bridge")


def load_config(path):
    with open(path) as f:
        config = json.load(f)
    # Let the token live outside the config file if preferred.
    config["token"] = os.environ.get("AC_BRIDGE_TOKEN", config.get("token", ""))
    if not config["token"]:
        raise SystemExit("Set a token in the config file or AC_BRIDGE_TOKEN")
    return config


def make_handler(driver, token):
    lock = threading.Lock()

    class Handler(BaseHTTPRequestHandler):
        def _reply(self, status, payload):
            body = json.dumps(payload).encode()
            self.send_response(status)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)

        def _authorized(self):
            header = self.headers.get("Authorization", "")
            supplied = header[len("Bearer "):] if header.startswith("Bearer ") else ""
            return hmac.compare_digest(supplied.encode(), token.encode())

        def _handle(self, method):
            path = self.path.split("?", 1)[0].rstrip("/")
            if not self._authorized():
                return self._reply(401, {"ok": False, "message": "Unauthorized"})

            actions = {
                ("POST", "/ac/on"): "on",
                ("POST", "/ac/off"): "off",
                ("POST", "/ac/toggle"): "toggle",
                ("GET", "/ac/status"): "status",
            }
            action = actions.get((method, path))
            if action is None:
                return self._reply(404, {"ok": False, "message": "Not found"})

            try:
                with lock:
                    if action == "toggle":
                        action = "off" if driver.state() == "on" else "on"
                    if action == "on":
                        driver.turn_on()
                    elif action == "off":
                        driver.turn_off()
                    state = driver.state()
            except Exception as e:
                log.exception("Driver failed")
                return self._reply(502, {"ok": False, "message": f"Couldn't reach the AC: {e}"})

            if action == "status":
                message = f"The AC is {state}" if state != "unknown" else "I don't know if the AC is on"
            else:
                message = f"AC turned {action}"
            return self._reply(200, {"ok": True, "state": state, "message": message})

        def do_GET(self):
            self._handle("GET")

        def do_POST(self):
            self._handle("POST")

        def log_message(self, fmt, *args):
            log.info("%s - %s", self.address_string(), fmt % args)

    return Handler


def main(argv=None):
    parser = argparse.ArgumentParser(description="Siri -> AC bridge")
    parser.add_argument("--config", default="config.json")
    parser.add_argument("--host", default="0.0.0.0")
    parser.add_argument("--port", type=int, default=8765)
    args = parser.parse_args(argv)

    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
    config = load_config(args.config)
    driver = load_driver(config)
    server = ThreadingHTTPServer((args.host, args.port), make_handler(driver, config["token"]))
    log.info("Listening on http://%s:%d using %s driver", args.host, args.port, config.get("driver", "mock"))
    server.serve_forever()


if __name__ == "__main__":
    main()
