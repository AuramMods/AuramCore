"""Build Auram's cold-start catalog from the installed pack's literal recipe resources.

Rows are candidates. The server compares them with its effective recipe before sending a reference.
Use the server snapshot export for recipes with tags or other datapack-dependent ingredients.
"""
import argparse
import gzip
import io
import json
from pathlib import Path
import re
import struct
import zipfile

TYPES = ["stonecutting", "smelting", "blasting", "smoking", "campfire_cooking", "hexerei:woodcutting", "mekanism:sawing"]
TIMES = [0, 200, 100, 100, 100, 0, 0]
RECIPE = re.compile(r"data/([^/]+)/recipes/(.+)\.json$")
ID = re.compile(r"[a-z0-9_.-]+:[a-z0-9/._-]+$")
OUTPUT = Path(__file__).resolve().parents[1] / "src/main/resources/auram/join-recipes.v1.gz"


def varint(out, n):
    n &= 0xffffffff
    while n > 127:
        out.write(bytes([(n & 127) | 128]))
        n >>= 7
    out.write(bytes([n]))


def string(out, value):
    data = value.encode()
    varint(out, len(data))
    out.write(data)


def item(value):
    if not isinstance(value, str):
        raise ValueError
    name = value if ":" in value else "minecraft:" + value
    if not ID.fullmatch(name) or name == "minecraft:air":
        raise ValueError
    return name


def row(name, data):
    kind = TYPES.index(data["type"].removeprefix("minecraft:"))
    amount = 1
    if kind == 6:
        inputs = data["input"]["ingredient"]
        amount = data["input"].get("amount", 1)
    else:
        inputs = data["ingredient"]
        if kind == 5:
            amount = data.get("ingredient_count", 1)
    inputs = inputs if isinstance(inputs, list) else [inputs]
    if not inputs or any(set(i) != {"item"} for i in inputs):
        raise ValueError
    result = data["mainOutput"] if kind == 6 else data["result"]
    if isinstance(result, dict):
        if set(result) - {"item", "count"}:
            raise ValueError
        output, count = item(result["item"]), result.get("count", 1)
    else:
        output, count = item(result), data.get("count", 1) if kind in (0, 5) else 1
    if not 0 < count <= 127:
        raise ValueError
    buffer = io.BytesIO()
    string(buffer, name)
    varint(buffer, kind)
    string(buffer, "" if kind == 6 else data.get("group", ""))
    varint(buffer, len(inputs))
    for entry in inputs:
        string(buffer, item(entry["item"]))
        varint(buffer, 1)
    string(buffer, output)
    varint(buffer, count)
    category = data.get("category", "misc") if 0 < kind < 5 else "misc"
    varint(buffer, ["food", "blocks", "misc"].index(category))
    buffer.write(struct.pack(">f", data.get("experience", 0) if kind else 0))
    varint(buffer, data.get("cookingtime", TIMES[kind]) if kind else 0)
    if kind in (5, 6):
        varint(buffer, amount)
    if kind == 6:
        secondary = data.get("secondaryOutput")
        buffer.write(bytes([secondary is not None]))
        if secondary:
            if set(secondary) - {"item", "count"} or not 1 <= secondary.get("count", 1) <= 127:
                raise ValueError
            string(buffer, item(secondary["item"]))
            varint(buffer, secondary.get("count", 1))
        buffer.write(struct.pack(">d", data.get("secondaryChance", 0)))
    return buffer.getvalue()


def consider(entries, resource, raw):
    match = RECIPE.fullmatch(resource)
    if not match:
        return
    name = ":".join(match.groups())
    try:
        entries[name] = row(name, json.loads(raw))
    except (KeyError, TypeError, ValueError, AttributeError):
        entries.pop(name, None)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("minecraft", type=Path)
    pack = parser.parse_args().minecraft
    entries = {}
    for jar in sorted((pack / "mods").glob("*.jar")):
        with zipfile.ZipFile(jar) as archive:
            for file in archive.infolist():
                if RECIPE.fullmatch(file.filename):
                    consider(entries, file.filename, archive.read(file))
    kubejs = pack / "kubejs"
    for file in sorted(kubejs.glob("data/*/recipes/**/*.json")):
        consider(entries, file.relative_to(kubejs).as_posix(), file.read_bytes())
    buffer = io.BytesIO()
    buffer.write(b"ARG1")
    varint(buffer, len(entries))
    for name in sorted(entries):
        buffer.write(entries[name])
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_bytes(gzip.compress(buffer.getvalue(), mtime=0))
    print(f"Prepared {len(entries)} recipe candidates")


if __name__ == "__main__":
    main()
