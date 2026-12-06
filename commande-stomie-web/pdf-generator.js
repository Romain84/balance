/**
 * Générateur PDF A4 vectoriel 100 % autonome (hors-ligne, sans dépendance externe)
 * Format PDF 1.4 avec encodage WinAnsi pour accents français et symboles (®, ×, Ø, —).
 */
(function (global) {
  const PAGE_WIDTH = 595;
  const PAGE_HEIGHT = 842;
  const MARGIN_H = 26;
  const TABLE_LEFT = MARGIN_H;
  const TABLE_RIGHT = PAGE_WIDTH - MARGIN_H;
  const COL_REF_W = 62;
  const COL_GTIN_W = 104;
  const COL_QTY_W = 46;
  const COL_DESC_W = TABLE_RIGHT - TABLE_LEFT - COL_REF_W - COL_GTIN_W - COL_QTY_W;
  const TABLE_HEADER_H = 24;
  const ROW_H = 32;
  const CONTENT_BOTTOM_LIMIT = 788;

  const WIN_ANSI_EXTRA = {
    0x20AC: 0x80, // €
    0x201A: 0x82,
    0x0192: 0x83,
    0x201E: 0x84,
    0x2026: 0x85, // …
    0x2020: 0x86,
    0x2021: 0x87,
    0x02C6: 0x88,
    0x2030: 0x89,
    0x0160: 0x8A,
    0x2039: 0x8B,
    0x0152: 0x8C, // Œ
    0x017D: 0x8E,
    0x2018: 0x91,
    0x2019: 0x92, // ’
    0x201C: 0x93,
    0x201D: 0x94,
    0x2022: 0x95, // •
    0x2013: 0x96, // –
    0x2014: 0x97, // —
    0x02DC: 0x98,
    0x2122: 0x99, // ™
    0x0161: 0x9A,
    0x203A: 0x9B,
    0x0153: 0x9C, // œ
    0x017E: 0x9E,
    0x0178: 0x9F
  };

  function stringToWinAnsiBytes(str) {
    const out = [];
    for (let i = 0; i < str.length; i++) {
      const code = str.charCodeAt(i);
      if (code <= 0xFF) {
        out.push(code);
      } else if (WIN_ANSI_EXTRA[code] !== undefined) {
        out.push(WIN_ANSI_EXTRA[code]);
      } else {
        out.push(0x3F); // '?'
      }
    }
    return out;
  }

  function pdfEscapeLiteralBytes(bytes) {
    const out = [0x28]; // '('
    for (const b of bytes) {
      if (b === 0x28 || b === 0x29 || b === 0x5C) {
        out.push(0x5C, b);
      } else if (b < 0x20) {
        out.push(0x20);
      } else {
        out.push(b);
      }
    }
    out.push(0x29); // ')'
    return out;
  }

  function asciiBytes(str) {
    const arr = [];
    for (let i = 0; i < str.length; i++) {
      arr.push(str.charCodeAt(i) & 0x7F);
    }
    return arr;
  }

  function rgb(r, g, b) {
    return `${(r / 255).toFixed(3)} ${(g / 255).toFixed(3)} ${(b / 255).toFixed(3)}`;
  }

  function toPdfY(topY) {
    return PAGE_HEIGHT - topY;
  }

  function approxTextWidth(text, fontSize, isBold) {
    const factor = isBold ? 0.54 : 0.50;
    return text.length * fontSize * factor;
  }

  function truncateText(text, maxWidth, fontSize, isBold) {
    if (!text) return "";
    if (approxTextWidth(text, fontSize, isBold) <= maxWidth) return text;
    let s = text;
    while (s.length > 1 && approxTextWidth(s + "...", fontSize, isBold) > maxWidth) {
      s = s.slice(0, -1);
    }
    return s + "...";
  }

  function wrapLines(text, maxWidth, fontSize) {
    if (!text || !text.trim()) return [];
    const lines = [];
    const paragraphs = text.replace(/\r/g, "").split("\n");
    for (const para of paragraphs) {
      const words = para.trim().split(/\s+/).filter(Boolean);
      if (words.length === 0) continue;
      let line = "";
      for (const w of words) {
        const candidate = line ? `${line} ${w}` : w;
        if (approxTextWidth(candidate, fontSize, false) <= maxWidth) {
          line = candidate;
        } else {
          if (line) lines.push(line);
          line = w;
        }
      }
      if (line) lines.push(line);
    }
    return lines;
  }

  class PdfPageStream {
    constructor() {
      this.chunks = [];
    }

    pushAscii(str) {
      this.chunks.push(...asciiBytes(str));
    }

    fillRect(x, topY, w, h, r, g, b) {
      const pdfY = toPdfY(topY + h);
      this.pushAscii(`${rgb(r, g, b)} rg ${x.toFixed(2)} ${pdfY.toFixed(2)} ${w.toFixed(2)} ${h.toFixed(2)} re f\n`);
    }

    strokeRect(x, topY, w, h, r, g, b, lineWidth = 0.8) {
      const pdfY = toPdfY(topY + h);
      this.pushAscii(`${lineWidth.toFixed(2)} w ${rgb(r, g, b)} RG ${x.toFixed(2)} ${pdfY.toFixed(2)} ${w.toFixed(2)} ${h.toFixed(2)} re S\n`);
    }

    line(x1, topY1, x2, topY2, r, g, b, lineWidth = 0.8) {
      this.pushAscii(`${lineWidth.toFixed(2)} w ${rgb(r, g, b)} RG ${x1.toFixed(2)} ${toPdfY(topY1).toFixed(2)} m ${x2.toFixed(2)} ${toPdfY(topY2).toFixed(2)} l S\n`);
    }

    text(str, x, baselineTopY, fontSize, r, g, b, options = {}) {
      const { bold = false, align = "left", maxWidth = null } = options;
      let content = String(str ?? "");
      if (maxWidth !== null) {
        content = truncateText(content, maxWidth, fontSize, bold);
      }
      let drawX = x;
      const estW = approxTextWidth(content, fontSize, bold);
      if (align === "center") drawX = x - estW / 2;
      else if (align === "right") drawX = x - estW;

      const fontKey = bold ? "/F2" : "/F1";
      this.pushAscii(`BT ${fontKey} ${fontSize.toFixed(1)} Tf ${rgb(r, g, b)} rg 1 0 0 1 ${drawX.toFixed(2)} ${toPdfY(baselineTopY).toFixed(2)} Tm `);
      this.chunks.push(...pdfEscapeLiteralBytes(stringToWinAnsiBytes(content)));
      this.pushAscii(" Tj ET\n");
    }

    toUint8Array() {
      return new Uint8Array(this.chunks);
    }
  }

  function buildPagePlans(itemCount, summaryHeight) {
    if (itemCount === 0) {
      return [{ isFirstPage: true, start: 0, end: 0, drawSummary: true }];
    }
    const plans = [];
    let idx = 0;
    let isFirst = true;

    while (idx < itemCount) {
      const tableStartY = isFirst ? 196 : 106;
      const availableAllRows = Math.floor((CONTENT_BOTTOM_LIMIT - tableStartY) / ROW_H);
      const availableWithSummary = Math.floor((CONTENT_BOTTOM_LIMIT - summaryHeight - tableStartY) / ROW_H);
      const remaining = itemCount - idx;

      if (remaining <= availableWithSummary) {
        plans.push({ isFirstPage: isFirst, start: idx, end: itemCount, drawSummary: true });
        idx = itemCount;
      } else {
        const countOnPage = Math.max(1, Math.min(remaining, availableAllRows));
        plans.push({ isFirstPage: isFirst, start: idx, end: idx + countOnPage, drawSummary: false });
        idx += countOnPage;
        isFirst = false;
      }
    }

    if (plans.length > 0 && !plans[plans.length - 1].drawSummary) {
      plans.push({ isFirstPage: false, start: itemCount, end: itemCount, drawSummary: true });
    }
    return plans;
  }

  function assemblePdfDocument(pageStreams) {
    const objects = [];
    const addObject = (bytes) => {
      objects.push(bytes);
      return objects.length;
    };

    const fontRegularId = addObject(asciiBytes("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"));
    const fontBoldId = addObject(asciiBytes("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>"));

    const pageIds = [];
    const pagesObjectIdPlaceholder = addObject([]); // replaced below

    for (const stream of pageStreams) {
      const contentBytes = stream.toUint8Array();
      const header = asciiBytes(`<< /Length ${contentBytes.length} >>\nstream\n`);
      const footer = asciiBytes("\nendstream");
      const combined = new Uint8Array(header.length + contentBytes.length + footer.length);
      combined.set(header, 0);
      combined.set(contentBytes, header.length);
      combined.set(footer, header.length + contentBytes.length);

      const contentId = addObject(combined);
      const pageDict = asciiBytes(
        `<< /Type /Page /Parent ${pagesObjectIdPlaceholder} 0 R /MediaBox [0 0 ${PAGE_WIDTH} ${PAGE_HEIGHT}] ` +
        `/Resources << /Font << /F1 ${fontRegularId} 0 R /F2 ${fontBoldId} 0 R >> >> /Contents ${contentId} 0 R >>`
      );
      pageIds.push(addObject(pageDict));
    }

    objects[pagesObjectIdPlaceholder - 1] = asciiBytes(
      `<< /Type /Pages /Kids [${pageIds.map((id) => `${id} 0 R`).join(" ")}] /Count ${pageIds.length} >>`
    );

    const catalogId = addObject(asciiBytes(`<< /Type /Catalog /Pages ${pagesObjectIdPlaceholder} 0 R >>`));

    // Serialize binary with exact byte offsets for xref
    const parts = [];
    let offset = 0;
    const appendBytes = (arr) => {
      const u8 = arr instanceof Uint8Array ? arr : new Uint8Array(arr);
      parts.push(u8);
      offset += u8.length;
    };

    appendBytes(asciiBytes("%PDF-1.4\n"));
    const offsets = [0];

    for (let i = 0; i < objects.length; i++) {
      offsets.push(offset);
      appendBytes(asciiBytes(`${i + 1} 0 obj\n`));
      appendBytes(objects[i]);
      appendBytes(asciiBytes("\nendobj\n"));
    }

    const xrefStart = offset;
    appendBytes(asciiBytes(`xref\n0 ${objects.length + 1}\n`));
    appendBytes(asciiBytes("0000000000 65535 f \n"));
    for (let i = 1; i <= objects.length; i++) {
      const padded = String(offsets[i]).padStart(10, "0");
      appendBytes(asciiBytes(`${padded} 00000 n \n`));
    }
    appendBytes(asciiBytes(`trailer\n<< /Size ${objects.length + 1} /Root ${catalogId} 0 R >>\nstartxref\n${xrefStart}\n%%EOF`));

    const totalLen = parts.reduce((acc, p) => acc + p.length, 0);
    const pdfBytes = new Uint8Array(totalLen);
    let cursor = 0;
    for (const part of parts) {
      pdfBytes.set(part, cursor);
      cursor += part.length;
    }
    return new Blob([pdfBytes], { type: "application/pdf" });
  }

  function generatePharmacyOrderPdf({ patientName, pharmacyInfo, periodLabel, notes, items }) {
    const now = new Date();
    const todayStr = now.toLocaleDateString("fr-FR");
    const displayPatient = (patientName || "Non renseigné").trim().toUpperCase();
    const displayPeriod = periodLabel || "Commande Hebdomadaire";

    const wrappedNotes = wrapLines(notes || "", TABLE_RIGHT - TABLE_LEFT - 24, 9.2);
    const notesCardH = wrappedNotes.length > 0 ? 28 + wrappedNotes.length * 13 + 8 : 0;
    const summaryBlockH = 42 + (notesCardH > 0 ? notesCardH + 14 : 0) + 92;

    const plans = buildPagePlans(items.length, summaryBlockH);
    const totalPages = plans.length;
    const totalBoxes = items.reduce((sum, item) => sum + item.quantity, 0);

    const streams = plans.map((plan, idx) => {
      const pageNum = idx + 1;
      const s = new PdfPageStream();
      let y = 0;

      if (plan.isFirstPage) {
        // Header Navy + Teal accent bar
        s.fillRect(0, 0, PAGE_WIDTH, 68, 0, 54, 91);
        s.fillRect(0, 68, PAGE_WIDTH, 6, 0, 157, 168);

        s.text("BON DE COMMANDE PHARMACIE", PAGE_WIDTH / 2, 34, 18, 255, 255, 255, { bold: true, align: "center" });
        s.text(`Matériel de Stomathérapie • ${displayPeriod}`, PAGE_WIDTH / 2, 52, 9.5, 196, 238, 242, { align: "center" });

        // Patient Card
        y = 88;
        s.fillRect(TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, 68, 240, 246, 250);
        s.strokeRect(TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, 68, 208, 224, 235, 0.8);

        s.text("PATIENT(E) :", TABLE_LEFT + 14, y + 22, 11, 0, 54, 91, { bold: true });
        s.text(displayPatient, TABLE_LEFT + 95, y + 22, 11, 25, 35, 45, { bold: true, maxWidth: 320 });

        s.text(`Date de la commande : ${todayStr}`, TABLE_LEFT + 14, y + 40, 9.2, 70, 90, 110);
        s.text("Prescription : Ordonnance en cours", TABLE_RIGHT - 14, y + 40, 9.2, 0, 105, 92, { bold: true, align: "right" });

        if (pharmacyInfo && pharmacyInfo.trim()) {
          s.text(`Pharmacie : ${pharmacyInfo.trim()}`, TABLE_LEFT + 14, y + 56, 9, 60, 80, 100, { maxWidth: TABLE_RIGHT - TABLE_LEFT - 28 });
        } else {
          s.text("Système principal : SenSura® Mio Click (Anneau 50 mm) & Accessoires Brava®", TABLE_LEFT + 14, y + 56, 8.8, 0, 130, 140);
        }

        y = 176;
      } else {
        s.fillRect(0, 0, PAGE_WIDTH, 48, 0, 54, 91);
        s.fillRect(0, 48, PAGE_WIDTH, 4, 0, 157, 168);
        s.text("BON DE COMMANDE PHARMACIE (SUITE)", TABLE_LEFT, 29, 13, 255, 255, 255, { bold: true });
        s.text(`${displayPatient} • ${todayStr}`, TABLE_RIGHT, 29, 9, 196, 238, 242, { align: "right" });
        y = 82;
      }

      const hasRows = plan.end > plan.start;
      const drawEmpty = plan.isFirstPage && items.length === 0;

      if (hasRows || drawEmpty) {
        const title = plan.isFirstPage ? `ARTICLES COMMANDÉS (${items.length})` : "ARTICLES COMMANDÉS (SUITE)";
        s.text(title, TABLE_LEFT + 2, y, 11, 0, 54, 91, { bold: true });
        y += 10;

        // Table Header
        s.fillRect(TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, TABLE_HEADER_H, 0, 54, 91);
        s.text("RÉF.", TABLE_LEFT + 8, y + 15, 8.8, 255, 255, 255, { bold: true });
        s.text("DÉSIGNATION & CONDITIONNEMENT", TABLE_LEFT + COL_REF_W + 8, y + 15, 8.8, 255, 255, 255, { bold: true });
        s.text("CODE GTIN / CIP", TABLE_LEFT + COL_REF_W + COL_DESC_W + 8, y + 15, 8.8, 255, 255, 255, { bold: true });
        s.text("QTÉ", TABLE_RIGHT - COL_QTY_W / 2, y + 15, 8.8, 255, 255, 255, { bold: true, align: "center" });
        y += TABLE_HEADER_H;

        if (drawEmpty) {
          s.fillRect(TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, ROW_H, 255, 255, 255);
          s.strokeRect(TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, ROW_H, 215, 230, 240, 0.8);
          s.text("Aucun article sélectionné", TABLE_LEFT + 12, y + 19, 9, 120, 130, 140);
          y += ROW_H;
        } else {
          for (let i = plan.start; i < plan.end; i++) {
            const item = items[i];
            const isEven = (i % 2) === 0;
            if (isEven) {
              s.fillRect(TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, ROW_H, 255, 255, 255);
            } else {
              s.fillRect(TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, ROW_H, 244, 248, 252);
            }
            s.strokeRect(TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, ROW_H, 215, 230, 240, 0.7);

            s.text(item.ref || "---", TABLE_LEFT + 8, y + 18, 9, 0, 54, 91, { bold: true, maxWidth: COL_REF_W - 12 });
            s.text(item.name, TABLE_LEFT + COL_REF_W + 8, y + 13, 9, 25, 35, 45, { bold: true, maxWidth: COL_DESC_W - 16 });
            s.text(item.detail || "", TABLE_LEFT + COL_REF_W + 8, y + 25, 7.8, 0, 128, 138, { maxWidth: COL_DESC_W - 16 });
            s.text(item.gtin || "---", TABLE_LEFT + COL_REF_W + COL_DESC_W + 8, y + 18, 8.4, 85, 105, 125, { maxWidth: COL_GTIN_W - 14 });
            s.text(String(item.quantity), TABLE_RIGHT - COL_QTY_W / 2, y + 18, 10, 0, 54, 91, { bold: true, align: "center" });

            y += ROW_H;
          }
        }
      }

      if (plan.drawSummary) {
        y += 10;
        const totalBoxW = 228;
        s.fillRect(TABLE_RIGHT - totalBoxW, y, totalBoxW, 28, 230, 242, 248);
        s.strokeRect(TABLE_RIGHT - totalBoxW, y, totalBoxW, 28, 190, 220, 235, 0.8);
        s.text("TOTAL BOÎTES / UNITÉS :", TABLE_RIGHT - totalBoxW + 12, y + 18, 9.6, 0, 54, 91, { bold: true });
        s.text(String(totalBoxes), TABLE_RIGHT - 14, y + 18, 11, 0, 54, 91, { bold: true, align: "right" });
        y += 38;

        if (wrappedNotes.length > 0) {
          s.fillRect(TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, notesCardH, 246, 248, 250);
          s.strokeRect(TABLE_LEFT, y, TABLE_RIGHT - TABLE_LEFT, notesCardH, 215, 224, 232, 0.7);
          s.text("CONSIGNES PARTICULIÈRES / LIVRAISON :", TABLE_LEFT + 12, y + 17, 9, 0, 54, 91, { bold: true });
          let ny = y + 31;
          for (const lineText of wrappedNotes) {
            s.text(lineText, TABLE_LEFT + 12, ny, 8.8, 40, 50, 60);
            ny += 13;
          }
          y += notesCardH + 14;
        }

        // Signature Box
        const sigW = 230;
        s.fillRect(TABLE_RIGHT - sigW, y, sigW, 74, 248, 250, 252);
        s.strokeRect(TABLE_RIGHT - sigW, y, sigW, 74, 200, 215, 225, 0.9);
        s.text("Date & Signature / Visa Pharmacie :", TABLE_RIGHT - sigW + 12, y + 18, 8.5, 95, 115, 130);
      }

      // Footer
      s.line(TABLE_LEFT, PAGE_HEIGHT - 36, TABLE_RIGHT, PAGE_HEIGHT - 36, 215, 225, 235, 0.7);
      s.text("Document généré via openScale Santé — Bon de commande pharmacie", TABLE_LEFT, PAGE_HEIGHT - 18, 8, 115, 130, 145);
      s.text(`Page ${pageNum} / ${totalPages}`, TABLE_RIGHT, PAGE_HEIGHT - 18, 8, 115, 130, 145, { bold: true, align: "right" });

      return s;
    });

    return assemblePdfDocument(streams);
  }

  global.StomaPdfGenerator = {
    generatePharmacyOrderPdf
  };
})(window);
