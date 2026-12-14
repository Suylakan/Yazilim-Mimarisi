"""docs/uml/class-diagram.md ve PNG diyagramlardan yazdırmaya uygun HTML sayfaları üretir.

Kullanım: python build_pdf_html.py <proje_kökü> <çıktı_klasörü> <tarih_metni>
(Normalde doğrudan değil, tools/uml-pdf/uml-pdf.ps1 üzerinden çalıştırılır.)
Üretilen: class-diagram.html (yalnızca class diyagramları), uml-diyagramlari.html (tüm UML).
"""
import html
import json
import pathlib
import re
import sys

root = pathlib.Path(sys.argv[1]).resolve()
out = pathlib.Path(sys.argv[2]).resolve()
out.mkdir(parents=True, exist_ok=True)
date_text = sys.argv[3]
uml = root / "docs" / "uml"
md = (uml / "class-diagram.md").read_text(encoding="utf-8")


def inline(text: str) -> str:
    text = html.escape(text, quote=False)
    text = re.sub(r"`([^`]+)`", r"<code>\1</code>", text)
    text = re.sub(r"\*\*([^*]+)\*\*", r"<strong>\1</strong>", text)
    text = re.sub(r"\[([^\]]+)\]\(([^)]+)\)", r"\1", text)
    return text


def md_to_html(source: str) -> str:
    lines = source.splitlines()
    parts, para, i = [], [], 0

    def flush():
        if para:
            parts.append("<p>" + inline(" ".join(para)) + "</p>")
            para.clear()

    while i < len(lines):
        line = lines[i]
        if line.startswith("```mermaid"):
            flush()
            block = []
            i += 1
            while not lines[i].startswith("```"):
                block.append(lines[i])
                i += 1
            parts.append('<div class="diagram"><pre class="mermaid">' + html.escape("\n".join(block)) + "</pre></div>")
        elif line.startswith("# "):
            flush(); parts.append("<h1>" + inline(line[2:]) + "</h1>")
        elif line.startswith("## "):
            flush(); parts.append('<h2>' + inline(line[3:]) + "</h2>")
        elif line.strip() == "---":
            flush()
        elif line.startswith("|"):
            flush()
            rows = []
            while i < len(lines) and lines[i].startswith("|"):
                rows.append([c.strip() for c in lines[i].strip().strip("|").split("|")])
                i += 1
            i -= 1
            head, body = rows[0], [r for r in rows[2:]]
            t = "<table><thead><tr>" + "".join(f"<th>{inline(c)}</th>" for c in head) + "</tr></thead><tbody>"
            t += "".join("<tr>" + "".join(f"<td>{inline(c)}</td>" for c in r) + "</tr>" for r in body)
            parts.append(t + "</tbody></table>")
        elif line.startswith("- "):
            flush()
            items = []
            while i < len(lines) and lines[i].startswith("- "):
                items.append(lines[i][2:])
                i += 1
            i -= 1
            parts.append("<ul>" + "".join(f"<li>{inline(x)}</li>" for x in items) + "</ul>")
        elif line.startswith("> "):
            flush()
            quote = []
            while i < len(lines) and lines[i].startswith(">"):
                quote.append(lines[i].lstrip("> ").rstrip())
                i += 1
            i -= 1
            parts.append('<p class="note">' + inline(" ".join(quote)) + "</p>")
        elif line.strip() == "":
            flush()
        else:
            para.append(line.strip())
        i += 1
    flush()
    return "\n".join(parts)


CSS = """
@page { size: A4 landscape; margin: 11mm 13mm; }
* { box-sizing: border-box; }
body { font-family: "Segoe UI", Arial, sans-serif; color: #0f172a; font-size: 10.5pt; margin: 0; }
h1 { font-size: 20pt; margin: 0 0 6px 0; color: #1e1b4b; }
h2 { font-size: 15pt; color: #312e81; margin: 0 0 6px 0; padding-bottom: 4px;
     border-bottom: 2px solid #c7d2fe; page-break-before: always; break-before: page; }
p { margin: 4px 0 6px 0; line-height: 1.45; }
p.note { color: #475569; font-style: italic; }
code { font-family: Consolas, monospace; font-size: 9.5pt; background: #eef2ff; color: #3730a3;
       padding: 0 3px; border-radius: 3px; }
table { border-collapse: collapse; width: 100%; margin: 8px 0; font-size: 9.5pt; page-break-inside: avoid; }
th { background: #eef2ff; color: #312e81; text-align: left; }
th, td { border: 1px solid #cbd5e1; padding: 4px 7px; vertical-align: top; }
ul { margin: 4px 0 6px 18px; padding: 0; }
.diagram { text-align: center; margin: 6px 0; page-break-inside: avoid; break-inside: avoid; }
.diagram svg { max-width: 100% !important; max-height: 150mm; height: auto; }
.cover { height: 182mm; display: flex; flex-direction: column; justify-content: center;
         background: linear-gradient(135deg, #1e1b4b, #4338ca 60%, #7c3aed); color: white;
         border-radius: 10px; padding: 0 22mm; -webkit-print-color-adjust: exact; print-color-adjust: exact; }
.cover h1 { color: white; font-size: 30pt; margin-bottom: 4mm; }
.cover .sub { font-size: 14pt; color: #e0e7ff; margin-bottom: 12mm; }
.cover table { width: auto; font-size: 11pt; }
.cover td { border: none; color: white; padding: 2px 14px 2px 0; }
.cover td:first-child { color: #c7d2fe; }
.image-page { text-align: center; }
.image-page img { max-width: 100%; max-height: 165mm; object-fit: contain; }
.caption { color: #475569; font-size: 10pt; margin-top: 4px; }
"""

SCRIPT = """
<script type="module">
import mermaid from 'https://cdn.jsdelivr.net/npm/mermaid@11.4.1/dist/mermaid.esm.min.mjs';
mermaid.initialize({ startOnLoad: false, securityLevel: 'loose', theme: 'neutral',
                     flowchart: { useMaxWidth: true }, class: { useMaxWidth: true } });
// Diyagramlar aynı sınıf adlarını paylaştığı için (ör. AbstractDao) aynı anda çizilirse Mermaid
// düğümleri karıştırır; her biri benzersiz kimlikle ve sırayla çizilir.
const blocks = [...document.querySelectorAll('pre.mermaid')];
let ok = 0;
try {
  for (let i = 0; i < blocks.length; i++) {
    const { svg } = await mermaid.render('uml-diagram-' + i, blocks[i].textContent);
    const holder = document.createElement('div');
    holder.innerHTML = svg;
    blocks[i].replaceWith(holder);
    ok++;
  }
  document.body.dataset.mermaid = 'ok:' + ok;
} catch (e) {
  document.body.dataset.mermaid = 'error:' + ok + ':' + e.message;
}
</script>
"""

TEAM = [("Harun Berke Öztürk", "@Suylakan"), ("Enes Karaküp", "@AgileFaith07"),
        ("Muhammed İsmail Darı", "@muhammed-ismail-dari")]


def cover(title: str, subtitle: str) -> str:
    team = "<br>".join(f"{n} ({g})" for n, g in TEAM)
    return f"""<div class="cover">
  <h1>{title}</h1>
  <div class="sub">{subtitle}</div>
  <table>
    <tr><td>Proje</td><td>PRJ-2 Yurt Yönetim Sistemi</td></tr>
    <tr><td>Ders</td><td>Yazılım Mimarisi ve Tasarımı — Kırklareli Üniversitesi</td></tr>
    <tr><td>Ekip</td><td>{team}</td></tr>
    <tr><td>Tarih</td><td>{date_text}</td></tr>
    <tr><td>Depo</td><td>github.com/Suylakan/Yazilim-Mimarisi</td></tr>
  </table>
</div>"""


def page(title: str, body: str) -> str:
    return f"""<!DOCTYPE html><html lang="tr"><head><meta charset="utf-8"><title>{title}</title>
<style>{CSS}</style></head><body data-mermaid="pending">{body}{SCRIPT}</body></html>"""


class_body = md_to_html(md)
# Markdown'daki ana başlık kapakta zaten var; ilk h1'i kaldır.
class_body = re.sub(r"<h1>.*?</h1>", "", class_body, count=1)

(out / "class-diagram.html").write_text(
    page("Class Diyagramı — Yurt Yönetim Sistemi",
         cover("Class Diyagramı", "Abstract sınıflar ve tasarım desenleri — koddaki gerçek sınıf ve üye adlarıyla")
         + "<h2>Okuma kılavuzu</h2>" + class_body),
    encoding="utf-8")

images = [
    ("Use-Case Diyagramı", "use-case.png", "Öğrenci ve personel rollerinin gerçekleştirebildiği işlemler (Enes Karaküp)."),
    ("Sequence Diyagramı — Personelin izin talebini onaylaması", "sequence-diagram.png",
     "Controller → LeaveRequestService → LeaveRequest/State → LeaveRequestDao → Observer'lar (Muhammed İsmail Darı)."),
    ("ER Diyagramı (Kavramsal)", "er-diagram.png", "Varlıklar ve ilişkiler (Enes Karaküp)."),
    ("Veritabanı Şeması (İlişkisel)", "database-schema.png",
     "Tablolar, birincil ve yabancı anahtarlar (Enes Karaküp)."),
]
image_html = "".join(
    f'<h2>{t}</h2><div class="image-page"><img src="{(uml / f).as_uri()}"><div class="caption">{c}</div></div>'
    for t, f, c in images if (uml / f).exists())

(out / "uml-diyagramlari.html").write_text(
    page("UML Diyagramları — Yurt Yönetim Sistemi",
         cover("UML Diyagramları", "Class, Use-Case, Sequence, ER ve veritabanı şeması diyagramları")
         + "<h2>İçindekiler</h2><ol>"
         + "<li>Class diyagramları (genel bakış ve 6 tasarım deseni)</li>"
         + "".join(f"<li>{t}</li>" for t, f, c in images if (uml / f).exists()) + "</ol>"
         + class_body.replace("<h2>", "<h2>Class — ", ) + image_html),
    encoding="utf-8")
print("html hazır:", json.dumps([p.name for p in out.glob("*.html")], ensure_ascii=False))
