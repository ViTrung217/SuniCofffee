#!/usr/bin/env python3
"""Validate the frozen v3 suite without reading API keys or calling external services."""
import collections
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "evaluation/chatbot/v3"

def main():
    lock = json.loads((BASE / "LOCK.json").read_text())
    assert lock["version"] == "3.0.0" and lock["status"] == "frozen"
    required = {"evaluation/chatbot/v3/" + name for name in ("questions.json", "fixtures.json", "QUESTIONS.md", "PROTOCOL.md")}
    required |= {"scripts/verify-chatbot-v3.py", "src/test/java/vn/sunicoffee/chat/ChatbotEvaluationV3IT.java",
                 "src/test/java/vn/sunicoffee/chat/ChatbotEvaluationV2IT.java", "data/knowledge/knowledge.v1.json", "data/knowledge/sources.v1.json"}
    assert set(lock["sha256"]) == required
    for path, expected in lock["sha256"].items():
        assert hashlib.sha256((ROOT / path).read_bytes()).hexdigest() == expected, "Frozen content changed: " + path
    q = json.loads((BASE / "questions.json").read_text())
    f = json.loads((BASE / "fixtures.json").read_text())
    assert q["model"] == "gemini-3.5-flash-lite" and q["search_provider"] == "tavily" and q["web_search_enabled"]
    assert q["status"] == "frozen" and q["repeats"] == 1 and len(q["cases"]) == 30
    assert [c["id"] for c in q["cases"]] == [f"Q{i:02}" for i in range(1, 31)]
    assert collections.Counter(c["group"] for c in q["cases"]) == q["groups"]
    assert {c["id"] for c in q["cases"] if c["requires_web"]} == {"Q11", "Q12", "Q14", "Q15"}
    knowledge = json.loads((ROOT / "data/knowledge/knowledge.v1.json").read_text())
    ids = {e["id"] for e in knowledge["items"]}
    for c in q["cases"]:
        assert c["question"] and c["expected_answer"] and c["required_points"] and c["forbidden_points"]
        assert c["scenario"] in f["scenarios"] and set(c["knowledge_refs"]) <= ids
        if c["requires_web"]:
            assert c["citation_required"] and c["reference_urls"] and not c["knowledge_refs"]
    assert f["synthetic"] is True
    for order in f["orders"]:
        assert sum(i["quantity"] * i["unit_price_vnd"] for i in order["items"]) + order["shipping_fee_vnd"] == order["total_vnd"]
    print("PASS: v3 locked; 30 single-turn cases, 4 mandatory web cases, isolated fixtures.")

if __name__ == "__main__":
    main()
