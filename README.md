# One — Siri AC control

Say **"Hey Siri, AC on"** or **"Hey Siri, AC off"** and your air conditioner switches.

```
iPhone / Apple Watch / HomePod
   │  Siri Shortcut → "Get Contents of URL"
   ▼
ac_bridge (this repo, runs on a Raspberry Pi / home PC)
   │  driver
   ▼
Broadlink IR blaster ──IR──▶ AC        or        Home Assistant ──▶ Wi-Fi AC
```

## 1. Pick a driver

| Your AC | Driver | What you need |
|---|---|---|
| Normal AC with an IR remote | `broadlink` | A Broadlink RM4 mini / RM4 pro (~$25) on your Wi-Fi |
| Wi-Fi AC (Daikin, LG, Midea, Tuya, Sensibo, ESPHome…) already in Home Assistant | `home_assistant` | Home Assistant URL + long-lived access token + the `climate.*` entity id |
| Just trying it out | `mock` | Nothing |

## 2. Install and configure

Python 3.9+ is required. The core has no dependencies.

```bash
pip install broadlink        # only for the broadlink driver
cp config.example.json config.json
```

Edit `config.json`:

- `token`: a long random secret, e.g. `python3 -c "import secrets; print(secrets.token_urlsafe(32))"`.
  You can also set it with the `AC_BRIDGE_TOKEN` environment variable.
- `driver`: `broadlink`, `home_assistant` or `mock`.
- Fill in the matching section.

**Broadlink:** capture your remote's ON and OFF buttons and paste the output into `config.json`:

```bash
python3 -m ac_bridge.learn --host 192.168.1.50
```

## 3. Run the bridge

```bash
python3 -m ac_bridge --config config.json --port 8765
```

Test it:

```bash
curl -X POST -H "Authorization: Bearer YOUR_TOKEN" http://<bridge-ip>:8765/ac/on
```

| Method | Path | Action |
|---|---|---|
| POST | `/ac/on` | turn on |
| POST | `/ac/off` | turn off |
| POST | `/ac/toggle` | flip state |
| GET | `/ac/status` | report state |

Each response looks like `{"ok": true, "state": "on", "message": "AC turned on"}`.

To start it on boot on a Raspberry Pi, see [`deploy/ac-bridge.service`](deploy/ac-bridge.service).

## 4. Create the Siri Shortcuts

On the iPhone, open **Shortcuts → +** and build this:

1. Add the action **Get Contents of URL**.
   - URL: `http://<bridge-ip>:8765/ac/on`
   - Method: **POST**
   - Headers: `Authorization` = `Bearer YOUR_TOKEN`
2. Add **Get Dictionary Value**: key `message`.
3. Add **Speak Text** or **Show Result** with that value. Siri reads back "AC turned on".
4. Rename the shortcut **AC On**. The shortcut's name is the Siri phrase.

Duplicate it as **AC Off** (`/ac/off`), and optionally **Is the AC on** (`GET /ac/status`).

Now say *"Hey Siri, AC on"*.

### Controlling it away from home

The shortcut above only works on your home Wi-Fi. To use it from anywhere, either:

- install **Tailscale** on the bridge and the iPhone and use the Tailscale IP (recommended, no open ports), or
- put the bridge behind an HTTPS reverse proxy or Cloudflare Tunnel. Never expose plain HTTP to the internet, because the token would travel unencrypted.

### Bonus automations

In **Shortcuts → Automation** you can trigger the same shortcuts automatically, for example "When I arrive home → AC On" or "At 1:00 AM → AC Off".

## Adding another AC type

Create a class in `ac_bridge/drivers/` with `turn_on()`, `turn_off()` and `state()`, then register it in `load_driver()` in `ac_bridge/drivers/__init__.py`.

## Tests

```bash
python3 -m unittest
```
