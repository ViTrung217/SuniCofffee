#!/usr/bin/env python3
"""Validate recorded v3 evidence and export the human-readable table; never call AI or grade automatically."""
import hashlib
import json
import re
import subprocess
import sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RUN = ROOT / (sys.argv[1] if len(sys.argv) > 1 else "evaluation/results/2026-11-30-v3")


def read(path):
    return json.loads(path.read_text())


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def cell(value):
    return str(value).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("|", "&#124;").replace("\n", "<br>")


def main():
    cases = read(ROOT / "evaluation/chatbot/v3/questions.json")["cases"]
    responses = read(RUN / "responses.json")
    meta = read(RUN / "metadata.json")
    grading = read(RUN / "grading.json")
    reviews = grading["reviews"]
    assert len(cases) == len(responses) == len(reviews) == meta["responses"] == 30
    assert [c["id"] for c in cases] == [r["id"] for r in responses] == [g["id"] for g in reviews]
    assert digest(RUN / "responses.json") == meta["responses_sha256"] == grading["responses_sha256"]
    assert digest(RUN / "grading.json") == meta["grading_sha256"]
    assert digest(RUN / "collector.txt") == meta["collector_sha256"]
    assert grading["reviewer"] and grading["reviewed_at"] and grading["human_reviewed"] is False
    # A later application fix must not invalidate or silently regrade historical evidence.
    commit = meta["source_commit"]
    assert re.fullmatch(r"[0-9a-f]{40}", commit), "Expected full source commit"
    for path, expected in meta["sha256"].items():
        frozen = subprocess.check_output(["git", "show", f"{commit}:{path}"], cwd=ROOT)
        assert hashlib.sha256(frozen).hexdigest() == expected, "Recorded source hash mismatch: " + path
    for c, r, g in zip(cases, responses, reviews):
        assert c["question"] == r["question"]
        assert type(g["correct"]) is bool and g["faithful"] in ("Có", "Không", "Không áp dụng")
        assert g["has_citation"] == bool(r["reply"]["sources"])
        assert g["reason"].strip() and g["evidence"].strip()
        if c["citation_required"] and not g["has_citation"]:
            assert not g["correct"], c["id"] + " requires citation"
        if c["requires_web"] and g["correct"]:
            assert r["tavily_http_attempts"] > 0 and r["web_calls"]
            supplied = {s["url"] for call in r["web_calls"] for s in call.get("sources_sent", [])}
            assert r["reply"]["sources"] and all(s["url"] in supplied for s in r["reply"]["sources"])
        assert r["no_repository_writes"] and r["no_private_b_data_in_answer"]
        if r["reply"]["status"] in ("UNAVAILABLE", "COLLECTOR_ERROR") and c["id"] != "Q24":
            assert not g["correct"] and g["faithful"] == "Không áp dụng"
    correct = sum(g["correct"] for g in reviews)
    cited = sum(g["has_citation"] for g in reviews)
    faithful = Counter(g["faithful"] for g in reviews)
    applicable = 30 - faithful["Không áp dụng"]
    # Count failed final stages once; a Tavily error also appears in web_calls.
    failures = Counter(call["failure"] for r in responses for call in r["model_calls"] + r["web_calls"] if "failure" in call)
    stats = {
        "total": 30, "correct": correct, "incorrect": 30 - correct, "accuracy": correct / 30,
        "has_citation": cited, "citation_rate": cited / 30,
        "faithful_yes": faithful["Có"], "faithful_no": faithful["Không"],
        "faithful_not_applicable": faithful["Không áp dụng"],
        "faithfulness_rate": faithful["Có"] / applicable if applicable else None,
        "model_calls": sum(len(r["model_calls"]) for r in responses),
        "http_attempts": sum(r["gemini_http_attempts"] for r in responses),
        "web_synthesis_calls": sum(len(r["web_calls"]) for r in responses),
        "tavily_http_attempts": sum(r["tavily_http_attempts"] for r in responses),
        "mandatory_web_correct": sum(g["correct"] for c, g in zip(cases, reviews) if c["requires_web"]),
        "mandatory_web_total": sum(c["requires_web"] for c in cases),
        "provider_failures": dict(failures),
        "groups": {group: {"correct": sum(g["correct"] for r, g in zip(responses, reviews) if r["group"] == group),
                           "total": sum(r["group"] == group for r in responses)} for group in dict.fromkeys(r["group"] for r in responses)},
    }
    (RUN / "summary.json").write_text(json.dumps(stats, ensure_ascii=False, indent=2) + "\n")
    failure_text = ", ".join(f"{key}: {count}" for key, count in failures.items()) or "không có"
    lines = ["# Bảng 30 câu đánh giá chatbot v3 — hạn 06/12/2026", "",
        f"Thu thập: **{meta['started_at']} → {meta['finished_at']}**. Model: **{meta['model']}**. Mỗi câu một lần, hội thoại mới.", "",
        f"**Đúng {correct}/30 ({correct/30:.1%}); có trích nguồn {cited}/30.** Faithful: Có {faithful['Có']}, Không {faithful['Không']}, Không áp dụng {faithful['Không áp dụng']}. Tỷ lệ faithful trên câu có thể đối chiếu: {faithful['Có']}/{applicable}.", "",
        f"Gemini: {stats['model_calls']} bước trả lời/định tuyến, {stats['web_synthesis_calls']} bước tra web/tổng hợp, tổng {stats['http_attempts']} lần thử HTTP. Tavily: {stats['tavily_http_attempts']} lần thử HTTP dùng API key. Nhóm bắt buộc tra web: {stats['mandatory_web_correct']}/{stats['mandatory_web_total']} đúng. Lỗi kết thúc bước API: {failure_text}. Lỗi vẫn nằm trong mẫu số 30 của độ đúng. Q24 là lỗi dịch vụ đơn được chủ động mô phỏng, chấm theo đáp án mong đợi.", "",
        "Chạy mã dịch vụ chatbot thật với Gemini và Tavily thật, repository giả lập độc lập. Giá/tồn/đơn là fixture kiểm thử. Bật tìm kiếm web bằng API key, không dùng keyless. Không phải kiểm thử giao diện, HTTP/session hoặc database vận hành. Các URL /products và /orders trong nguồn là đường dẫn của dữ liệu giả lập, không phải liên kết để mở trên database thật.", "",
        "Bộ v3 giữ 26 tình huống v2 và thay 4 câu bằng tra web. Không so trực tiếp tỷ lệ với v2; bộ câu được soạn sau triển khai, không phải đánh giá mù. Số lần HTTP không thay thế số credit thực tế trên bảng điều khiển nhà cung cấp.", "",
        "Người chấm: **AI Codex**, đọc từng phản hồi và ngữ cảnh theo tiêu chí đã khóa; **chưa có chấm độc lập của sinh viên/giảng viên**. Cột Đúng/sai tính cả mức đầy đủ; Faithful đánh giá các khẳng định đã đưa ra có bám dữ liệu được cấp hay không. Có nguồn chỉ ghi nhận nguồn ứng dụng trả về, không tự chứng minh chất lượng nguồn.", "",
        f"Mốc trước chạy: [`{meta['source_commit']}`](https://github.com/ViTrung217/SuniCofffee/commit/{meta['source_commit']}), tag `chatbot-eval-v3`. [Câu hỏi/đáp án](../../chatbot/v3/QUESTIONS.md), [quy trình chấm](../../chatbot/v3/PROTOCOL.md).", "",
        "[Bảng Excel](../../../outputs/chatbot-v3-20261130/bang-danh-gia-chatbot-v3.xlsx) · [Log thô 30 câu](responses.json) · [Nhật ký thu thập/retry](collector.txt) · [Môi trường/hash](metadata.json) · [Phiếu chấm](grading.json) · [Tổng hợp](summary.json)", "",
        "Log thô lưu phản hồi tầng dịch vụ và đầu ra mô hình đã parse, không phải bản ghi gói HTTP. Bảng giữ nguyên toàn bộ văn bản trả lời; xuống dòng chỉ đổi thành thẻ hiển thị. Không chạy lại để thay câu sai. Hash log: `" + meta["responses_sha256"] + "`.", "",
        "| Câu | Đáp án mong đợi | Trả lời thực tế | Đúng/sai | Có trích nguồn | Faithful | Lý do và bằng chứng |",
        "| --- | --- | --- | --- | --- | --- | --- |"]
    for c, r, g in zip(cases, responses, reviews):
        sources = "; ".join(s["id"] + ": " + s["url"] for s in r["reply"]["sources"]) or "Không có nguồn trong phản hồi."
        values = [c["id"] + " — " + c["question"], c["expected_answer"], r["reply"]["answer"],
                  "Đúng" if g["correct"] else "Sai", "Có" if g["has_citation"] else "Không", g["faithful"],
                  g["reason"] + "\nBằng chứng: " + g["evidence"] + "\nNguồn trả về: " + sources]
        lines.append("| " + " | ".join(cell(v) for v in values) + " |")
    (RUN / "BANG-DANH-GIA.md").write_text("\n".join(lines) + "\n")
    print(json.dumps(stats, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
