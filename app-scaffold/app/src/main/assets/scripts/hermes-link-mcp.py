#!/usr/bin/env python3
"""Single links tool for Hermes: forwards to the Android token broker.

Tokens live outside the guest in Android Keystore; this tool never sees
them. The broker enforces Riyad's Allow/Ask/Deny for read/write/background
per service and account, refreshes expired tokens, and refuses writes
until write scope was granted (step-up in the Links page).
"""
import json, os, sys, urllib.request, urllib.error

TOKEN_FILE = os.path.expanduser("~/.hermes/broker-token")
URL = "http://127.0.0.1:8767/api"

def call(args):
    token = ""
    try:
        token = open(TOKEN_FILE).read().strip()
    except Exception:
        pass
    req = urllib.request.Request(
        URL, data=json.dumps(args).encode(),
        headers={"Content-Type": "application/json",
                 "X-Hermes-Broker-Token": token})
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            return json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        try:
            return json.loads(e.read().decode())
        except Exception:
            return {"error": "broker_http_%d" % e.code}

TOOL = {
    "name": "link",
    "description": (
        "Call a connected service API (github, gitlab, slack, linear, gmail, "
        "calendar, drive, docs, sheets, contacts, tasks, outlook) through "
        "Riyad's token broker. GET = read, other methods = write. Path is "
        "relative to the service API base (e.g. github /user, /repos/o/r/issues; "
        "gitlab /projects; slack /conversations.list; gmail "
        "/gmail/v1/users/me/messages). Optional account selects a connected "
        "account label. Permissions are enforced by the app: denied or "
        "unapproved calls return permission errors; writes may need step-up "
        "consent in the Links page. Tokens are never exposed to you."),
    "inputSchema": {
        "type": "object",
        "properties": {
            "service": {"type": "string"},
            "account": {"type": "string"},
            "method": {"type": "string", "enum": ["GET", "POST", "PUT", "PATCH", "DELETE"]},
            "path": {"type": "string"},
            "body": {"type": "object"},
        },
        "required": ["service", "method", "path"],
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
            "serverInfo": {"name": "hermes-link", "version": "1.0"}}})
    elif method == "tools/list":
        send({"jsonrpc": "2.0", "id": mid, "result": {"tools": [TOOL]}})
    elif method == "tools/call":
        params = msg.get("params") or {}
        try:
            result = call(params.get("arguments") or {})
            text = json.dumps(result, ensure_ascii=False)
            is_error = "error" in result
        except Exception as e:
            text = json.dumps({"error": str(e),
                "hint": "token broker not running; open the app"})
            is_error = True
        send({"jsonrpc": "2.0", "id": mid, "result": {
            "content": [{"type": "text", "text": text}],
            "isError": is_error}})
    elif mid is not None:
        send({"jsonrpc": "2.0", "id": mid, "result": {}})
