"""Temporarily serve a verified public install folder on a trusted private LAN."""
import argparse
import ipaddress
from http.server import HTTPServer, BaseHTTPRequestHandler
from pathlib import Path
import secrets
import sys
import time

from check_package import inspect, require


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jad", type=Path)
    parser.add_argument("--bind", required=True, help="Mac's private Wi-Fi IPv4 address")
    parser.add_argument("--port", type=int, default=8080)
    parser.add_argument("--minutes", type=int, default=10)
    args = parser.parse_args()
    addr = ipaddress.IPv4Address(args.bind)
    require(addr.is_loopback or any(addr in ipaddress.IPv4Network(n) for n in
            ("10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16")), "Bind to one local LAN address")
    require(1024 <= args.port <= 65535 and 1 <= args.minutes <= 30, "Port 1024..65535, duration 1..30 minutes")
    _, version, files = inspect(args.jad)
    prefix = "/" + secrets.token_hex(8) + "/"
    allowed = {prefix + key: value for key, value in files.items()}

    class Handler(BaseHTTPRequestHandler):
        def setup(self):
            self.request.settimeout(4)
            super().setup()

        def log_message(self, *args):
            pass

        def do_GET(self):
            if self.path not in allowed:
                self.send_error(404)
                return
            data = allowed[self.path]
            mime = "text/vnd.sun.j2me.app-descriptor" if self.path.endswith(".jad") else "application/vnd.rim.cod"
            self.send_response(200)
            self.send_header("Content-Type", mime)
            self.send_header("Content-Length", str(len(data)))
            self.send_header("Cache-Control", "no-store")
            self.end_headers()
            if self.command != "HEAD":
                self.wfile.write(data)

        do_HEAD = do_GET

    with HTTPServer((str(addr), args.port), Handler) as server:
        server.timeout = 1
        until = time.monotonic() + 60 * args.minutes
        print("Public install files only. Local HTTP, no encryption or server authentication.")
        print("Version", version, "stop with Ctrl+C or after", args.minutes, "minutes")
        print("http://" + str(addr) + ":" + str(args.port) + prefix + args.jad.name, flush=True)
        while time.monotonic() < until:
            server.handle_request()


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        pass
    except (OSError, ValueError) as error:
        sys.exit("FAILED: " + str(error))
