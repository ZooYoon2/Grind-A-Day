"""DB 관계도 SVG 생성기.

실행 (저장소 루트에서): python docs/db/diagrams/build.py
→ docs/db/diagrams/*.svg 를 다시 만든다. Python 표준 라이브러리만 쓴다.

테이블·컬럼이 바뀌면 아래 TABLES 를, 그림 배치가 바뀌면 DIAGRAMS 를 고치고 다시 실행한다.
"""
from pathlib import Path
from xml.sax.saxutils import escape

OUT = Path(__file__).parent

# ---------------------------------------------------------------- 테이블 정의
# 컬럼: (이름, 타입, 키)  키: "PK" / "FK" / "PK FK" / ""
# planned=True 는 아직 없는 테이블 (점선으로 그림)
TABLES = {
    "t_collections": dict(cols=[
        ("id", "bigint", "PK"), ("type", "varchar", ""), ("part_number", "integer", ""),
        ("title", "varchar", ""), ("topics", "jsonb", "")]),
    "t_collection_vocab_entries": dict(cols=[
        ("collection_id", "bigint", "PK FK"), ("vocab_entry_id", "bigint", "PK FK"), ("position", "integer", "")]),
    "t_vocab_entries": dict(cols=[
        ("id", "bigint", "PK"), ("lemma", "varchar", ""), ("part_of_speech", "varchar", ""),
        ("meaning_ko", "varchar", ""), ("collocation", "varchar", ""), ("collocation_ko", "varchar", ""),
        ("topic", "varchar", ""), ("tip_ko", "text", "")]),
    "t_vocab_examples": dict(cols=[
        ("id", "bigint", "PK"), ("vocab_entry_id", "bigint", "FK"), ("type", "varchar", ""),
        ("sentence", "text", ""), ("sentence_ko", "text", ""), ("blank", "varchar", "")]),
    "t_question_vocab_entries": dict(cols=[
        ("question_id", "bigint", "PK FK"), ("vocab_entry_id", "bigint", "PK FK")]),
    "t_questions": dict(cols=[
        ("id", "bigint", "PK"), ("type", "varchar", ""), ("answer_type", "varchar", ""),
        ("prompt", "jsonb", ""), ("answer_key", "jsonb", ""), ("difficulty", "integer", ""),
        ("status", "varchar", ""), ("version", "integer", "")]),
    "t_explanations": dict(cols=[
        ("id", "bigint", "PK"), ("question_id", "bigint", "FK"), ("type", "varchar", ""),
        ("body", "text", "")]),
    "t_study_policies": dict(cols=[
        ("id", "bigint", "PK"), ("name", "varchar", ""), ("type", "varchar", ""), ("params", "jsonb", "")]),
    # ---- 사용자 (V3)
    "t_users": dict(cols=[("id", "bigint", "PK"), ("display_name", "varchar", ""), ("created_at", "timestamptz", "")]),
    "t_user_progress": dict(cols=[
        ("user_id", "bigint", "PK FK"), ("vocab_entry_id", "bigint", "PK FK"), ("policy_id", "bigint", "FK"),
        ("status", "varchar", ""), ("due_date", "date", ""), ("card_state", "varchar", ""), ("stage", "integer", ""),
        ("introduced_on", "date", ""), ("last_reviewed_at", "timestamptz", ""), ("graduated_on", "date", ""),
        ("mastered_on", "date", ""), ("review_count", "integer", ""), ("lapse_count", "integer", ""), ("is_leech", "boolean", "")]),
    "t_user_settings": dict(cols=[
        ("user_id", "bigint", "PK FK"), ("timezone", "varchar", ""), ("day_start_hour", "integer", ""),
        ("daily_new_limit", "integer", ""), ("review_cap", "integer", ""), ("backlog_stop", "integer", ""),
        ("no_new_weekday", "integer", ""), ("leech_threshold", "integer", ""), ("leech_daily_cap", "integer", ""),
        ("tts_rate", "double", ""), ("auto_advance_correct", "boolean", "")]),
    "t_study_sessions": dict(cols=[
        ("id", "uuid", "PK"), ("user_id", "bigint", "FK"), ("study_date", "date", ""), ("started_at", "timestamptz", ""),
        ("ended_at", "timestamptz", ""), ("new_count", "integer", ""), ("review_count", "integer", "")]),
    "t_attempts": dict(cols=[
        ("id", "uuid", "PK"), ("user_id", "bigint", "FK"), ("question_id", "bigint", "FK"), ("session_id", "uuid", "FK"),
        ("outcome", "varchar", ""), ("score", "double", ""), ("response", "jsonb", ""), ("response_ms", "integer", ""),
        ("stage_before", "integer", ""), ("stage_after", "integer", ""), ("is_retry", "boolean", ""),
        ("target_word_hit", "boolean", ""), ("study_date", "date", ""), ("created_at", "timestamptz", "")]),
}

# ---------------------------------------------------------------- 그림 정의
# tables: 이름 → (열 번호, y 오프셋)
# edges: (FK 쪽 테이블, FK 컬럼, 대상 테이블, 대상 컬럼[, "1:1"])  기본은 N : 1
# note: 그림 아래 한 줄 설명
# keys_only=True 면 키 컬럼만 그린다 (전체 그림용)
DIAGRAMS = {
    "overview": dict(keys_only=True, tables={
        "t_collections": (0, 0), "t_collection_vocab_entries": (1, 0), "t_vocab_entries": (2, 0), "t_vocab_examples": (3, 0),
        "t_questions": (0, 110), "t_question_vocab_entries": (1, 110), "t_explanations": (1, 210), "t_study_policies": (2, 210)},
        note="콘텐츠 테이블만 그림. 사용자 테이블은 복습 스케줄, 답안 제출·채점 그림 참고 (t_study_policies 는 t_user_progress 가 가리킴)",
        edges=[("t_collection_vocab_entries", "collection_id", "t_collections", "id"),
               ("t_collection_vocab_entries", "vocab_entry_id", "t_vocab_entries", "id"),
               ("t_vocab_examples", "vocab_entry_id", "t_vocab_entries", "id"),
               ("t_question_vocab_entries", "vocab_entry_id", "t_vocab_entries", "id"),
               ("t_question_vocab_entries", "question_id", "t_questions", "id"),
               ("t_explanations", "question_id", "t_questions", "id")]),
    "part-words": dict(tables={"t_collections": (0, 0), "t_collection_vocab_entries": (1, 0), "t_vocab_entries": (2, 0),
                              "t_vocab_examples": (3, 0)},
        edges=[("t_collection_vocab_entries", "collection_id", "t_collections", "id"),
               ("t_collection_vocab_entries", "vocab_entry_id", "t_vocab_entries", "id"),
               ("t_vocab_examples", "vocab_entry_id", "t_vocab_entries", "id")]),
    "solve-question": dict(tables={"t_vocab_examples": (0, 0), "t_vocab_entries": (1, 0),
                                   "t_question_vocab_entries": (2, 0), "t_questions": (3, 0), "t_explanations": (4, 0)},
        edges=[("t_vocab_examples", "vocab_entry_id", "t_vocab_entries", "id"),
               ("t_question_vocab_entries", "vocab_entry_id", "t_vocab_entries", "id"),
               ("t_question_vocab_entries", "question_id", "t_questions", "id"),
               ("t_explanations", "question_id", "t_questions", "id")]),
    "submit-attempt": dict(note="t_study_sessions.user_id → t_users 는 복습 스케줄 그림 참고",
        tables={"t_explanations": (0, 0), "t_questions": (1, 0), "t_attempts": (2, 0), "t_study_sessions": (3, 48)},
        edges=[("t_explanations", "question_id", "t_questions", "id"),
               ("t_attempts", "question_id", "t_questions", "id"),
               ("t_attempts", "session_id", "t_study_sessions", "id")]),
    "review-schedule": dict(note="t_attempts.question_id → t_questions 는 답안 제출·채점 그림 참고", tables={
        "t_vocab_entries": (0, 0), "t_study_policies": (0, 260), "t_user_progress": (1, 40), "t_users": (2, 40),
        "t_user_settings": (3, 0), "t_study_sessions": (3, 330), "t_attempts": (4, 160)},
        edges=[("t_user_progress", "vocab_entry_id", "t_vocab_entries", "id"),
               ("t_user_progress", "policy_id", "t_study_policies", "id"),
               ("t_user_progress", "user_id", "t_users", "id"),
               ("t_user_settings", "user_id", "t_users", "id", "1:1"),
               ("t_study_sessions", "user_id", "t_users", "id"),
               ("t_attempts", "session_id", "t_study_sessions", "id")]),
}

# ---------------------------------------------------------------- 스타일
FONT = "Pretendard, 'Malgun Gothic', 'Apple SD Gothic Neo', 'Noto Sans KR', sans-serif"
MONO = "'JetBrains Mono', Consolas, 'D2Coding', monospace"
FS, HEAD_H, ROW_H, PAD, COL_GAP, MARGIN = 13, 32, 24, 12, 84, 28
BADGE_W = 54
C = dict(bg="#ffffff", border="#cbd5e1", head="#eef2ff", head_text="#1e3a8a", text="#0f172a", type="#94a3b8",
         line="#64748b", pk_bg="#fef3c7", pk_fg="#92400e", fk_bg="#dbeafe", fk_fg="#1e40af",
         plan_head="#f8fafc", plan_text="#64748b", plan_border="#94a3b8", legend="#64748b")


def tw(s, size=FS, mono=False):
    """대략적인 글자 폭 (한글은 1em, 영문은 0.6em)."""
    return sum(size * (1.0 if ord(ch) > 0x1100 else (0.62 if mono else 0.58)) for ch in s)


def box_size(name, cols):
    name_w = max((tw(c[0], mono=True) for c in cols), default=0)
    type_w = max((tw(c[1], 11) for c in cols), default=0)
    w = max(PAD + BADGE_W + name_w + 18 + type_w + PAD, tw(name, 14, mono=True) + 2 * PAD + 44)
    return int(w + 0.5), HEAD_H + ROW_H * len(cols) + 6


def render(key, spec):
    keys_only = spec.get("keys_only", False)
    boxes = {}
    for name, (col, dy) in spec["tables"].items():
        cols = [c for c in TABLES[name]["cols"] if not keys_only or c[2]]
        w, h = box_size(name, cols)
        boxes[name] = dict(col=col, dy=dy, cols=cols, w=w, h=h, planned=TABLES[name].get("planned", False))
    ncol = max(b["col"] for b in boxes.values()) + 1
    col_w = [max((b["w"] for b in boxes.values() if b["col"] == i), default=0) for i in range(ncol)]
    x = MARGIN
    col_x = []
    for i in range(ncol):
        col_x.append(x)
        for b in boxes.values():
            if b["col"] == i:
                b["x"] = x + (col_w[i] - b["w"]) / 2
                b["y"] = MARGIN + b["dy"]
        x += col_w[i] + COL_GAP
    width = int(x - COL_GAP + MARGIN)
    body_h = max(b["y"] + b["h"] for b in boxes.values())
    height = int(body_h + (70 if spec.get("note") else 48))

    def row_y(name, col):
        b = boxes[name]
        i = [c[0] for c in b["cols"]].index(col)
        return b["y"] + HEAD_H + 3 + ROW_H * i + ROW_H / 2

    out = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" viewBox="0 0 {width} {height}" '
           f'font-family="{FONT}" font-size="{FS}">',
           f'<rect width="{width}" height="{height}" rx="12" fill="{C["bg"]}"/>']

    # 관계선 (상자보다 먼저 그려서 상자 아래로 깔리게)
    for src, scol, dst, dcol, *kind in spec["edges"]:
        one_to_one = kind == ["1:1"]
        a, b = boxes[src], boxes[dst]
        y1, y2 = row_y(src, scol), row_y(dst, dcol)
        if a["x"] < b["x"]:
            x1, x2, d1, d2 = a["x"] + a["w"], b["x"], 1, -1
        else:
            x1, x2, d1, d2 = a["x"], b["x"] + b["w"], -1, 1
        # 꺾이는 위치는 두 열 사이 가운데로 고정 → 같은 상자로 들어가는 선들이 한 줄로 겹침
        lo, hi = sorted((a["col"], b["col"]))
        mx = (col_x[lo] + col_w[lo] + col_x[hi]) / 2 if hi == lo + 1 else (x1 + x2) / 2
        out.append(f'<path d="M{x1} {y1} H{mx} V{y2} H{x2}" fill="none" stroke="{C["line"]}" stroke-width="1.5"/>')
        # N 쪽 (FK): 까마귀발. 1:1 이면 막대 2개
        if one_to_one:
            for off in (8, 13):
                bx = x1 + d1 * off
                out.append(f'<line x1="{bx}" y1="{y1 - 6}" x2="{bx}" y2="{y1 + 6}" stroke="{C["line"]}" stroke-width="1.5"/>')
        else:
            tip = x1 + d1 * 14
            for oy in (-7, 0, 7):
                out.append(f'<line x1="{tip}" y1="{y1}" x2="{x1}" y2="{y1 + oy}" stroke="{C["line"]}" stroke-width="1.5"/>')
        # 1 쪽 (PK): 세로 막대 2개 = 정확히 하나
        for off in (8, 13):
            bx = x2 + d2 * off
            out.append(f'<line x1="{bx}" y1="{y2 - 6}" x2="{bx}" y2="{y2 + 6}" stroke="{C["line"]}" stroke-width="1.5"/>')

    # 테이블 상자
    for name, b in boxes.items():
        x, y, w, h, plan = b["x"], b["y"], b["w"], b["h"], b["planned"]
        border = C["plan_border"] if plan else C["border"]
        dash = ' stroke-dasharray="5 4"' if plan else ""
        out.append(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="8" fill="#ffffff" stroke="{border}" stroke-width="1.2"{dash}/>')
        out.append(f'<path d="M{x} {y + 8} a8 8 0 0 1 8 -8 H{x + w - 8} a8 8 0 0 1 8 8 V{y + HEAD_H} H{x} Z" '
                   f'fill="{C["plan_head"] if plan else C["head"]}"/>')
        out.append(f'<line x1="{x}" y1="{y + HEAD_H}" x2="{x + w}" y2="{y + HEAD_H}" stroke="{border}" stroke-width="1"{dash}/>')
        out.append(f'<text x="{x + PAD}" y="{y + 21}" font-family="{MONO}" font-size="14" font-weight="700" '
                   f'fill="{C["plan_text"] if plan else C["head_text"]}">{escape(name)}</text>')
        if plan:
            out.append(f'<rect x="{x + w - PAD - 34}" y="{y + 8}" width="34" height="17" rx="8.5" fill="#e2e8f0"/>'
                       f'<text x="{x + w - PAD - 17}" y="{y + 20.5}" font-size="11" text-anchor="middle" fill="{C["plan_text"]}">예정</text>')
        for i, (col, typ, k) in enumerate(b["cols"]):
            cy = y + HEAD_H + 3 + ROW_H * i + ROW_H / 2
            bx = x + PAD
            for tag in k.split():
                bg, fg = (C["pk_bg"], C["pk_fg"]) if tag == "PK" else (C["fk_bg"], C["fk_fg"])
                out.append(f'<rect x="{bx}" y="{cy - 8}" width="20" height="16" rx="4" fill="{bg}"/>'
                           f'<text x="{bx + 10}" y="{cy + 4}" font-size="9.5" font-weight="700" text-anchor="middle" fill="{fg}">{tag}</text>')
                bx += 23
            out.append(f'<text x="{x + PAD + BADGE_W}" y="{cy + 4.5}" font-family="{MONO}" '
                       f'font-weight="{600 if k else 400}" fill="{C["plan_text"] if plan else C["text"]}">{escape(col)}</text>')
            if typ:
                out.append(f'<text x="{x + w - PAD}" y="{cy + 4}" font-size="11" text-anchor="end" fill="{C["type"]}">{escape(typ)}</text>')

    # 범례: 실제 기호를 그려서 설명
    ly = body_h + 26
    g, lx = [], MARGIN

    def label(t):
        nonlocal lx
        g.append(f'<text x="{lx}" y="{ly + 4}" font-size="11.5" fill="{C["legend"]}">{escape(t)}</text>')
        lx += tw(t, 11.5) + 22

    def badge(tag):
        nonlocal lx
        bg, fg = (C["pk_bg"], C["pk_fg"]) if tag == "PK" else (C["fk_bg"], C["fk_fg"])
        g.append(f'<rect x="{lx}" y="{ly - 8}" width="20" height="16" rx="4" fill="{bg}"/>'
                 f'<text x="{lx + 10}" y="{ly + 4}" font-size="9.5" font-weight="700" text-anchor="middle" fill="{fg}">{tag}</text>')
        lx += 26

    badge("PK"); label("기본키")
    badge("FK"); label("외래키")
    # 1 ──< N
    for off in (0, 5):
        g.append(f'<line x1="{lx + off}" y1="{ly - 6}" x2="{lx + off}" y2="{ly + 6}" stroke="{C["line"]}" stroke-width="1.5"/>')
    g.append(f'<line x1="{lx - 4}" y1="{ly}" x2="{lx + 44}" y2="{ly}" stroke="{C["line"]}" stroke-width="1.5"/>')
    for oy in (-7, 0, 7):
        g.append(f'<line x1="{lx + 30}" y1="{ly}" x2="{lx + 44}" y2="{ly + oy}" stroke="{C["line"]}" stroke-width="1.5"/>')
    lx += 52
    label("1 : N  (막대 쪽이 1, 갈래 쪽이 N)")
    g.append(f'<rect x="{lx}" y="{ly - 8}" width="26" height="16" rx="4" fill="none" stroke="{C["plan_border"]}" stroke-dasharray="4 3"/>')
    lx += 32
    label("아직 없는 테이블")
    if keys_only:
        label("· 키 컬럼만 표시")
    out.extend(g)
    if spec.get("note"):
        out.append(f'<text x="{MARGIN}" y="{ly + 24}" font-size="11.5" fill="{C["legend"]}">※ {escape(spec["note"])}</text>')
    out.append("</svg>")
    (OUT / f"{key}.svg").write_text("\n".join(out), encoding="utf-8")
    print(f"{key}.svg  {width}x{height}")


if __name__ == "__main__":
    for k, s in DIAGRAMS.items():
        render(k, s)
