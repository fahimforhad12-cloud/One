import json
import threading
import unittest
import urllib.error
import urllib.request
from http.server import ThreadingHTTPServer

from ac_bridge.drivers import Driver
from ac_bridge.drivers.mock import MockDriver
from ac_bridge.server import make_handler

TOKEN = "test-token"


class FailingDriver(Driver):
    def turn_on(self):
        raise OSError("device offline")


class ServerTest(unittest.TestCase):
    def start(self, driver):
        server = ThreadingHTTPServer(("127.0.0.1", 0), make_handler(driver, TOKEN))
        threading.Thread(target=server.serve_forever, daemon=True).start()
        self.addCleanup(server.server_close)
        self.addCleanup(server.shutdown)
        self.base = f"http://127.0.0.1:{server.server_address[1]}"

    def call(self, method, path, token=TOKEN):
        headers = {"Authorization": f"Bearer {token}"} if token else {}
        req = urllib.request.Request(self.base + path, method=method, headers=headers,
                                     data=b"" if method == "POST" else None)
        try:
            with urllib.request.urlopen(req) as resp:
                return resp.status, json.loads(resp.read())
        except urllib.error.HTTPError as e:
            return e.code, json.loads(e.read())

    def test_on_off_status(self):
        self.start(MockDriver())
        self.assertEqual(self.call("POST", "/ac/on"), (200, {"ok": True, "state": "on", "message": "AC turned on"}))
        self.assertEqual(self.call("GET", "/ac/status")[1]["message"], "The AC is on")
        self.assertEqual(self.call("POST", "/ac/off")[1]["state"], "off")

    def test_toggle(self):
        self.start(MockDriver())
        self.assertEqual(self.call("POST", "/ac/toggle")[1]["state"], "on")
        self.assertEqual(self.call("POST", "/ac/toggle")[1]["state"], "off")

    def test_rejects_bad_token(self):
        self.start(MockDriver())
        self.assertEqual(self.call("POST", "/ac/on", token="wrong")[0], 401)
        self.assertEqual(self.call("POST", "/ac/on", token=None)[0], 401)

    def test_unknown_route_and_wrong_method(self):
        self.start(MockDriver())
        self.assertEqual(self.call("GET", "/ac/on")[0], 404)
        self.assertEqual(self.call("POST", "/nope")[0], 404)

    def test_driver_error(self):
        self.start(FailingDriver())
        status, body = self.call("POST", "/ac/on")
        self.assertEqual(status, 502)
        self.assertIn("device offline", body["message"])


if __name__ == "__main__":
    unittest.main()
