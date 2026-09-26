"""Capture IR codes from your AC remote with a Broadlink blaster.

    python -m ac_bridge.learn --host 192.168.1.50

Point the AC remote at the Broadlink and press the button when prompted.
Paste the printed codes into config.json as on_code / off_code.
"""
import argparse
import base64
import time


def learn(device, label, wait=20):
    input(f"Press Enter, then press the AC remote's {label} button...")
    device.enter_learning()
    deadline = time.time() + wait
    while time.time() < deadline:
        time.sleep(1)
        try:
            return base64.b64encode(device.check_data()).decode()
        except Exception:
            continue
    raise SystemExit(f"No IR signal received for {label}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--host", required=True, help="IP address of the Broadlink device")
    args = parser.parse_args()

    import broadlink

    device = broadlink.hello(args.host)
    device.auth()
    on_code = learn(device, "ON")
    off_code = learn(device, "OFF")
    print("\nAdd these to config.json under \"broadlink\":")
    print(f'  "on_code": "{on_code}",')
    print(f'  "off_code": "{off_code}"')


if __name__ == "__main__":
    main()
