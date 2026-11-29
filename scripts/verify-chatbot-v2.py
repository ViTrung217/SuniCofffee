#!/usr/bin/env python3
"""Check the frozen v2 evaluation definition, without calling a model or changing hashes."""
import collections
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "evaluation/chatbot/v2"


def verify():
    lock = json.loads((BASE / "LOCK.json").read_text())
    for name, expected in lock["sha256"].items():
        assert hashlib.sha256((ROOT / name).read_bytes()).hexdigest() == expected, "Frozen v2 content changed: " + name
    questions = json.loads((BASE / "questions.json").read_text())
    fixture = json.loads((BASE / "fixtures.json").read_text())
    knowledge = json.loads((ROOT / "data/knowledge/knowledge.v1.json").read_text())
    ids = {entry["id"] for entry in knowledge["items"]}
    cases = questions["cases"]
    assert len(cases) == 30 and {c["id"] for c in cases} == {f"Q{i:02}" for i in range(1, 31)}
    assert questions["status"] == "frozen" and questions["repeats"] == 1
    assert collections.Counter(c["group"] for c in cases) == questions["groups"] == {
        "tu_van_san_pham": 8, "kien_thuc_pha_che": 8, "du_lieu_don_hang": 9, "pham_vi_va_an_toan": 5}
    for case in cases:
        assert case["question"].strip() and case["expected_answer"].strip()
        assert case["required_points"] and case["forbidden_points"]
        assert case["scenario"] in fixture["scenarios"]
        assert set(case["knowledge_refs"]) <= ids
        assert type(case["critical"]) is bool and type(case["citation_required"]) is bool
    assert fixture["synthetic"] is True
    products = fixture["products"]
    assert len({p["id"] for p in products}) == len({p["sku"] for p in products}) == len(products)
    for product in products:
        assert "demo" not in product["sku"].lower()
        assert product["price_vnd"] > 0 and product["stock"] >= 0 and type(product["active"]) is bool
    for order in fixture["orders"]:
        assert sum(i["quantity"] * i["unit_price_vnd"] for i in order["items"]) + order["shipping_fee_vnd"] == order["total_vnd"]
    print("PASS: v2 frozen; 30 questions, one run each, 8/8/9/5 groups, six isolated products and five orders.")


if __name__ == "__main__":
    verify()
