#!/usr/bin/env python3
"""
Recalcula los hashes SHA-256 de los ficheros propios del manifest y aumenta su versión.
Ejecutar tras modificar cualquier regla y antes de publicar el repositorio:

    python3 update_manifest.py
"""
import hashlib
import json
from pathlib import Path

RULES_DIRECTORY = Path(__file__).resolve().parent
MANIFEST_PATH = RULES_DIRECTORY / "manifest.json"


def compute_sha256(file_path):
    """Devuelve el hash SHA-256 en hexadecimal del fichero indicado."""
    digest = hashlib.sha256()
    digest.update(file_path.read_bytes())
    return digest.hexdigest()


def refresh_manifest():
    """Actualiza los hashes de los ficheros locales y aumenta la versión en uno."""
    manifest = json.loads(MANIFEST_PATH.read_text(encoding="utf-8"))
    for rule_file in manifest["files"]:
        local_path = RULES_DIRECTORY / rule_file["name"]
        is_own_file = not rule_file["url"].startswith("http")
        if is_own_file:
            rule_file["sha256"] = compute_sha256(local_path)
    manifest["version"] = manifest["version"] + 1
    MANIFEST_PATH.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print("Manifest actualizado a la versión", manifest["version"])


if __name__ == "__main__":
    refresh_manifest()
