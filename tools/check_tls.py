"""Check one app host with the desktop trust store, SNI and BiliBerry cipher profile."""
import argparse
import hashlib
import ipaddress
from pathlib import Path
import re
import socket
import ssl
import sys


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("host", help="One DNS name, with no scheme, credentials, path or port")
    parser.add_argument("--port", type=int, default=443)
    parser.add_argument("--expect", help="Expected SHA-256 hex of full DER leaf, not SPKI")
    parser.add_argument("--der", type=Path, help="Save validated public certificate to a new file")
    parser.add_argument("--cafile", type=Path, help="Optional trusted CA bundle for a controlled test environment")
    a = parser.parse_args()
    host = a.host.lower()
    if (not 0 < a.port < 65536 or len(host) > 253 or
            not all(re.fullmatch(r"[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?", s) for s in host.split("."))):
        parser.error("Use a DNS name and a valid port")
    try:
        ipaddress.ip_address(host)
    except ValueError:
        pass
    else:
        parser.error("Use the application's DNS name for SNI")
    if a.expect is not None and not re.fullmatch("[a-fA-F0-9]{64}", a.expect):
        parser.error("Expected a 64-character digest")
    ctx = ssl.create_default_context(cafile=str(a.cafile) if a.cafile else None)
    ctx.minimum_version = ctx.maximum_version = ssl.TLSVersion.TLSv1_2
    ctx.set_ciphers("ECDHE-RSA-AES128-GCM-SHA256:ECDHE-RSA-AES256-GCM-SHA384")
    with socket.create_connection((host, a.port), timeout=8) as sock:
        with ctx.wrap_socket(sock, server_hostname=host) as session:
            cert = session.getpeercert()
            der = session.getpeercert(binary_form=True)
            print(host, session.version(), session.cipher()[0])
    print(cert["notBefore"], "to", cert["notAfter"])
    digest = hashlib.sha256(der).hexdigest()
    print("DER leaf SHA-256", digest)
    if a.expect and a.expect.lower() != digest:
        sys.exit("PIN MISMATCH. Review the service configuration before changing any pins.")
    if a.der:
        with a.der.open("xb") as out:
            out.write(der)


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError) as error:
        sys.exit("FAILED: " + str(error))
