"""Export geometry and embedded pixel textures from the Blockbench phone."""
import base64
import json
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/retroconsole_media"


def export():
    source = json.loads((ROOT / "design/phone.bbmodel").read_text(encoding="utf-8"))
    textures = {}
    texture_directory = ASSETS / "textures/item/phone"
    texture_directory.mkdir(parents=True, exist_ok=True)
    for texture in source["textures"]:
        name = Path(texture["name"]).stem
        payload = texture["source"].removeprefix("data:image/png;base64,")
        (texture_directory / f"{name}.png").write_bytes(base64.b64decode(payload, validate=True))
        textures[texture["id"]] = f"retroconsole_media:item/phone/{name}"

    elements = []
    for cube in source["elements"]:
        faces = {}
        for direction, face in cube["faces"].items():
            entry = {"texture": f"#t{face['texture']}", "uv": face["uv"]}
            if face.get("rotation"):
                entry["rotation"] = face["rotation"]
            faces[direction] = entry
        elements.append({"name": cube["name"], "from": cube["from"], "to": cube["to"], "faces": faces})

    model = {
        "parent": "minecraft:block/block",
        "gui_light": "front",
        "textures": {"particle": textures["0"]} | {f"t{index}": texture for index, texture in textures.items()},
        "elements": elements,
    }
    path = ASSETS / "models/item/phone_body.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(model, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    export()
