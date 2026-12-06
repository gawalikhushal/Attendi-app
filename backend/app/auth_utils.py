import hashlib
import hmac
import os
import re
from typing import Optional

PBKDF2_ITERATIONS = 100_000


def hash_password(plain_password: str) -> str:
    """Hash a plaintext password using PBKDF2-HMAC-SHA256 with a random 16-byte salt."""
    if plain_password is None:
        plain_password = ""
    salt = os.urandom(16).hex()
    dk = hashlib.pbkdf2_hmac(
        "sha256",
        plain_password.encode("utf-8"),
        bytes.fromhex(salt),
        PBKDF2_ITERATIONS,
    )
    return f"pbkdf2_sha256${salt}${dk.hex()}"


def verify_password(plain_password: str, stored_hash: Optional[str]) -> bool:
    """Verify a plaintext password against a stored PBKDF2-HMAC-SHA256 hash."""
    if not plain_password or not stored_hash:
        return False
    parts = stored_hash.split("$")
    if len(parts) != 3 or parts[0] != "pbkdf2_sha256":
        return False
    salt_hex, expected_hex = parts[1], parts[2]
    try:
        salt_bytes = bytes.fromhex(salt_hex)
    except ValueError:
        return False
    dk = hashlib.pbkdf2_hmac(
        "sha256",
        plain_password.encode("utf-8"),
        salt_bytes,
        PBKDF2_ITERATIONS,
    )
    return hmac.compare_digest(dk.hex(), expected_hex)


def normalize_photo_url(url: Optional[str]) -> Optional[str]:
    """
    Convert Google Drive share URLs (/file/d/<ID>/view or open?id=<ID>) into
    direct fast-loading thumbnail image URLs so mobile Coil loaders succeed cleanly.
    """
    if not url:
        return None
    cleaned = url.strip()
    if not cleaned:
        return None

    # Match https://drive.google.com/file/d/<FILE_ID>/...
    m = re.search(r"drive\.google\.com/file/d/([a-zA-Z0-9_-]+)", cleaned)
    if m:
        file_id = m.group(1)
        return f"https://drive.google.com/thumbnail?id={file_id}&sz=w400"

    # Match https://drive.google.com/open?id=<FILE_ID> or uc?id=<FILE_ID>
    m2 = re.search(r"drive\.google\.com/(?:open|uc)\?[^#]*[?&]?id=([a-zA-Z0-9_-]+)", cleaned)
    if m2:
        file_id = m2.group(1)
        return f"https://drive.google.com/thumbnail?id={file_id}&sz=w400"

    return cleaned
