"""Pure-Python A4 vector PDF-1.4 generator for pharmacy stoma supply orders.

Zero external dependencies. Uses WinAnsi (cp1252) encoding for French accents and symbols.
"""

from __future__ import annotations

from datetime import datetime
import math
import re
from typing import Any
import unicodedata

PAGE_WIDTH = 595.0
PAGE_HEIGHT = 842.0
MARGIN_H = 26.0
TABLE_LEFT = MARGIN_H
TABLE_RIGHT = PAGE_WIDTH - MARGIN_H
COL_REF_W = 62.0
COL_GTIN_W = 104.0
COL_QTY_W = 46.0
COL_DESC_W = TABLE_RIGHT - TABLE_LEFT - COL_REF_W - COL_GTIN_W - COL_QTY_W
TABLE_HEADER_H = 24.0
ROW_H = 32.0
CONTENT_BOTTOM_LIMIT = 788.0


def _to_winansi_bytes(text: str) -> bytes:
    """Encode Unicode text to PDF WinAnsi (cp1252) bytes."""
    return text.encode("cp1252", errors="replace")


def _pdf_escape_literal(data: bytes) -> bytes:
    out = bytearray(b"(")
    for b in data:
        if b in (0x28, 0x29, 0x5C):  # '(', ')', '\'
            out.append(0x5C)
            out.append(b)
        elif b < 0x20:
            out.append(0x20)
        else:
            out.append(b)
    out.append(0x29)  # ')'
    return bytes(out)


def _rgb(r: int, g: int, b: int) -> str:
    return f"{r / 255.0:.3f} {g / 255.0:.3f} {b / 255.0:.3f}"


def _to_pdf_y(top_y: float) -> float:
    return PAGE_HEIGHT - top_y


def _approx_text_width(text: str, font_size: float, bold: bool = False) -> float:
    factor = 0.54 if bold else 0.50
    return len(text) * font_size * factor


def _truncate_text(
    text: str, max_width: float, font_size: float, bold: bool = False
) -> str:
    if not text:
        return ""
    if _approx_text_width(text, font_size, bold) <= max_width:
        return text
    s = text
    while len(s) > 1 and _approx_text_width(s + "...", font_size, bold) > max_width:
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
    """Builds one PDF page content stream."""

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

    def stroke_rect(
        self,
        x: float,
        top_y: float,
        w: float,
        h: float,
        r: int,
        g: int,
        b: int,
        line_width: float = 0.8,
    ) -> None:
        pdf_y = _to_pdf_y(top_y + h)
        self._push_ascii(
            f"{line_width:.2f} w {_rgb(r, g, b)} RG "
            f"{x:.2f} {pdf_y:.2f} {w:.2f} {h:.2f} re S\n"
        )

    def line(
        self,
        x1: float,
        top_y1: float,
        x2: float,
        top_y2: float,
        r: int,
        g: int,
        b: int,
        line_width: float = 0.8,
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
        align: str = "left",
        max_width: float | None = None,
    ) -> None:
        content = "" if text is None else str(text)
        if max_width is not None:
            content = _truncate_text(content, max_width, font_size, bold)

        draw_x = x
        est_w = _approx_text_width(content, font_size, bold)
        if align == "center":
            draw_x = x - est_w / 2.0
        elif align == "right":
            draw_x = x - est_w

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
        table_start_y = 196.0 if is_first else 106.0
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
            f"/Resources << /Font << /F1 {font_regular_id} 0 R /F2 {font_bold_id} 0 R >> >> "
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
    raw = (patient_name or "patient").strip()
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
    period_label: str = "Commande Pharmacie",
) -> bytes:
    """Generate a ready-to-print A4 vector PDF pharmacy order."""
    dt = (
        datetime.fromtimestamp(timestamp_ms / 1000.0)
        if timestamp_ms
        else datetime.now()
    )
    today_str = dt.strftime("%d/%m/%Y")
    display_patient = (patient_name or "Non renseigné").strip().upper()
    display_period = period_label or "Commande Pharmacie"

    wrapped_notes = _wrap_lines(notes or "", TABLE_RIGHT - TABLE_LEFT - 24.0, 9.2)
    notes_card_h = (28.0 + len(wrapped_notes) * 13.0 + 8.0) if wrapped_notes else 0.0
    summary_block_h = 42.0 + (notes_card_h + 14.0 if notes_card_h > 0 else 0.0) + 92.0

    plans = _build_page_plans(len(items), summary_block_h)
    total_pages = len(plans)
    total_boxes = sum(int(item.get("quantity") or 0) for item in items)

    streams: list[_PdfPageStream] = []

    for idx, plan in enumerate(plans):
        page_num = idx + 1
        s = _PdfPageStream()

        if plan["is_first"]:
            # Header Navy + Teal accent bar
            s.fill_rect(0, 0, PAGE_WIDTH, 68, 0, 54, 91)
            s.fill_rect(0, 68, PAGE_WIDTH, 6, 0, 157, 168)

            s.text(
                "BON DE COMMANDE PHARMACIE",
                PAGE_WIDTH / 2.0,
                34,
                18,
                255,
                255,
                255,
                bold=True,
                align="center",
            )
            s.text(
                f"Matériel de Stomathérapie • {display_period}",
                PAGE_WIDTH / 2.0,
                52,
                9.5,
                196,
                238,
                242,
                align="center",
            )

            # Patient Card
            y = 88.0
            s.fill_rect(TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, 68, 240, 246, 250)
            s.stroke_rect(
                TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, 68, 208, 224, 235, 0.8
            )

            s.text("PATIENT(E) :", TABLE_LEFT + 14, y + 22, 11, 0, 54, 91, bold=True)
            s.text(
                display_patient,
                TABLE_LEFT + 95,
                y + 22,
                11,
                25,
                35,
                45,
                bold=True,
                max_width=320,
            )

            s.text(
                f"Date de la commande : {today_str}",
                TABLE_LEFT + 14,
                y + 40,
                9.2,
                70,
                90,
                110,
            )
            s.text(
                "Prescription : Ordonnance en cours",
                TABLE_RIGHT - 14,
                y + 40,
                9.2,
                0,
                105,
                92,
                bold=True,
                align="right",
            )

            if pharmacy_info and pharmacy_info.strip():
                s.text(
                    f"Pharmacie : {pharmacy_info.strip()}",
                    TABLE_LEFT + 14,
                    y + 56,
                    9,
                    60,
                    80,
                    100,
                    max_width=TABLE_RIGHT - TABLE_LEFT - 28,
                )
            else:
                s.text(
                    "Système principal : SenSura® Mio Click (Anneau 50 mm) & Accessoires Brava®",
                    TABLE_LEFT + 14,
                    y + 56,
                    8.8,
                    0,
                    130,
                    140,
                )

            y = 176.0
        else:
            s.fill_rect(0, 0, PAGE_WIDTH, 48, 0, 54, 91)
            s.fill_rect(0, 48, PAGE_WIDTH, 4, 0, 157, 168)
            s.text(
                "BON DE COMMANDE PHARMACIE (SUITE)",
                TABLE_LEFT,
                29,
                13,
                255,
                255,
                255,
                bold=True,
            )
            s.text(
                f"{display_patient} • {today_str}",
                TABLE_RIGHT,
                29,
                9,
                196,
                238,
                242,
                align="right",
            )
            y = 82.0

        has_rows = plan["end"] > plan["start"]
        draw_empty = plan["is_first"] and len(items) == 0

        if has_rows or draw_empty:
            title = (
                f"ARTICLES COMMANDÉS ({len(items)})"
                if plan["is_first"]
                else "ARTICLES COMMANDÉS (SUITE)"
            )
            s.text(title, TABLE_LEFT + 2, y, 11, 0, 54, 91, bold=True)
            y += 10.0

            # Table Header
            s.fill_rect(
                TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, TABLE_HEADER_H, 0, 54, 91
            )
            s.text("RÉF.", TABLE_LEFT + 8, y + 15, 8.8, 255, 255, 255, bold=True)
            s.text(
                "DÉSIGNATION & CONDITIONNEMENT",
                TABLE_LEFT + COL_REF_W + 8,
                y + 15,
                8.8,
                255,
                255,
                255,
                bold=True,
            )
            s.text(
                "CODE GTIN / CIP",
                TABLE_LEFT + COL_REF_W + COL_DESC_W + 8,
                y + 15,
                8.8,
                255,
                255,
                255,
                bold=True,
            )
            s.text(
                "QTÉ",
                TABLE_RIGHT - COL_QTY_W / 2.0,
                y + 15,
                8.8,
                255,
                255,
                255,
                bold=True,
                align="center",
            )
            y += TABLE_HEADER_H

            if draw_empty:
                s.fill_rect(
                    TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, ROW_H, 255, 255, 255
                )
                s.stroke_rect(
                    TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, ROW_H, 215, 230, 240, 0.8
                )
                s.text(
                    "Aucun article sélectionné", TABLE_LEFT + 12, y + 19, 9, 120, 130, 140
                )
                y += ROW_H
            else:
                for i in range(plan["start"], plan["end"]):
                    item = items[i]
                    if i % 2 == 0:
                        s.fill_rect(
                            TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, ROW_H, 255, 255, 255
                        )
                    else:
                        s.fill_rect(
                            TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, ROW_H, 244, 248, 252
                        )
                    s.stroke_rect(
                        TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, ROW_H, 215, 230, 240, 0.7
                    )

                    s.text(
                        item.get("ref") or "---",
                        TABLE_LEFT + 8,
                        y + 18,
                        9,
                        0,
                        54,
                        91,
                        bold=True,
                        max_width=COL_REF_W - 12,
                    )
                    s.text(
                        item.get("name") or "",
                        TABLE_LEFT + COL_REF_W + 8,
                        y + 13,
                        9,
                        25,
                        35,
                        45,
                        bold=True,
                        max_width=COL_DESC_W - 16,
                    )
                    s.text(
                        item.get("detail") or "",
                        TABLE_LEFT + COL_REF_W + 8,
                        y + 25,
                        7.8,
                        0,
                        128,
                        138,
                        max_width=COL_DESC_W - 16,
                    )
                    s.text(
                        item.get("gtin") or "---",
                        TABLE_LEFT + COL_REF_W + COL_DESC_W + 8,
                        y + 18,
                        8.4,
                        85,
                        105,
                        125,
                        max_width=COL_GTIN_W - 14,
                    )
                    s.text(
                        str(item.get("quantity") or 0),
                        TABLE_RIGHT - COL_QTY_W / 2.0,
                        y + 18,
                        10,
                        0,
                        54,
                        91,
                        bold=True,
                        align="center",
                    )
                    y += ROW_H

        if plan["draw_summary"]:
            y += 10.0
            total_box_w = 228.0
            s.fill_rect(
                TABLE_RIGHT - total_box_w, y, total_box_w, 28, 230, 242, 248
            )
            s.stroke_rect(
                TABLE_RIGHT - total_box_w, y, total_box_w, 28, 190, 220, 235, 0.8
            )
            s.text(
                "TOTAL BOÎTES / UNITÉS :",
                TABLE_RIGHT - total_box_w + 12,
                y + 18,
                9.6,
                0,
                54,
                91,
                bold=True,
            )
            s.text(
                str(total_boxes),
                TABLE_RIGHT - 14,
                y + 18,
                11,
                0,
                54,
                91,
                bold=True,
                align="right",
            )
            y += 38.0

            if wrapped_notes:
                s.fill_rect(
                    TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, notes_card_h, 246, 248, 250
                )
                s.stroke_rect(
                    TABLE_LEFT,
                    y,
                    TABLE_RIGHT - TABLE_LEFT,
                    notes_card_h,
                    215,
                    224,
                    232,
                    0.7,
                )
                s.text(
                    "CONSIGNES PARTICULIÈRES / LIVRAISON :",
                    TABLE_LEFT + 12,
                    y + 17,
                    9,
                    0,
                    54,
                    91,
                    bold=True,
                )
                ny = y + 31.0
                for line_text in wrapped_notes:
                    s.text(line_text, TABLE_LEFT + 12, ny, 8.8, 40, 50, 60)
                    ny += 13.0
                y += notes_card_h + 14.0

            sig_w = 230.0
            s.fill_rect(TABLE_RIGHT - sig_w, y, sig_w, 74, 248, 250, 252)
            s.stroke_rect(TABLE_RIGHT - sig_w, y, sig_w, 74, 200, 215, 225, 0.9)
            s.text(
                "Date & Signature / Visa Pharmacie :",
                TABLE_RIGHT - sig_w + 12,
                y + 18,
                8.5,
                95,
                115,
                130,
            )

        # Footer
        s.line(
            TABLE_LEFT,
            PAGE_HEIGHT - 36,
            TABLE_RIGHT,
            PAGE_HEIGHT - 36,
            215,
            225,
            235,
            0.7,
        )
        s.text(
            "Document généré via Home Assistant — Bon de commande pharmacie",
            TABLE_LEFT,
            PAGE_HEIGHT - 18,
            8,
            115,
            130,
            145,
        )
        s.text(
            f"Page {page_num} / {total_pages}",
            TABLE_RIGHT,
            PAGE_HEIGHT - 18,
            8,
            115,
            130,
            145,
            bold=True,
            align="right",
        )

        streams.append(s)

    return _assemble_pdf(streams)
