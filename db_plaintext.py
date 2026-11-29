#!/usr/bin/env python3
"""View rows of the DEV group database with the encrypted columns decrypted.

The app encrypts post text, stat values, stat definitions and the Slack webhook URL with
AES-256-GCM before they reach MySQL, so a plain SELECT shows "ENC:..." blobs. This script reads
rows through the dockerized dev MySQL, unwraps the data key with TNRA_ENCRYPTION_MASTER_KEY from
.env, and prints the values as the app sees them. It only reads; it never writes to the database.

Usage (from anywhere, with the dev MySQL container up):
  ./db_plaintext.py                         # newest 20 posts
  ./db_plaintext.py post --id 4             # one post
  ./db_plaintext.py post --user jerry@seinfeld.com
  ./db_plaintext.py post_stat_value --where "post_id = 4"
  ./db_plaintext.py stat_definition --limit 50
  ./db_plaintext.py post --json             # machine-readable
  ./db_plaintext.py --audit                 # list values that are NOT encrypted but should be

Requires: pip install cryptography
"""

import argparse
import base64
import json
import os
import re
import subprocess
import sys

try:
    from cryptography.hazmat.primitives.ciphers.aead import AESGCM
except ImportError:
    sys.exit("This script needs the 'cryptography' package: pip install cryptography")

REPO = os.path.dirname(os.path.abspath(__file__))
ENCRYPTED_PREFIX = "ENC:"
IV_BYTES = 12

# Columns the app encrypts (every @Convert(converter = Encrypted*Converter) in the model).
ENCRYPTED_COLUMNS = {
    "post": [
        "widwytk", "kryptonite", "what_and_when",
        "personal_best", "personal_worst",
        "family_best", "family_worst",
        "work_best", "work_worst",
    ],
    "post_stat_value": ["stat_value"],
    "stat_definition": ["name", "label", "emoji"],
    "group_settings": ["slack_webhook_url"],
}


def env_value(name):
    """Reads NAME from the environment, falling back to the repo's .env file."""
    if os.environ.get(name):
        return os.environ[name]
    try:
        with open(os.path.join(REPO, ".env")) as env:
            for line in env:
                if line.startswith(name + "="):
                    return line.split("=", 1)[1].strip()
    except FileNotFoundError:
        pass
    sys.exit(f"{name} is not set in the environment or in {REPO}/.env")


def identifier(name):
    """Table and column names are interpolated into SQL, so allow only plain identifiers."""
    if not re.fullmatch(r"[A-Za-z_][A-Za-z0-9_]*", name):
        sys.exit(f"Not a valid table or column name: {name!r}")
    return name


def query(database, sql):
    """Runs SQL in the dev MySQL container and returns its output lines."""
    result = subprocess.run(
        ["docker", "compose", "exec", "-T",
         "-e", "MYSQL_PWD=" + env_value("MYSQL_ROOT_PASSWORD"),
         "mysql", "mysql", "-uroot", "--default-character-set=utf8mb4",
         "--batch", "--raw", "--skip-column-names", identifier(database), "-e", sql],
        cwd=REPO, capture_output=True, text=True,
    )
    if result.returncode != 0:
        sys.exit(result.stderr.strip() or "mysql query failed (is the dev MySQL container up?)")
    return [line for line in result.stdout.split("\n") if line]


def json_rows(database, table, clauses=""):
    """Returns rows as dicts. JSON_OBJECT keeps multi-line values on one output line."""
    columns = query(
        database,
        "SELECT column_name FROM information_schema.columns "
        f"WHERE table_schema = '{database}' AND table_name = '{table}' ORDER BY ordinal_position",
    )
    if not columns:
        sys.exit(f"No such table: {database}.{table}")
    pairs = ", ".join(f"'{c}', t.`{c}`" for c in map(identifier, columns))
    lines = query(database, f"SELECT JSON_OBJECT({pairs}) FROM `{table}` t {clauses}")
    # MySQL reorders JSON keys; put them back in table column order.
    return [{c: row[c] for c in columns} for row in map(json.loads, lines)]


def load_data_key(database):
    """Unwraps the database's data key with the master key, as EncryptionServiceImpl does."""
    master_key = base64.b64decode(env_value("TNRA_ENCRYPTION_MASTER_KEY"))
    wrapped = query(database, "SELECT encrypted_key FROM encryption_keys ORDER BY id LIMIT 1")
    if not wrapped:
        sys.exit("encryption_keys is empty: start the app once so it creates the data key")
    return unseal(base64.b64decode(wrapped[0]), master_key)


def unseal(iv_and_ciphertext, key):
    """AES-256-GCM, laid out as IV (12 bytes) || ciphertext+tag (see AesGcm.java)."""
    return AESGCM(key).decrypt(iv_and_ciphertext[:IV_BYTES], iv_and_ciphertext[IV_BYTES:], None)


def decrypt_value(value, data_key):
    if isinstance(value, str) and value.startswith(ENCRYPTED_PREFIX):
        return unseal(base64.b64decode(value[len(ENCRYPTED_PREFIX):]), data_key).decode("utf-8")
    return value


def print_rows(table, rows):
    width = max((len(column) for row in rows for column in row), default=0)
    for row in rows:
        print(f"── {table} #{row.get('id', '?')} " + "─" * 40)
        for column, value in row.items():
            text = "NULL" if value is None else str(value)
            lines = text.split("\n")
            print(f"{column.rjust(width)} │ {lines[0]}")
            for line in lines[1:]:
                print(f"{' ' * width} │ {line}")
        print()
    print(f"{len(rows)} row(s)")


def audit(database):
    """Reports values in encrypted columns that are stored without the ENC: prefix."""
    exposed = 0
    for table, columns in ENCRYPTED_COLUMNS.items():
        for row in json_rows(database, table, "ORDER BY t.id"):
            plain = [c for c in columns if row.get(c) is not None and not str(row[c]).startswith(ENCRYPTED_PREFIX)]
            if plain:
                exposed += len(plain)
                print(f"NOT ENCRYPTED  {table} #{row['id']}: {', '.join(plain)}")
    if exposed:
        print(f"\n{exposed} unencrypted value(s) found in {database}.")
        return 1
    print(f"OK: every value in the encrypted columns of {database} is encrypted.")
    return 0


def main():
    parser = argparse.ArgumentParser(description="View dev database rows with encrypted columns decrypted.")
    parser.add_argument("table", nargs="?", default="post", help="table to read (default: post)")
    parser.add_argument("--database", default="tnra", help="database name (default: tnra)")
    parser.add_argument("--id", type=int, help="show only the row with this id")
    parser.add_argument("--user", metavar="EMAIL", help="post table only: posts by this member")
    parser.add_argument("--where", help="raw SQL condition, columns prefixed with t. or bare")
    parser.add_argument("--limit", type=int, default=20, help="max rows, newest first (default: 20)")
    parser.add_argument("--json", action="store_true", help="print JSON instead of a readable listing")
    parser.add_argument("--audit", action="store_true", help="list values that should be encrypted but are not")
    args = parser.parse_args()

    database = identifier(args.database)
    if args.audit:
        return audit(database)

    table = identifier(args.table)
    conditions = []
    if args.id is not None:
        conditions.append(f"t.id = {args.id}")
    if args.user:
        if table != "post":
            sys.exit("--user only applies to the post table")
        email = args.user.replace("\\", "\\\\").replace("'", "''")
        conditions.append(f"t.user_id = (SELECT id FROM users WHERE email = '{email}')")
    if args.where:
        conditions.append(f"({args.where})")
    where = ("WHERE " + " AND ".join(conditions)) if conditions else ""

    rows = json_rows(database, table, f"{where} ORDER BY t.id DESC LIMIT {max(args.limit, 0)}")
    data_key = load_data_key(database)
    rows = [{column: decrypt_value(value, data_key) for column, value in row.items()} for row in rows]

    if args.json:
        print(json.dumps(rows, indent=2, ensure_ascii=False))
    else:
        print_rows(table, rows)
    return 0


if __name__ == "__main__":
    sys.exit(main())
