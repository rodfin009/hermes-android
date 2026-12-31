#!/usr/bin/env python3
"""Single browser tool for Hermes: forwards to the visible in-app WebView.

Search is not a browser: use web search for discovery/information; use this
tool only for login, clicking, typing, or real interaction. Exactly one
browser exists; every result names the active tab/profile. Passwords,
one-time codes and payment are typed by Riyad himself, never by the model.
"""
import json, os, sys, urllib.request

TOKEN_FILE = os.path.expanduser("~/.hermes/browser-token")
URL = "http://127.0.0.1:8766/command"

def call(args):
    token = ""
    try:
        token = open(TOKEN_FILE).read().strip()
    except Exception:
        pass
    req = urllib.request.Request(
        URL, data=json.dumps(args).encode(),
        headers={"Content-Type": "application/json",
                 "X-Hermes-Browser-Token": token})
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.loads(r.read().decode())

TOOL = {
    "name": "open_visible_browser",
    "description": (
        "OPEN THE VISIBLE BROWSER: this is the only browser tool. It opens a real in-app window Riyad can watch and take over. For any request to open/browse a site, call action=open with the URL first. Never use or suggest headless browser, Chromium, browser_exec, browser_cdp, sudo, or installing libraries. "
        "Use web search for discovery/information; use this only for login, "
        "clicking, typing, scrolling, upload/download or real interaction. "
        "Read DOM/text first; screenshot only when needed. Every result "
        "names active_tab_id and all tabs with profile/site; pass profile "
        "explicitly for a second account. Solve CAPTCHA yourself: read "
        "elements/iframe bbox, click ref/selector/text or tap x/y "
        "(0-1000 screenshot coordinates, x2/y2 drag), press keys, wait, "
        "screenshot. Ask Riyad only on real failure/site block. "
        "Upload path must be under ~/workspace. "
        "Never type passwords, one-time codes, or payment details."),
    "inputSchema": {
        "type": "object",
        "properties": {
            "action": {"type": "string", "enum": [
                "state", "open", "read", "click", "type", "scroll",
                "screenshot", "switch", "close", "back", "reload",
                "tap", "press", "wait", "upload", "download"]},
            "url": {"type": "string"},
            "profile": {"type": "string"},
            "new_tab": {"type": "boolean"},
            "tab_id": {"type": "string"},
            "selector": {"type": "string"},
            "text": {"type": "string"},
            "dy": {"type": "integer"},
            "ref": {"type": "integer"},
            "x": {"type": "number"}, "y": {"type": "number"},
            "x2": {"type": "number"}, "y2": {"type": "number"},
            "key": {"type": "string", "enum": ["enter","tab","escape","back","backspace","space","up","down","left","right"]},
            "ms": {"type": "integer"},
            "path": {"type": "string"},
        },
        "required": ["action"],
    },
}

def send(obj):
    sys.stdout.write(json.dumps(obj) + "\n")
    sys.stdout.flush()

for line in sys.stdin:
    line = line.strip()
    if not line:
        continue
    try:
        msg = json.loads(line)
    except Exception:
        continue
    mid = msg.get("id")
    method = msg.get("method", "")
    if method == "initialize":
        send({"jsonrpc": "2.0", "id": mid, "result": {
            "protocolVersion": "2024-11-05",
            "capabilities": {"tools": {}},
            "serverInfo": {"name": "visible-browser", "version": "1.0"}}})
    elif method == "tools/list":
        send({"jsonrpc": "2.0", "id": mid, "result": {"tools": [TOOL]}})
    elif method == "tools/call":
        params = msg.get("params") or {}
        try:
            result = call(params.get("arguments") or {})
            shot = result.pop("screenshot_jpeg_base64", "")
            text = json.dumps(result, ensure_ascii=False)
            is_error = "error" in result
        except Exception as e:
            text = json.dumps({"error": str(e),
                "hint": "app/browser bridge not running; open the app"})
            is_error = True
        content = [{"type": "text", "text": text}]
        if 'shot' in locals() and shot:
            content.append({"type": "image", "data": shot, "mimeType": "image/jpeg"})
        send({"jsonrpc": "2.0", "id": mid, "result": {
            "content": content, "isError": is_error}})
    elif mid is not None:
        send({"jsonrpc": "2.0", "id": mid, "result": {}})
