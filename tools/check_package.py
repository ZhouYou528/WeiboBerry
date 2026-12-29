"""Verify a flat RAPC JAD/COD install set. Optionally stage a NEW offline OTA tree."""
import argparse
import hashlib
from pathlib import Path
import re
import sys

MODULE = re.compile(r"[A-Za-z][A-Za-z0-9_]{0,63}")
VERSION = re.compile(r"(?:0|[1-9]\d{0,2})(?:\.(?:0|[1-9]\d{0,2})){2}", re.ASCII)


def require(ok, what):
    if not ok:
        raise ValueError(what)


def numbers(value):
    require(VERSION.fullmatch(value), "Use three canonical numeric parts, each 0..999")
    return tuple(map(int, value.split(".")))


def read_file(file, limit):
    require(file.is_file() and not file.is_symlink(), "Missing or linked file: " + file.name)
    require(0 < file.stat().st_size <= limit, "Outside OTA size limits: " + file.name)
    return file.read_bytes()


def inspect(jad, allow_note=False):
    raw = read_file(jad, 8192)
    require(b"://" not in raw and b"\0" not in raw, "URL or NUL in JAD")
    fields = {}
    for line in raw.decode("utf-8").splitlines():
        if not line:
            continue
        key, sep, value = line.partition(":")
        require(key == key.strip() and value.startswith(" ") and value[1:] == value[1:].strip(),
                "Invalid JAD spacing")
        key = key.lower()
        require(sep and key and key not in fields, "Malformed/duplicate JAD key " + key)
        fields[key] = value.strip()
    name = jad.stem
    require(MODULE.fullmatch(name) and jad.name == name + ".jad", "Unsupported JAD name")
    require(fields.get("rim-cod-module-name") == name, "Wrong module")
    require(fields.get("midlet-name") == name and fields.get("midlet-jar-url") == name + ".jar",
            "Unexpected JAD title or JAR name")
    version = fields.get("midlet-version", "")
    numbers(version)
    identity = (name, fields.get("midlet-name"), fields.get("midlet-vendor"))
    require(all(identity), "Missing application name or vendor")
    keys = {k for k in fields if k.startswith(("rim-cod-url", "rim-cod-size", "rim-cod-sha1"))}
    count = sum(k.startswith("rim-cod-url") for k in keys)
    require(1 <= count <= 16, "Expected 1..16 CODs for this OTA format")
    for prefix in ("rim-cod-url", "rim-cod-size"):
        order = [k for k in fields if k.startswith(prefix)]
        require(order == [prefix] + [prefix + "-" + str(i) for i in range(1, count)], "Wrong JAD module order")
    files = {}
    for i in range(count):
        suffix = "-" + str(i) if i else ""
        cod = name + suffix + ".cod"
        url, size, sha = ("rim-cod-" + field + suffix for field in ("url", "size", "sha1"))
        require({url, size, sha} <= keys, "Incomplete JAD record for " + cod)
        keys.difference_update((url, size, sha))
        require(fields[url] == cod, "Unexpected COD name or URL for " + cod)
        body = read_file(jad.parent / cod, 131072)
        require(body[:4] == bytes.fromhex("de c0 ff ff"), "Not a split COD: " + cod)
        require(fields[size] == str(len(body)), "Size mismatch: " + cod)
        # RAPC's JAD compatibility field. The OTA manifest independently uses SHA-256.
        require(fields[sha].replace(" ", "").lower() == hashlib.sha1(body).hexdigest(),
                "JAD SHA-1 mismatch: " + cod)
        files[cod] = body
    require(not keys, "Unexpected module fields")
    files[jad.name] = raw
    extra = {f.name for f in jad.parent.iterdir()} - set(files)
    require(not extra or (allow_note and extra == {"changes.txt"}), "Extra install files: " + str(sorted(extra)))
    return identity, version, files


def manifest(name, version, files):
    lines = [name + "/1", version]
    # The order comes from the numeric indices in inspect(), never a filename sort.
    lines += [str(len(b)) + " " + hashlib.sha256(b).hexdigest() for b in files.values()]
    data = ("\n".join(lines) + "\n").encode("ascii")
    require(len(data) <= 4096, "Manifest too large")
    return data


def notes(version, previous, summary):
    require(numbers(version) > numbers(previous), "Base must be older")
    line = "较 " + previous + " " + summary.strip()
    require(summary.strip() and line.isprintable() and len(line.encode("utf-16-be")) <= 96,
            "Use a short one-line note, at most 48 UTF-16 units including the base")
    data = (version + "\n" + line + "\n").encode("utf-8")
    require(len(data) <= 192, "Note too large")
    return data


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jad", type=Path)
    parser.add_argument("--previous", type=Path, help="Prior install JAD for upgrade identity and version checks")
    parser.add_argument("--manifest", type=Path, help="Existing latest.txt to compare byte for byte")
    parser.add_argument("--stage", type=Path, help="New, non-existing output folder outside the repo")
    parser.add_argument("--base", help="Verified prior public version for changes.txt")
    parser.add_argument("--summary", help="One line of cumulative changes, without prefix")
    args = parser.parse_args()
    identity, version, files = inspect(args.jad, allow_note=bool(args.manifest))
    name = identity[0]
    data = manifest(name, version, files)
    if args.previous:
        previous_id, previous_version, _ = inspect(args.previous, allow_note=True)
        require(previous_id == identity, "Module, title or vendor changed")
        require(numbers(previous_version) < numbers(version), "Not a newer version")
    if args.manifest:
        require(read_file(args.manifest, 4096) == data, "Manifest does not match package")
        note = args.jad.parent / "changes.txt"
        if note.exists() or note.is_symlink():
            raw = read_file(note, 192)
            first, rest, trailing = raw.decode("utf-8").split("\n")
            prefix, previous, summary = rest.split(" ", 2)
            require(raw == notes(version, previous, summary), "Invalid changes.txt")
    note_data = None
    if args.base is not None or args.summary is not None:
        require(args.stage and args.base and args.summary, "Use --stage, --base and --summary together")
        note_data = notes(version, args.base, args.summary)
    if args.stage:
        target = args.stage.resolve()
        require(args.jad.parent.resolve() not in target.parents, "Stage outside install folder")
        require(not any((p / ".git").is_file() or (p / ".git" / "HEAD").exists() or (p / ".git").is_symlink() for p in target.parents), "Stage outside Git worktrees")
        target.mkdir(parents=True, exist_ok=False)
        ota = target / "ota"
        folder = ota / ("v" + version)
        folder.mkdir(parents=True)
        # The staged tree is the root of the independent ota branch.
        (ota / ".gitattributes").write_bytes(
            b"*.jad -text\n*.cod binary\n/latest.txt text eol=lf\n/v*/changes.txt text eol=lf\n")
        for key, content in files.items():
            (folder / key).write_bytes(content)
        if note_data:
            (folder / "changes.txt").write_bytes(note_data)
        require(inspect(folder / args.jad.name, allow_note=True)[2] == files, "Staging mismatch")
        (ota / "latest.txt").write_bytes(data)
        print("LOCAL ONLY", ota)
    print("OK", name, version, len(files) - 1, "COD + JAD", sum(map(len, files.values())), "bytes")
    print("Manifest SHA-256", hashlib.sha256(data).hexdigest())


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError) as error:
        sys.exit("FAILED: " + str(error))
