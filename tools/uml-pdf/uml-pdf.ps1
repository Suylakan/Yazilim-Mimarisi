# UML diyagramlarını PDF'e dönüştürür:
#   docs/uml/class-diagram.pdf      (yalnızca class diyagramları, docs/uml/class-diagram.md'den)
#   docs/uml/uml-diyagramlari.pdf   (class + Use-Case + Sequence + ER + veritabanı şeması)
#
# Kullanım (proje kökünden):  powershell -ExecutionPolicy Bypass -File tools/uml-pdf/uml-pdf.ps1
# Gereksinim: Python 3 ve Microsoft Edge veya Google Chrome. Mermaid diyagramları çizilirken
# mermaid kütüphanesi jsdelivr CDN'inden yüklenir (internet bağlantısı gerekir).

# Edge/Chrome konsola zararsız uyarılar yazar; PowerShell 5.1 'Stop' modunda bunları hata sayar.
# Bu yüzden 'Continue' kullanılır ve sonuç aşağıda açıkça doğrulanır.
$ErrorActionPreference = 'Continue'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$work = Join-Path $root 'target\uml-pdf'
$date = (Get-Date).ToString('d MMMM yyyy', [Globalization.CultureInfo]::GetCultureInfo('tr-TR'))

python (Join-Path $PSScriptRoot 'build_pdf_html.py') $root $work $date
if ($LASTEXITCODE -ne 0) { throw 'HTML üretilemedi.' }

$browser = @(
    "${env:ProgramFiles(x86)}\Microsoft\Edge\Application\msedge.exe",
    "$env:ProgramFiles\Microsoft\Edge\Application\msedge.exe",
    "$env:ProgramFiles\Google\Chrome\Application\chrome.exe",
    "${env:ProgramFiles(x86)}\Google\Chrome\Application\chrome.exe"
) | Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1
if (-not $browser) { throw 'Microsoft Edge veya Google Chrome bulunamadı.' }

foreach ($name in 'class-diagram', 'uml-diyagramlari') {
    $html = ([Uri](Join-Path $work "$name.html")).AbsoluteUri
    $pdf = Join-Path $root "docs\uml\$name.pdf"

    # Önce Mermaid diyagramlarının gerçekten çizildiğini doğrula (ör. internet yoksa ham metin basılırdı).
    $dom = & $browser --headless=new --disable-gpu --virtual-time-budget=40000 `
        --run-all-compositor-stages-before-draw --dump-dom $html 2>$null | Out-String
    if ($dom -notmatch 'data-mermaid="ok:\d+"') { throw "$name.html içindeki Mermaid diyagramları çizilemedi." }

    Remove-Item $pdf -ErrorAction SilentlyContinue
    & $browser --headless=new --disable-gpu --no-pdf-header-footer --virtual-time-budget=40000 `
        --run-all-compositor-stages-before-draw "--print-to-pdf=$pdf" $html 2>$null | Out-Null
    if (-not (Test-Path $pdf)) { throw "$pdf üretilemedi." }
    Write-Output ("üretildi: docs/uml/{0}.pdf ({1:N0} KB)" -f $name, ((Get-Item $pdf).Length / 1KB))
}
