#!/usr/bin/env python3
"""Validate model JSON and ensure every namespaced texture reference exists."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src" / "main" / "resources" / "assets"
errors = []
models = list(ASSETS.glob("*/models/**/*.json"))

for model_path in models:
    try:
        model = json.loads(model_path.read_text(encoding="utf-8"))
    except Exception as exc:
        errors.append(f"{model_path}: invalid JSON ({exc})")
        continue
    for key, value in model.get("textures", {}).items():
        if not isinstance(value, str) or value.startswith("#"):
            continue
        if ":" not in value:
            errors.append(f"{model_path}: texture '{key}' has no namespace: {value}")
            continue
        namespace, texture_path = value.split(":", 1)
        texture_file = ASSETS / namespace / "textures" / (texture_path + ".png")
        if not texture_file.is_file():
            errors.append(f"{model_path}: missing texture '{value}' at {texture_file}")

mod_json = ROOT / "src" / "main" / "resources" / "fabric.mod.json"
try:
    json.loads(mod_json.read_text(encoding="utf-8"))
except Exception as exc:
    errors.append(f"{mod_json}: invalid JSON ({exc})")

if errors:
    print("\n".join(errors))
    raise SystemExit(1)

print(f"Validated {len(models)} item/block model JSON files and their texture references.")
