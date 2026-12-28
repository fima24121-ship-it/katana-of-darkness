#!/usr/bin/env python3
"""Validate model references and the final distributable mod JAR."""
import json
import zipfile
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
    if model_path.name in {"katana_of_darkness.json", "katana_run.json", "katana_aim.json",
                            "katana_fire.json", "katana_recoil.json"}:
        blade = next((element for element in model.get("elements", [])
                      if element.get("name") == "dark blade core"), None)
        if blade is None or blade["to"][1] - blade["from"][1] < 8:
            errors.append(f"{model_path}: katana blade geometry is too short or missing")
        for element in model.get("elements", []):
            start, end = element.get("from", []), element.get("to", [])
            if len(start) != 3 or len(end) != 3:
                errors.append(f"{model_path}: {element.get('name', 'unnamed element')} has invalid coordinates")
                continue
            if any(value < 0 or value > 16 for value in start + end):
                errors.append(f"{model_path}: {element.get('name', 'unnamed element')} exceeds the 0..16 item model bounds")
            if any(start[i] >= end[i] for i in range(3)):
                errors.append(f"{model_path}: {element.get('name', 'unnamed element')} has zero or negative volume")
        display = model.get("display", {})
        for hand_pose in ("firstperson_righthand", "firstperson_lefthand",
                          "thirdperson_righthand", "thirdperson_lefthand"):
            if hand_pose not in display:
                errors.append(f"{model_path}: missing {hand_pose} display transform")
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

print(f"Validated {len(models)} model JSON files, 0..16 geometry bounds, hand transforms and source texture references.")

libs = ROOT / "build" / "libs"
jars = sorted(p for p in libs.glob("*.jar") if not p.name.endswith("-sources.jar") and not p.name.endswith("-dev.jar"))
source_jars = list(libs.glob("*-sources.jar"))
if len(jars) != 1:
    errors.append(f"Expected exactly one distributable JAR in {libs}, found {len(jars)}: {[p.name for p in jars]}")
if source_jars:
    errors.append(f"Unexpected separate source JAR(s): {[p.name for p in source_jars]}")

if jars:
    jar_path = jars[0]
    try:
        with zipfile.ZipFile(jar_path) as archive:
            names = set(archive.namelist())
            required = [
                "fabric.mod.json",
                "assets/katana_of_darkness/models/item/katana_of_darkness.json",
                "assets/katana_of_darkness/models/item/dark_coin.json",
                "assets/katana_of_darkness/textures/item/blade.png",
                "assets/katana_of_darkness/textures/item/grip.png",
                "assets/katana_of_darkness/textures/item/cannon.png",
                "assets/katana_of_darkness/textures/item/chain.png",
                "assets/katana_of_darkness/textures/item/coin.png",
            ]
            required_classes = [
                "dev/katanaofdarkness/entity/CoinVisualEntity.class",
                "dev/katanaofdarkness/client/render/CoinVisualEntityRenderer.class",
                "dev/katanaofdarkness/entity/SlashVisualEntity.class",
                "dev/katanaofdarkness/client/render/SlashVisualEntityRenderer.class",
                "dev/katanaofdarkness/entity/BlackHoleVisualEntity.class",
                "dev/katanaofdarkness/client/render/BlackHoleVisualEntityRenderer.class",
                "dev/katanaofdarkness/entity/ShadowCloneEntity.class",
                "dev/katanaofdarkness/client/render/ShadowCloneEntityRenderer.class",
                "dev/katanaofdarkness/entity/SiphonLinkEntity.class",
                "dev/katanaofdarkness/client/render/SiphonLinkEntityRenderer.class",
                "dev/katanaofdarkness/entity/LightningVisualEntity.class",
                "dev/katanaofdarkness/client/render/LightningVisualEntityRenderer.class",
                "dev/katanaofdarkness/entity/CoinImpactVisualEntity.class",
                "dev/katanaofdarkness/client/render/CoinImpactVisualEntityRenderer.class",
            ]
            missing = [entry for entry in required if entry not in names]
            missing_classes = [entry for entry in required_classes if entry not in names]
            if missing:
                errors.append(f"{jar_path.name}: missing packaged runtime resources: {missing}")
            if missing_classes:
                errors.append(f"{jar_path.name}: missing custom entity/render classes: {missing_classes}")
            if not missing and not missing_classes:
                print(f"Verified {jar_path.name}: models, five PNG textures, and fourteen custom entity/render classes are packaged.")
            if any(name.endswith(".java") for name in names):
                errors.append(f"{jar_path.name}: source files unexpectedly present in runtime JAR")
    except zipfile.BadZipFile:
        errors.append(f"{jar_path}: invalid ZIP/JAR archive")

if errors:
    print("\n".join(errors))
    raise SystemExit(1)
