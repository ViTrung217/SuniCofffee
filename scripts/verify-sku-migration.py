#!/usr/bin/env python3
"""Read-only Docker MySQL snapshots; compare all business data around Flyway V13.

Snapshots contain row counts, hashes, numeric IDs and SKUs, never account data or credentials.
"""
import argparse
import datetime
import hashlib
import json
import re
import subprocess
from pathlib import Path
from zoneinfo import ZoneInfo

ROOT = Path(__file__).resolve().parents[1]


def snapshot(service, database):
    if not re.fullmatch(r"sunicoffee[a-zA-Z0-9_]*", database):
        raise ValueError("Expected a SuniCoffee database")

    def query(sql):
        result = subprocess.run([
            "docker", "compose", "exec", "-T", service, "mysql",
            "--defaults-extra-file=/run/secrets/mysql_root_client",
            "--batch", "--skip-column-names", database, "-e", sql,
        ], cwd=ROOT, check=True, capture_output=True, text=True)
        return result.stdout.splitlines()

    tables = query("SELECT TABLE_NAME FROM information_schema.TABLES "
                   f"WHERE TABLE_SCHEMA='{database}' AND TABLE_TYPE='BASE TABLE' "
                   "AND TABLE_NAME<>'flyway_schema_history' ORDER BY TABLE_NAME")
    result = {"captured_at": datetime.datetime.now(ZoneInfo("Asia/Ho_Chi_Minh")).isoformat(),
              "database": database, "mysql_version": query("SELECT VERSION()")[0],
              "tables": {}, "identifiers_containing_demo": {}}
    for table in tables:
        if not re.fullmatch(r"[a-z_]+", table):
            raise ValueError("Unexpected table name")
        columns = query("SELECT COLUMN_NAME FROM information_schema.COLUMNS "
                        f"WHERE TABLE_SCHEMA='{database}' AND TABLE_NAME='{table}' ORDER BY ORDINAL_POSITION")
        excluded = {"sku", "version"} if table == "products" else {"sku"} if table == "order_items" else set()
        preserved = [c for c in columns if c not in excluded]
        encoded = ",".join(f"HEX(`{c}`)" for c in preserved)
        rows = sorted(query(f"SELECT {encoded} FROM `{table}`"))
        result["tables"][table] = {
            "rows": len(rows), "preserved_columns": preserved,
            "sha256": hashlib.sha256("\n".join(rows).encode()).hexdigest(),
        }
    result["auto_increment"] = query("SELECT TABLE_NAME,AUTO_INCREMENT FROM information_schema.TABLES "
                                    f"WHERE TABLE_SCHEMA='{database}' AND AUTO_INCREMENT IS NOT NULL "
                                    "AND TABLE_NAME<>'flyway_schema_history' ORDER BY TABLE_NAME")
    result["products"] = [r.split("\t") for r in query("SELECT id,sku,version FROM products ORDER BY id")]
    result["order_items"] = [r.split("\t") for r in query("SELECT id,sku FROM order_items ORDER BY id")]
    identifiers = query("SELECT TABLE_NAME,COLUMN_NAME FROM information_schema.COLUMNS "
                        f"WHERE TABLE_SCHEMA='{database}' AND DATA_TYPE IN ('varchar','char') "
                        "AND (COLUMN_NAME LIKE '%id%' OR COLUMN_NAME LIKE '%code%' OR COLUMN_NAME LIKE '%sku%' "
                        "OR COLUMN_NAME LIKE '%key%' OR COLUMN_NAME LIKE '%token%') ORDER BY TABLE_NAME,COLUMN_NAME")
    for identifier in identifiers:
        table, column = identifier.split("\t")
        result["identifiers_containing_demo"][f"{table}.{column}"] = int(query(
            f"SELECT COUNT(*) FROM `{table}` WHERE LOWER(`{column}`) LIKE '%demo%'")[0])
    result["migration_versions"] = query("SELECT version FROM flyway_schema_history WHERE success=TRUE ORDER BY installed_rank")
    return result


def normalized(sku):
    if "demo" not in sku.lower():
        return sku
    return re.sub(r"[-_]{2,}", "-", re.sub("demo", "", sku, flags=re.I)).strip("-_").upper()


def compare(before, after):
    checks = {
        "all_business_rows_and_preserved_columns_match": before["tables"] == after["tables"],
        "all_auto_increment_counters_match": before["auto_increment"] == after["auto_increment"],
        "product_ids_skus_and_versions_match_expected": after["products"] == [
            [id_, normalized(sku), str(int(version) + (normalized(sku) != sku))]
            for id_, sku, version in before["products"]],
        "order_item_ids_and_skus_match_expected": after["order_items"] == [
            [id_, normalized(sku)] for id_, sku in before["order_items"]],
        "no_identifier_contains_demo": not any(after["identifiers_containing_demo"].values()),
        "v13_applied_once": after["migration_versions"].count("13") == 1,
    }
    return {"before_captured_at": before["captured_at"], "after_captured_at": after["captured_at"],
            "database": after["database"], "checks": checks, "passed": all(checks.values()),
            "products_renamed": sum(normalized(sku) != sku for _, sku, _ in before["products"]),
            "order_items_renamed": sum(normalized(sku) != sku for _, sku in before["order_items"]),
            "tables_checked": len(before["tables"]), "counters_checked": len(before["auto_increment"]),
            "identifier_columns_checked": len(after["identifiers_containing_demo"])}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    capture = commands.add_parser("snapshot")
    capture.add_argument("--service", choices=["mysql", "mysql-test"], default="mysql")
    capture.add_argument("--database", default="sunicoffee")
    capture.add_argument("--output", type=Path, required=True)
    check = commands.add_parser("compare")
    check.add_argument("before", type=Path)
    check.add_argument("after", type=Path)
    check.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    if args.output.exists():
        parser.error("Output already exists; choose a new path")
    result = (snapshot(args.service, args.database) if args.command == "snapshot" else
              compare(json.loads(args.before.read_text()), json.loads(args.after.read_text())))
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, indent=2, ensure_ascii=False) + "\n")
    print(json.dumps({"output": str(args.output), "passed": result.get("passed")}, ensure_ascii=False))
    if result.get("passed") is False:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
