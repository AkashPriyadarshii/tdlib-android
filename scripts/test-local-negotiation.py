#!/usr/bin/env python3
"""
test-local-negotiation.py

Simulates local HTTP requests against docs/ following actual vercel.json rewrite & header rules:
- Verifies Accept: text/markdown content negotiation and Vary: Accept headers for all vercel.json routes.
- Verifies cleanUrls HTML routes (/setup, /about, /contact, /privacy) + Link alternate + HSTS headers.
- Verifies 404 behavior and recovery links.
"""

import json
import sys
import threading
import urllib.error
import urllib.request
from http.server import HTTPServer, SimpleHTTPRequestHandler
from pathlib import Path

ROOT_DIR = Path(__file__).resolve().parent.parent
DOCS_DIR = ROOT_DIR / "docs"
VERCEL_CONFIG = json.loads((ROOT_DIR / "vercel.json").read_text(encoding="utf-8"))


def load_markdown_rewrites(vcfg):
    rewrites = {}
    for rule in vcfg.get("rewrites", []):
        has = rule.get("has", [])
        if any(
            c.get("type") == "header"
            and c.get("key", "").lower() == "accept"
            and "text/markdown" in c.get("value", "")
            for c in has
        ):
            src = rule["source"]
            dst = rule["destination"].lstrip("/")
            rewrites[src] = dst
    return rewrites


def load_global_headers(vcfg):
    for h in vcfg.get("headers", []):
        if h.get("source") == "/(.*)":
            return {item["key"]: item["value"] for item in h.get("headers", [])}
    return {}


MARKDOWN_REWRITES = load_markdown_rewrites(VERCEL_CONFIG)
GLOBAL_HEADERS = load_global_headers(VERCEL_CONFIG)


class VercelSimHandler(SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(DOCS_DIR), **kwargs)

    def send_global_headers(self):
        for key, value in GLOBAL_HEADERS.items():
            self.send_header(key, value)

    def do_GET(self):
        accept_header = self.headers.get("Accept", "")
        accept_markdown = "text/markdown" in accept_header

        url_path = self.path.split("?")[0].rstrip("/")
        if url_path == "":
            url_path = "/"

        # 1. Conditional Accept: text/markdown rewrites from vercel.json
        if accept_markdown and url_path in MARKDOWN_REWRITES:
            target_file = DOCS_DIR / MARKDOWN_REWRITES[url_path]
            if target_file.exists():
                data = target_file.read_bytes()
                self.send_response(200)
                self.send_header("Content-Type", "text/markdown; charset=utf-8")
                self.send_global_headers()
                self.send_header("Content-Length", str(len(data)))
                self.end_headers()
                self.wfile.write(data)
                return

        # 2. Direct .md file request
        if url_path.endswith(".md"):
            target_file = DOCS_DIR / url_path.lstrip("/")
            if target_file.exists():
                data = target_file.read_bytes()
                self.send_response(200)
                self.send_header("Content-Type", "text/markdown; charset=utf-8")
                self.send_global_headers()
                self.send_header("Content-Length", str(len(data)))
                self.end_headers()
                self.wfile.write(data)
                return

        # 3. Static cleanUrls HTML simulation
        clean_url_map = {
            "/": "index.html",
            "/setup": "setup.html",
            "/about": "about.html",
            "/contact": "contact.html",
            "/privacy": "privacy.html",
        }
        if url_path in clean_url_map:
            target_file = DOCS_DIR / clean_url_map[url_path]
            if target_file.exists():
                data = target_file.read_bytes()
                self.send_response(200)
                self.send_header("Content-Type", "text/html; charset=utf-8")
                self.send_global_headers()
                md_name = clean_url_map[url_path].replace(".html", ".md")
                self.send_header("Link", f'</{md_name}>; rel="alternate"; type="text/markdown"')
                self.send_header("Content-Length", str(len(data)))
                self.end_headers()
                self.wfile.write(data)
                return

        # 4. 404 simulation
        fpath = DOCS_DIR / url_path.lstrip("/")
        if not fpath.exists() or fpath.is_dir():
            h404 = DOCS_DIR / "404.html"
            data = h404.read_bytes()
            self.send_response(404)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_global_headers()
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
            return

        super().do_GET()


def run_tests():
    errors = 0
    print("Validating vercel.json routes & security headers:")
    expected_routes = {"/", "/setup", "/about", "/contact", "/privacy", "/agent-instructions"}
    if set(MARKDOWN_REWRITES.keys()) == expected_routes:
        print(f"  [PASS] vercel.json markdown rewrites match expected routes: {sorted(expected_routes)}")
    else:
        print(f"  [FAIL] vercel.json markdown rewrites mismatch: got {sorted(MARKDOWN_REWRITES.keys())}")
        errors += 1

    hsts = GLOBAL_HEADERS.get("Strict-Transport-Security", "")
    if "max-age=63072000" in hsts and "includeSubDomains" in hsts:
        print("  [PASS] vercel.json sets Strict-Transport-Security header")
    else:
        print(f"  [FAIL] vercel.json missing/weak Strict-Transport-Security: {hsts!r}")
        errors += 1

    server = HTTPServer(("127.0.0.1", 0), VercelSimHandler)
    th = threading.Thread(target=server.serve_forever, daemon=True)
    th.start()

    base = f"http://127.0.0.1:{server.server_port}"
    print("\nTesting Simulated Vercel Content Negotiation & Headers:")

    # 1. Accept: text/markdown on all vercel.json rewrite routes
    md_checks = [
        ("/", "# tdlib-android"),
        ("/setup", "# Set Up TDLib on Android"),
        ("/about", "# About tdlib-android"),
        ("/contact", "# Contact"),
        ("/privacy", "# Privacy"),
        ("/agent-instructions", "# tdlib-android Agent Instructions"),
    ]
    for route, needle in md_checks:
        req = urllib.request.Request(base + route, headers={"Accept": "text/markdown"})
        with urllib.request.urlopen(req) as resp:
            ctype = resp.headers.get("Content-Type", "")
            vary = resp.headers.get("Vary", "")
            body = resp.read().decode("utf-8")
            if "text/markdown" in ctype and "Accept" in vary and needle in body:
                print(f"  [PASS] GET {route} with Accept: text/markdown -> 200 text/markdown, Vary: Accept")
            else:
                print(f"  [FAIL] GET {route} with Accept: text/markdown -> ctype={ctype}, vary={vary}")
                errors += 1

    # 2. Direct .md file request for /agent-instructions.md
    req_md = urllib.request.Request(base + "/agent-instructions.md")
    with urllib.request.urlopen(req_md) as resp:
        ctype = resp.headers.get("Content-Type", "")
        if resp.status == 200 and "text/markdown" in ctype:
            print("  [PASS] GET /agent-instructions.md -> 200 text/markdown")
        else:
            print(f"  [FAIL] GET /agent-instructions.md -> status={resp.status}, ctype={ctype}")
            errors += 1

    # 3. Browser HTML requests on cleanUrls routes
    for route, md_alt in [("/", "/index.md"), ("/setup", "/setup.md"), ("/about", "/about.md"), ("/contact", "/contact.md"), ("/privacy", "/privacy.md")]:
        req_html = urllib.request.Request(base + route, headers={"Accept": "text/html,application/xhtml+xml"})
        with urllib.request.urlopen(req_html) as resp:
            ctype = resp.headers.get("Content-Type", "")
            vary = resp.headers.get("Vary", "")
            link = resp.headers.get("Link", "")
            resp_hsts = resp.headers.get("Strict-Transport-Security", "")
            body = resp.read().decode("utf-8")
            if (
                resp.status == 200
                and "text/html" in ctype
                and "Accept" in vary
                and md_alt in link
                and "max-age=63072000" in resp_hsts
                and len(body) >= 500
            ):
                print(f"  [PASS] GET {route} with Accept: text/html -> 200 text/html ({len(body)} bytes), Link -> {md_alt}, HSTS")
            else:
                print(f"  [FAIL] GET {route} with Accept: text/html -> ctype={ctype}, link={link}, hsts={resp_hsts}")
                errors += 1

    # 4. 404 status and recovery body
    try:
        urllib.request.urlopen(base + "/some-nonexistent-path-for-test")
        print("  [FAIL] 404 test did not raise HTTPError")
        errors += 1
    except urllib.error.HTTPError as e:
        if e.code == 404:
            body = e.read().decode("utf-8")
            if "sitemap.xml" in body and "llms.txt" in body:
                print("  [PASS] GET /nonexistent -> HTTP 404 with recovery links")
            else:
                print("  [FAIL] 404 body missing recovery links")
                errors += 1
        else:
            print(f"  [FAIL] Expected 404 got {e.code}")
            errors += 1

    server.shutdown()
    if errors == 0:
        print(">>> ALL SIMULATED LOCAL NEGOTIATION TESTS PASSED! <<<")
        return 0
    else:
        print(f">>> {errors} SIMULATION TESTS FAILED! <<<")
        return 1


if __name__ == "__main__":
    sys.exit(run_tests())
