"""Pure-Python A4 vector PDF-1.4 generator for pharmacy stoma supply orders.

Modern medical-editorial A4 layout with rounded vector cards, badge pills,
monospace GTIN/CIP codes, and WinAnsi (cp1252) French encoding. Zero pip deps.
"""

from __future__ import annotations

from datetime import datetime
import math
import re
from typing import Any
import unicodedata

from .const import DEFAULT_PATIENT_NAME

PAGE_WIDTH = 595.0
PAGE_HEIGHT = 842.0
MARGIN_H = 30.0
CONTENT_LEFT = MARGIN_H
CONTENT_RIGHT = PAGE_WIDTH - MARGIN_H
CONTENT_W = CONTENT_RIGHT - CONTENT_LEFT

COL_REF_W = 68.0
COL_GTIN_W = 112.0
COL_QTY_W = 54.0
COL_DESC_W = CONTENT_W - COL_REF_W - COL_GTIN_W - COL_QTY_W
TABLE_HEADER_H = 26.0
ROW_H = 38.0
CONTENT_BOTTOM_LIMIT = 786.0

# Bezier approximation constant for quarter-circle rounded corners
_KAPPA = 0.55228475


def _to_winansi_bytes(text: str) -> bytes:
    """Encode Unicode text to PDF WinAnsi (cp1252) bytes."""
    return text.encode("cp1252", errors="replace")


def _pdf_escape_literal(data: bytes) -> bytes:
    out = bytearray(b"(")
    for b in data:
        if b in (0x28, 0x29, 0x5C):
            out.append(0x5C)
            out.append(b)
        elif b < 0x20:
            out.append(0x20)
        else:
            out.append(b)
    out.append(0x29)
    return bytes(out)


def _rgb(r: int, g: int, b: int) -> str:
    return f"{r / 255.0:.3f} {g / 255.0:.3f} {b / 255.0:.3f}"


def _to_pdf_y(top_y: float) -> float:
    return PAGE_HEIGHT - top_y


def _approx_text_width(
    text: str, font_size: float, bold: bool = False, mono: bool = False
) -> float:
    if mono:
        return len(text) * font_size * 0.60
    factor = 0.545 if bold else 0.505
    return len(text) * font_size * factor


def _truncate_text(
    text: str,
    max_width: float,
    font_size: float,
    bold: bool = False,
    mono: bool = False,
) -> str:
    if not text:
        return ""
    if _approx_text_width(text, font_size, bold, mono) <= max_width:
        return text
    s = text
    while (
        len(s) > 1
        and _approx_text_width(s + "...", font_size, bold, mono) > max_width
    ):
        s = s[:-1]
    return s + "..."


def _wrap_lines(text: str, max_width: float, font_size: float) -> list[str]:
    if not text or not text.strip():
        return []
    lines: list[str] = []
    for para in text.replace("\r", "").split("\n"):
        words = [w for w in para.strip().split() if w]
        if not words:
            continue
        line = ""
        for word in words:
            candidate = f"{line} {word}" if line else word
            if _approx_text_width(candidate, font_size, False) <= max_width:
                line = candidate
            else:
                if line:
                    lines.append(line)
                line = word
        if line:
            lines.append(line)
    return lines


class _PdfPageStream:
    """Builds one crisp vector PDF page content stream."""

    def __init__(self) -> None:
        self._buf = bytearray()

    def _push_ascii(self, text: str) -> None:
        self._buf.extend(text.encode("ascii"))

    def fill_rect(
        self, x: float, top_y: float, w: float, h: float, r: int, g: int, b: int
    ) -> None:
        pdf_y = _to_pdf_y(top_y + h)
        self._push_ascii(
            f"{_rgb(r, g, b)} rg {x:.2f} {pdf_y:.2f} {w:.2f} {h:.2f} re f\n"
        )

    def _rounded_rect_path(
        self, x: float, top_y: float, w: float, h: float, radius: float
    ) -> str:
        rad = max(0.0, min(radius, w / 2.0, h / 2.0))
        y0 = _to_pdf_y(top_y + h)  # bottom in PDF coords
        y1 = _to_pdf_y(top_y)      # top in PDF coords
        x0 = x
        x1 = x + w
        k = rad * _KAPPA

        return (
            f"{x0 + rad:.2f} {y0:.2f} m "
            f"{x1 - rad:.2f} {y0:.2f} l "
            f"{x1 - rad + k:.2f} {y0:.2f} {x1:.2f} {y0 + rad - k:.2f} {x1:.2f} {y0 + rad:.2f} c "
            f"{x1:.2f} {y1 - rad:.2f} l "
            f"{x1:.2f} {y1 - rad + k:.2f} {x1 - rad + k:.2f} {y1:.2f} {x1 - rad:.2f} {y1:.2f} c "
            f"{x0 + rad:.2f} {y1:.2f} l "
            f"{x0 + rad - k:.2f} {y1:.2f} {x0:.2f} {y1 - rad + k:.2f} {x0:.2f} {y1 - rad:.2f} c "
            f"{x0:.2f} {y0 + rad:.2f} l "
            f"{x0:.2f} {y0 + rad - k:.2f} {x0 + rad - k:.2f} {y0:.2f} {x0 + rad:.2f} {y0:.2f} c h "
        )

    def fill_rounded_rect(
        self,
        x: float,
        top_y: float,
        w: float,
        h: float,
        radius: float,
        r: int,
        g: int,
        b: int,
    ) -> None:
        path = self._rounded_rect_path(x, top_y, w, h, radius)
        self._push_ascii(f"{_rgb(r, g, b)} rg {path}f\n")

    def stroke_rounded_rect(
        self,
        x: float,
        top_y: float,
        w: float,
        h: float,
        radius: float,
        r: int,
        g: int,
        b: int,
        line_width: float = 0.8,
    ) -> None:
        path = self._rounded_rect_path(x, top_y, w, h, radius)
        self._push_ascii(f"{line_width:.2f} w {_rgb(r, g, b)} RG {path}S\n")

    def fill_and_stroke_rounded_rect(
        self,
        x: float,
        top_y: float,
        w: float,
        h: float,
        radius: float,
        fill_rgb: tuple[int, int, int],
        stroke_rgb: tuple[int, int, int],
        line_width: float = 0.75,
    ) -> None:
        path = self._rounded_rect_path(x, top_y, w, h, radius)
        self._push_ascii(
            f"{line_width:.2f} w {_rgb(*fill_rgb)} rg {_rgb(*stroke_rgb)} RG {path}B\n"
        )

    def save(self) -> None:
        self._push_ascii("q\n")

    def restore(self) -> None:
        self._push_ascii("Q\n")

    def clip_rounded_rect(
        self, x: float, top_y: float, w: float, h: float, radius: float
    ) -> None:
        path = self._rounded_rect_path(x, top_y, w, h, radius)
        self._push_ascii(f"{path}W n\n")

    def fill_circle(
        self, cx: float, top_cy: float, rad: float, r: int, g: int, b: int
    ) -> None:
        cy = _to_pdf_y(top_cy)
        k = rad * _KAPPA
        path = (
            f"{cx + rad:.2f} {cy:.2f} m "
            f"{cx + rad:.2f} {cy + k:.2f} {cx + k:.2f} {cy + rad:.2f} {cx:.2f} {cy + rad:.2f} c "
            f"{cx - k:.2f} {cy + rad:.2f} {cx - rad:.2f} {cy + k:.2f} {cx - rad:.2f} {cy:.2f} c "
            f"{cx - rad:.2f} {cy - k:.2f} {cx - k:.2f} {cy - rad:.2f} {cx:.2f} {cy - rad:.2f} c "
            f"{cx + k:.2f} {cy - rad:.2f} {cx + rad:.2f} {cy - k:.2f} {cx + rad:.2f} {cy:.2f} c h "
        )
        self._push_ascii(f"{_rgb(r, g, b)} rg {path}f\n")

    def line(
        self,
        x1: float,
        top_y1: float,
        x2: float,
        top_y2: float,
        r: int,
        g: int,
        b: int,
        line_width: float = 0.75,
    ) -> None:
        self._push_ascii(
            f"{line_width:.2f} w {_rgb(r, g, b)} RG "
            f"{x1:.2f} {_to_pdf_y(top_y1):.2f} m "
            f"{x2:.2f} {_to_pdf_y(top_y2):.2f} l S\n"
        )

    def text(
        self,
        text: Any,
        x: float,
        baseline_top_y: float,
        font_size: float,
        r: int,
        g: int,
        b: int,
        *,
        bold: bool = False,
        mono: bool = False,
        align: str = "left",
        max_width: float | None = None,
    ) -> None:
        content = "" if text is None else str(text)
        if max_width is not None:
            content = _truncate_text(content, max_width, font_size, bold, mono)

        draw_x = x
        est_w = _approx_text_width(content, font_size, bold, mono)
        if align == "center":
            draw_x = x - est_w / 2.0
        elif align == "right":
            draw_x = x - est_w

        if mono:
            font_key = "/F4" if bold else "/F3"
        else:
            font_key = "/F2" if bold else "/F1"

        self._push_ascii(
            f"BT {font_key} {font_size:.1f} Tf {_rgb(r, g, b)} rg "
            f"1 0 0 1 {draw_x:.2f} {_to_pdf_y(baseline_top_y):.2f} Tm "
        )
        self._buf.extend(_pdf_escape_literal(_to_winansi_bytes(content)))
        self._push_ascii(" Tj ET\n")

    def to_bytes(self) -> bytes:
        return bytes(self._buf)


def _build_page_plans(item_count: int, summary_height: float) -> list[dict[str, Any]]:
    if item_count == 0:
        return [{"is_first": True, "start": 0, "end": 0, "draw_summary": True}]

    plans: list[dict[str, Any]] = []
    idx = 0
    is_first = True

    while idx < item_count:
        table_start_y = 228.0 if is_first else 118.0
        available_all = math.floor((CONTENT_BOTTOM_LIMIT - table_start_y) / ROW_H)
        available_with_summary = math.floor(
            (CONTENT_BOTTOM_LIMIT - summary_height - table_start_y) / ROW_H
        )
        remaining = item_count - idx

        if remaining <= available_with_summary:
            plans.append(
                {
                    "is_first": is_first,
                    "start": idx,
                    "end": item_count,
                    "draw_summary": True,
                }
            )
            idx = item_count
        else:
            count_on_page = max(1, min(remaining, available_all))
            plans.append(
                {
                    "is_first": is_first,
                    "start": idx,
                    "end": idx + count_on_page,
                    "draw_summary": False,
                }
            )
            idx += count_on_page
            is_first = False

    if plans and not plans[-1]["draw_summary"]:
        plans.append(
            {
                "is_first": False,
                "start": item_count,
                "end": item_count,
                "draw_summary": True,
            }
        )
    return plans


def _assemble_pdf(page_streams: list[_PdfPageStream]) -> bytes:
    objects: list[bytes] = []

    def add_object(raw: bytes) -> int:
        objects.append(raw)
        return len(objects)

    font_regular_id = add_object(
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"
    )
    font_bold_id = add_object(
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>"
    )
    font_mono_id = add_object(
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>"
    )
    font_mono_bold_id = add_object(
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Courier-Bold /Encoding /WinAnsiEncoding >>"
    )

    pages_obj_id = add_object(b"")  # placeholder
    page_ids: list[int] = []

    for stream in page_streams:
        content = stream.to_bytes()
        stream_obj = (
            f"<< /Length {len(content)} >>\nstream\n".encode("ascii")
            + content
            + b"\nendstream"
        )
        content_id = add_object(stream_obj)
        page_dict = (
            f"<< /Type /Page /Parent {pages_obj_id} 0 R "
            f"/MediaBox [0 0 {int(PAGE_WIDTH)} {int(PAGE_HEIGHT)}] "
            f"/Resources << /Font << /F1 {font_regular_id} 0 R /F2 {font_bold_id} 0 R "
            f"/F3 {font_mono_id} 0 R /F4 {font_mono_bold_id} 0 R >> >> "
            f"/Contents {content_id} 0 R >>"
        ).encode("ascii")
        page_ids.append(add_object(page_dict))

    kids_str = " ".join(f"{pid} 0 R" for pid in page_ids)
    objects[pages_obj_id - 1] = (
        f"<< /Type /Pages /Kids [{kids_str}] /Count {len(page_ids)} >>"
    ).encode("ascii")

    catalog_id = add_object(
        f"<< /Type /Catalog /Pages {pages_obj_id} 0 R >>".encode("ascii")
    )

    out = bytearray(b"%PDF-1.4\n")
    offsets: list[int] = [0]

    for idx, obj_bytes in enumerate(objects, start=1):
        offsets.append(len(out))
        out.extend(f"{idx} 0 obj\n".encode("ascii"))
        out.extend(obj_bytes)
        out.extend(b"\nendobj\n")

    xref_start = len(out)
    out.extend(f"xref\n0 {len(objects) + 1}\n".encode("ascii"))
    out.extend(b"0000000000 65535 f \n")
    for idx in range(1, len(objects) + 1):
        out.extend(f"{offsets[idx]:010d} 00000 n \n".encode("ascii"))

    out.extend(
        (
            f"trailer\n<< /Size {len(objects) + 1} /Root {catalog_id} 0 R >>\n"
            f"startxref\n{xref_start}\n%%EOF"
        ).encode("ascii")
    )
    return bytes(out)


def build_pdf_filename(patient_name: str, timestamp_ms: int | None = None) -> str:
    """Build a clean ASCII filename for a pharmacy order PDF."""
    raw = (patient_name or DEFAULT_PATIENT_NAME).strip() or DEFAULT_PATIENT_NAME
    normalized = unicodedata.normalize("NFKD", raw)
    ascii_only = "".join(ch for ch in normalized if not unicodedata.combining(ch))
    slug = re.sub(r"[^a-zA-Z0-9]+", "_", ascii_only).strip("_") or "patient"
    dt = (
        datetime.fromtimestamp(timestamp_ms / 1000.0)
        if timestamp_ms
        else datetime.now()
    )
    return f"bon_commande_stomie_{slug}_{dt.strftime('%Y-%m-%d')}.pdf"


def generate_pharmacy_order_pdf(
    *,
    patient_name: str,
    pharmacy_info: str,
    notes: str,
    items: list[dict[str, Any]],
    timestamp_ms: int | None = None,
    period_label: str = "Matériel de Stomathérapie",
) -> bytes:
    """Generate a modern, refined A4 vector PDF pharmacy order."""
    dt = (
        datetime.fromtimestamp(timestamp_ms / 1000.0)
        if timestamp_ms
        else datetime.now()
    )
    today_str = dt.strftime("%d/%m/%Y")
    display_patient = (
        (patient_name or DEFAULT_PATIENT_NAME).strip() or DEFAULT_PATIENT_NAME
    )
    display_pharmacy = (pharmacy_info or "").strip()

    wrapped_notes = _wrap_lines(notes or "", CONTENT_W - 32.0, 9.2)
    notes_card_h = (32.0 + len(wrapped_notes) * 14.0 + 8.0) if wrapped_notes else 0.0
    # Summary contains only Total bar + optional Notes card (no signature box)
    summary_block_h = 48.0 + (notes_card_h + 16.0 if notes_card_h > 0 else 0.0)

    plans = _build_page_plans(len(items), summary_block_h)
    total_pages = len(plans)
    total_boxes = sum(int(item.get("quantity") or 0) for item in items)
    total_refs = len(items)

    streams: list[_PdfPageStream] = []

    for idx, plan in enumerate(plans):
        page_num = idx + 1
        s = _PdfPageStream()

        if plan["is_first"]:
            # Top slim full-width decorative ribbon
            s.fill_rect(0, 0, PAGE_WIDTH, 5, 0, 157, 168)

            # Rounded Hero Header Card (Navy + subtle teal accent pill)
            hdr_y = 22.0
            hdr_h = 74.0
            s.fill_rounded_rect(
                CONTENT_LEFT, hdr_y, CONTENT_W, hdr_h, 12, 0, 54, 91
            )
            # Subtle decorative accent strip inside left edge
            s.fill_rounded_rect(
                CONTENT_LEFT + 14, hdr_y + 18, 4, hdr_h - 36, 2, 0, 180, 178
            )

            s.text(
                "COMMANDE PHARMACIE • MATÉRIEL DE STOMATHÉRAPIE",
                CONTENT_LEFT + 28,
                hdr_y + 29,
                8.2,
                148,
                224,
                232,
                bold=True,
            )
            s.text(
                "BON DE COMMANDE",
                CONTENT_LEFT + 28,
                hdr_y + 54,
                19.5,
                255,
                255,
                255,
                bold=True,
            )

            # Date Pill on right side of header
            date_pill_w = 132.0
            date_pill_h = 34.0
            date_pill_x = CONTENT_RIGHT - date_pill_w - 16.0
            date_pill_y = hdr_y + (hdr_h - date_pill_h) / 2.0
            s.fill_and_stroke_rounded_rect(
                date_pill_x,
                date_pill_y,
                date_pill_w,
                date_pill_h,
                9,
                (12, 74, 114),
                (52, 134, 168),
                0.75,
            )
            s.text(
                "DATE",
                date_pill_x + date_pill_w / 2.0,
                date_pill_y + 12.5,
                6.8,
                160,
                224,
                232,
                bold=True,
                align="center",
            )
            s.text(
                today_str,
                date_pill_x + date_pill_w / 2.0,
                date_pill_y + 26.5,
                10.5,
                255,
                255,
                255,
                bold=True,
                align="center",
            )

            # Patient Card (Clean, airy, rounded, left teal accent)
            card_y = hdr_y + hdr_h + 14.0
            card_h = 58.0
            s.fill_and_stroke_rounded_rect(
                CONTENT_LEFT,
                card_y,
                CONTENT_W,
                card_h,
                11,
                (246, 250, 253),
                (214, 228, 240),
                0.85,
            )
            s.fill_rounded_rect(
                CONTENT_LEFT + 12, card_y + 13, 3.5, card_h - 26, 2, 0, 157, 168
            )

            s.text(
                "PATIENT(E)",
                CONTENT_LEFT + 25,
                card_y + 22,
                7.5,
                94,
                118,
                142,
                bold=True,
            )
            s.text(
                display_patient,
                CONTENT_LEFT + 25,
                card_y + 42,
                13.5,
                0,
                54,
                91,
                bold=True,
                max_width=275,
            )

            if display_pharmacy:
                # Subtle vertical divider
                div_x = CONTENT_LEFT + 315.0
                s.line(div_x, card_y + 13, div_x, card_y + card_h - 13, 214, 228, 240, 0.75)
                s.text(
                    "PHARMACIE",
                    div_x + 14,
                    card_y + 22,
                    7.5,
                    94,
                    118,
                    142,
                    bold=True,
                )
                s.text(
                    display_pharmacy,
                    div_x + 14,
                    card_y + 41,
                    11,
                    30,
                    41,
                    59,
                    bold=True,
                    max_width=CONTENT_RIGHT - div_x - 24,
                )
            else:
                # Balanced emerald summary pill on right
                pill_text = (
                    f"{total_boxes} boîte{'s' if total_boxes > 1 else ''}"
                    f" • {total_refs} réf."
                )
                pill_w = 152.0
                pill_h = 28.0
                pill_x = CONTENT_RIGHT - pill_w - 16.0
                pill_y = card_y + (card_h - pill_h) / 2.0
                s.fill_and_stroke_rounded_rect(
                    pill_x,
                    pill_y,
                    pill_w,
                    pill_h,
                    14,
                    (233, 249, 244),
                    (153, 226, 206),
                    0.8,
                )
                s.text(
                    pill_text,
                    pill_x + pill_w / 2.0,
                    pill_y + 17.5,
                    9.3,
                    0,
                    102,
                    88,
                    bold=True,
                    align="center",
                )

            y = card_y + card_h + 24.0
        else:
            # Compact continuation header
            s.fill_rect(0, 0, PAGE_WIDTH, 4, 0, 157, 168)
            s.fill_rounded_rect(CONTENT_LEFT, 20, CONTENT_W, 46, 10, 0, 54, 91)
            s.text(
                "BON DE COMMANDE (SUITE)",
                CONTENT_LEFT + 16,
                47,
                12.5,
                255,
                255,
                255,
                bold=True,
            )
            s.text(
                f"{display_patient} • {today_str}",
                CONTENT_RIGHT - 16,
                47,
                9,
                168,
                226,
                232,
                align="right",
            )
            y = 84.0

        has_rows = plan["end"] > plan["start"]
        draw_empty = plan["is_first"] and len(items) == 0

        if has_rows or draw_empty:
            # Section heading with emerald dot
            s.fill_circle(CONTENT_LEFT + 5, y - 3.5, 3.5, 0, 157, 168)
            title = (
                "ARTICLES COMMANDÉS"
                if plan["is_first"]
                else "ARTICLES COMMANDÉS (SUITE)"
            )
            s.text(title, CONTENT_LEFT + 15, y, 10.5, 0, 54, 91, bold=True)
            if plan["is_first"] and items:
                s.text(
                    f"{len(items)} article{'s' if len(items) > 1 else ''}",
                    CONTENT_RIGHT - 2,
                    y,
                    8.5,
                    100,
                    116,
                    139,
                    align="right",
                )
            y += 10.0

            # Table Header Bar (rounded)
            s.fill_rounded_rect(
                CONTENT_LEFT, y, CONTENT_W, TABLE_HEADER_H, 8, 0, 54, 91
            )
            s.text("RÉF.", CONTENT_LEFT + 12, y + 16, 8.3, 224, 242, 250, bold=True)
            s.text(
                "DÉSIGNATION & CONDITIONNEMENT",
                CONTENT_LEFT + COL_REF_W + 10,
                y + 16,
                8.3,
                224,
                242,
                250,
                bold=True,
            )
            s.text(
                "CODE GTIN / CIP",
                CONTENT_LEFT + COL_REF_W + COL_DESC_W + 8,
                y + 16,
                8.3,
                224,
                242,
                250,
                bold=True,
            )
            s.text(
                "QTÉ",
                CONTENT_RIGHT - COL_QTY_W / 2.0,
                y + 16,
                8.3,
                224,
                242,
                250,
                bold=True,
                align="center",
            )
            y += TABLE_HEADER_H + 4.0

            if draw_empty:
                s.fill_and_stroke_rounded_rect(
                    CONTENT_LEFT,
                    y,
                    CONTENT_W,
                    ROW_H,
                    8,
                    (250, 252, 254),
                    (220, 232, 242),
                    0.75,
                )
                s.text(
                    "Aucun article sélectionné",
                    CONTENT_LEFT + 16,
                    y + 22,
                    9.5,
                    115,
                    130,
                    148,
                )
                y += ROW_H
            else:
                rows_start_y = y
                row_count = plan["end"] - plan["start"]
                table_body_h = row_count * ROW_H

                # Subtle outer rounded container clipped cleanly to rounded corners
                s.save()
                s.clip_rounded_rect(
                    CONTENT_LEFT,
                    rows_start_y,
                    CONTENT_W,
                    table_body_h,
                    9,
                )
                s.fill_rect(
                    CONTENT_LEFT,
                    rows_start_y,
                    CONTENT_W,
                    table_body_h,
                    255,
                    255,
                    255,
                )

                for rel_idx, i in enumerate(range(plan["start"], plan["end"])):
                    item = items[i]
                    if rel_idx % 2 == 1:
                        s.fill_rect(
                            CONTENT_LEFT,
                            y,
                            CONTENT_W,
                            ROW_H,
                            247,
                            250,
                            253,
                        )
                    if rel_idx > 0:
                        s.line(
                            CONTENT_LEFT,
                            y,
                            CONTENT_RIGHT,
                            y,
                            228,
                            236,
                            244,
                            0.65,
                        )

                    # Reference pill badge
                    ref_str = str(item.get("ref") or "---")
                    s.fill_rounded_rect(
                        CONTENT_LEFT + 8, y + 9, COL_REF_W - 14, 20, 6, 234, 243, 250
                    )
                    s.text(
                        ref_str,
                        CONTENT_LEFT + 8 + (COL_REF_W - 14) / 2.0,
                        y + 22,
                        8.3,
                        0,
                        54,
                        91,
                        bold=True,
                        mono=True,
                        align="center",
                        max_width=COL_REF_W - 18,
                    )

                    # Product Name & Detail
                    s.text(
                        item.get("name") or "",
                        CONTENT_LEFT + COL_REF_W + 10,
                        y + 15.5,
                        9.4,
                        15,
                        23,
                        42,
                        bold=True,
                        max_width=COL_DESC_W - 18,
                    )
                    s.text(
                        item.get("detail") or "",
                        CONTENT_LEFT + COL_REF_W + 10,
                        y + 29,
                        8.0,
                        0,
                        126,
                        136,
                        max_width=COL_DESC_W - 18,
                    )

                    # GTIN / CIP in clean monospace
                    s.text(
                        item.get("gtin") or "---",
                        CONTENT_LEFT + COL_REF_W + COL_DESC_W + 8,
                        y + 22,
                        8.3,
                        71,
                        85,
                        105,
                        mono=True,
                        max_width=COL_GTIN_W - 14,
                    )

                    # Quantity emerald pill badge
                    qty_w = 34.0
                    qty_h = 22.0
                    qty_x = CONTENT_RIGHT - COL_QTY_W / 2.0 - qty_w / 2.0
                    qty_y = y + (ROW_H - qty_h) / 2.0
                    s.fill_and_stroke_rounded_rect(
                        qty_x,
                        qty_y,
                        qty_w,
                        qty_h,
                        11,
                        (233, 249, 244),
                        (153, 226, 206),
                        0.8,
                    )
                    s.text(
                        str(item.get("quantity") or 0),
                        CONTENT_RIGHT - COL_QTY_W / 2.0,
                        y + 22.5,
                        10.2,
                        0,
                        94,
                        82,
                        bold=True,
                        align="center",
                    )

                    y += ROW_H

                s.restore()

                # Crisp outer border for the whole table body
                s.stroke_rounded_rect(
                    CONTENT_LEFT,
                    rows_start_y,
                    CONTENT_W,
                    table_body_h,
                    9,
                    214,
                    228,
                    240,
                    0.85,
                )

        if plan["draw_summary"]:
            y += 14.0
            # Sleek Emerald Total Card aligned right
            total_box_w = 244.0
            total_box_h = 34.0
            s.fill_rounded_rect(
                CONTENT_RIGHT - total_box_w,
                y,
                total_box_w,
                total_box_h,
                10,
                0,
                110,
                96,
            )
            s.text(
                "TOTAL BOÎTES / UNITÉS",
                CONTENT_RIGHT - total_box_w + 15,
                y + 20.5,
                9.0,
                208,
                244,
                238,
                bold=True,
            )
            s.text(
                str(total_boxes),
                CONTENT_RIGHT - 16,
                y + 21.5,
                13.0,
                255,
                255,
                255,
                bold=True,
                align="right",
            )
            y += total_box_h + 14.0

            if wrapped_notes:
                s.fill_and_stroke_rounded_rect(
                    CONTENT_LEFT,
                    y,
                    CONTENT_W,
                    notes_card_h,
                    10,
                    (247, 250, 253),
                    (214, 228, 240),
                    0.8,
                )
                s.fill_rounded_rect(
                    CONTENT_LEFT + 11,
                    y + 11,
                    3.0,
                    notes_card_h - 22,
                    1.5,
                    0,
                    157,
                    168,
                )
                s.text(
                    "CONSIGNES PARTICULIÈRES",
                    CONTENT_LEFT + 22,
                    y + 19,
                    8.3,
                    0,
                    54,
                    91,
                    bold=True,
                )
                ny = y + 34.0
                for line_text in wrapped_notes:
                    s.text(line_text, CONTENT_LEFT + 22, ny, 9.0, 51, 65, 85)
                    ny += 14.0

        # Minimal clean Footer
        s.line(
            CONTENT_LEFT,
            PAGE_HEIGHT - 38,
            CONTENT_RIGHT,
            PAGE_HEIGHT - 38,
            222,
            232,
            240,
            0.7,
        )
        s.text(
            "Bon de commande pharmacie • Matériel de stomathérapie",
            CONTENT_LEFT,
            PAGE_HEIGHT - 20,
            8.0,
            125,
            142,
            158,
        )
        s.text(
            f"Page {page_num} / {total_pages}",
            CONTENT_RIGHT,
            PAGE_HEIGHT - 20,
            8.0,
            100,
            116,
            139,
            bold=True,
            align="right",
        )

        streams.append(s)

    return _assemble_pdf(streams)
