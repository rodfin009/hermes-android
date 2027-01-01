#!/usr/bin/env python3
"""Prove the ACTUAL model tool list, not just config.

Runs inside Ubuntu with Hermes' own Python before Gateway starts:
resolves platform toolsets through Hermes' resolver, discovers our MCP
servers, builds get_tool_definitions() exactly as a session does, and
fails closed if any native browser_* tool is model-visible or the
visible-browser tool is absent. Cached by config hash so warm boots
do not pay the import cost again.
"""
import hashlib
import os
import sys

HOME = os.path.expanduser("~")
CFG = os.path.join(HOME, ".hermes", "config.yaml")
MARKER = os.path.join(HOME, ".hermes", "tool-list-proof.sha")


def config_hash() -> str:
    h = hashlib.sha256()
    with open(CFG, "rb") as f:
        h.update(f.read())
    with open(os.path.abspath(__file__), "rb") as f:
        h.update(f.read())
    return h.hexdigest()


def main() -> int:
    digest = config_hash()
    try:
        if open(MARKER).read().strip() == digest:
            print("MODEL_TOOL_LIST_OK cached")
            return 0
    except Exception:
        pass

    import yaml
    with open(CFG) as f:
        config = yaml.safe_load(f) or {}

    from tools.toolsets import _get_platform_tools
    enabled = sorted(_get_platform_tools(config, "api_server"))
    disabled = (config.get("agent") or {}).get("disabled_toolsets") or []

    # Register our MCP servers the same way gateway startup does, so the
    # visible-browser tool is in the registry before definitions build.
    try:
        from tools.mcp.manager import discover_mcp_tools
    except Exception:
        from tools.mcp_tool_discovery import discover_mcp_tools  # type: ignore
    discover_mcp_tools(["visible_browser", "hermes_link"])

    from tools.schemas import get_tool_definitions
    defs = get_tool_definitions(enabled, disabled, quiet_mode=True)
    names = []
    for d in defs:
        fn = d.get("function") or {}
        name = fn.get("name") or d.get("name") or ""
        if name:
            names.append(name)
    native = [n for n in names if n.startswith("browser_")]
    if native:
        print(f"MODEL_TOOL_LIST_FAIL native_browser_visible={native}")
        return 1
    if "mcp__visible_browser__open_visible_browser" not in names:
        print(f"MODEL_TOOL_LIST_FAIL visible_browser_absent tools={sorted(names)}")
        return 1
    with open(MARKER, "w") as f:
        f.write(digest + "\n")
    print(f"MODEL_TOOL_LIST_OK tools={len(names)} visible_browser=1 native_browser=0")
    return 0


if __name__ == "__main__":
    sys.exit(main())
