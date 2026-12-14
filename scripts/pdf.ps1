<#
.SYNOPSIS
    Converts an HTML document to PDF in one step: finds Java, builds the converter if needed,
    converts the document into output\, and opens the PDF.

.DESCRIPTION
    Run it through pdf.cmd in the project folder:

        .\pdf kvb_retail_honour_end_page          (a file in templates\, .html optional)
        .\pdf templates\invoice.html              (or any path to an HTML file)
        .\pdf invoice -NoOpen                     (don't open the PDF afterwards)
        .\pdf invoice -NoOpen -Inspect            (also print pages, fonts and image counts)
        .\pdf invoice -NoOpen -Text               (same, plus the text of each page)
        .\pdf invoice -Watch                      (convert again on every save of the HTML or assets\)
        .\pdf -All                                (convert every document in templates\, open none)
        .\pdf                                     (show usage and the documents in templates\)
#>
param(
    [Parameter(Position = 0)]
    [string]$Document,
    [switch]$All,
    [switch]$Watch,
    [switch]$NoOpen,
    [switch]$Inspect,
    [switch]$Text,
    [switch]$Help
)

# This script must also run on Windows PowerShell 5.1, so it avoids PowerShell 7-only syntax.
$repo = Split-Path -Parent $PSScriptRoot
$templates = Join-Path $repo 'templates'
$outputDir = Join-Path $repo 'output'
$jar = Join-Path $repo 'target\pdf-generator.jar'
$minJavaVersion = 21

function Show-Usage {
    Write-Host 'Usage: .\pdf <document> [-Watch] [-NoOpen] [-Inspect] [-Text]'
    Write-Host '       .\pdf -All [-Inspect] [-Text]'
    Write-Host ''
    Write-Host '  <document>  name of a file in templates\ (with or without .html), or a path to an HTML file'
    Write-Host '  -All        convert every document in templates\ and keep going past failures; opens no PDF'
    Write-Host '  -Watch      keep running and convert again whenever the HTML or a file under assets\ changes; Ctrl+C stops'
    Write-Host '  -NoOpen     do not open the PDF after creating it'
    Write-Host '  -Inspect    print one line per page with its fonts and image count'
    Write-Host '  -Text       like -Inspect, and also print the text of each page'
    Write-Host ''
    Write-Host 'Documents in templates\:'
    Get-ChildItem -Path $templates -Filter *.html | ForEach-Object { Write-Host "  $($_.BaseName)" }
}

function Stop-WithError([string]$message) {
    Write-Host "ERROR: $message" -ForegroundColor Red
    exit 1
}

# Returns the major Java version of a JDK folder (e.g. 25), or 0 if it can't be read.
function Get-JavaMajorVersion([string]$javaHome) {
    $releaseFile = Join-Path $javaHome 'release'
    if (-not (Test-Path -LiteralPath $releaseFile)) { return 0 }
    $line = Select-String -LiteralPath $releaseFile -Pattern '^JAVA_VERSION="([^"]+)"' | Select-Object -First 1
    if (-not $line) { return 0 }
    $parts = $line.Matches[0].Groups[1].Value.Split('.')
    if ($parts[0] -eq '1') { return [int]$parts[1] }   # old style: 1.8.0 means Java 8
    return [int]$parts[0]
}

# Finds a JDK even when this terminal was opened before Java was installed (stale PATH).
function Find-JavaHome {
    $candidates = @(
        $env:JAVA_HOME,
        [Environment]::GetEnvironmentVariable('JAVA_HOME', 'User'),
        [Environment]::GetEnvironmentVariable('JAVA_HOME', 'Machine')
    )
    $javaOnPath = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($javaOnPath) { $candidates += Split-Path -Parent (Split-Path -Parent $javaOnPath.Source) }
    $candidates += Get-ChildItem -Directory -Filter 'jdk*' -ErrorAction SilentlyContinue -Path @(
        'C:\Program Files\Eclipse Adoptium', 'C:\Program Files\Java', 'C:\Program Files\Microsoft'
    ) | ForEach-Object { $_.FullName }

    foreach ($candidate in $candidates) {
        if (-not $candidate) { continue }
        $javaHome = $candidate.TrimEnd('\')
        if ((Test-Path -LiteralPath (Join-Path $javaHome 'bin\java.exe')) -and
            ((Get-JavaMajorVersion $javaHome) -ge $minJavaVersion)) {
            return $javaHome
        }
    }
    return $null
}

# The jar must be rebuilt when it is missing or older than the Java code or pom.xml.
function Test-BuildNeeded {
    if (-not (Test-Path -LiteralPath $jar)) { return $true }
    $jarTime = (Get-Item -LiteralPath $jar).LastWriteTimeUtc
    $inputs = @(Get-Item -LiteralPath (Join-Path $repo 'pom.xml')) +
              @(Get-ChildItem -LiteralPath (Join-Path $repo 'src\main') -Recurse -File)
    return [bool]($inputs | Where-Object { $_.LastWriteTimeUtc -gt $jarTime } | Select-Object -First 1)
}

# A PDF viewer such as Adobe Reader keeps the file locked, so it can't be overwritten.
function Test-FileLocked([string]$path) {
    if (-not (Test-Path -LiteralPath $path)) { return $false }
    try {
        $stream = [IO.File]::Open($path, 'Open', 'ReadWrite', 'None')
        $stream.Close()
        return $false
    } catch {
        return $true
    }
}

# Where the PDF of an HTML file goes: output\<name>.pdf.
function Get-PdfPath([string]$htmlPath) {
    return Join-Path $outputDir ([IO.Path]::GetFileNameWithoutExtension($htmlPath) + '.pdf')
}

# --- 1. Work out which HTML files to convert --------------------------------------------------
if ($Help -or $Document -in @('--help', '/?')) { Show-Usage; exit 0 }
if ($All -and $Document) {
    Write-Host 'ERROR: Give either a document or -All, not both.' -ForegroundColor Red
    Write-Host ''
    Show-Usage
    exit 2
}
if ($Watch -and $All) {
    Write-Host 'ERROR: -Watch works with one document, not with -All.' -ForegroundColor Red
    Write-Host ''
    Show-Usage
    exit 2
}
if (-not $Document -and -not $All) { Show-Usage; exit 2 }

if ($All) {
    $htmlFiles = @(Get-ChildItem -LiteralPath $templates -Filter *.html -File | Sort-Object Name |
                   ForEach-Object { $_.FullName })
    if ($htmlFiles.Count -eq 0) { Stop-WithError "There are no .html files in $templates." }
} else {
    $html = $null
    foreach ($candidate in @($Document, (Join-Path $templates $Document), (Join-Path $templates "$Document.html"))) {
        if (Test-Path -LiteralPath $candidate -PathType Leaf) {
            $html = (Resolve-Path -LiteralPath $candidate).Path
            break
        }
    }
    if (-not $html) {
        Write-Host "ERROR: Can't find '$Document' (looked in the current folder and in templates\)." -ForegroundColor Red
        Write-Host ''
        Show-Usage
        exit 1
    }
    $htmlFiles = @($html)
}

# With -All, a locked PDF skips that document only; a single document stops here.
$failed = @()
$toConvert = @()
foreach ($htmlFile in $htmlFiles) {
    $pdf = Get-PdfPath $htmlFile
    if (-not (Test-FileLocked $pdf)) {
        $toConvert += $htmlFile
    } elseif ($All) {
        Write-Host "ERROR: $pdf is open in another program. Skipping it." -ForegroundColor Red
        $failed += $htmlFile
    } else {
        Stop-WithError "$pdf is open in another program. Close it and run the command again."
    }
}

# --- 2. Find Java ------------------------------------------------------------------------------
$javaHome = Find-JavaHome
if (-not $javaHome) {
    Stop-WithError "Java $minJavaVersion or newer was not found. Install it with: winget install EclipseAdoptium.Temurin.25.JDK"
}
$env:JAVA_HOME = $javaHome
$env:Path = (Join-Path $javaHome 'bin') + ';' + $env:Path
$java = Join-Path $javaHome 'bin\java.exe'

# --- 3. Build the converter if needed ----------------------------------------------------------
if (Test-BuildNeeded) {
    Write-Host 'Building the converter (first run, or the Java code changed)...'
    Push-Location $repo
    try {
        & (Join-Path $repo 'mvnw.cmd') -q -B -ntp package -DskipTests
        $buildExit = $LASTEXITCODE
    } finally {
        Pop-Location
    }
    if ($buildExit -ne 0) { Stop-WithError 'Build failed. See the messages above.' }
}

# --- 4. Convert, and inspect each PDF when asked -----------------------------------------------
# Reading a PDF makes iText call sun.misc.Unsafe::invokeCleaner, which Java 24+ reports with a
# harmless WARNING block. The flag exists from Java 23 on and silences it; older Java rejects it.
$javaOptions = @()
if ((Get-JavaMajorVersion $javaHome) -ge 24) { $javaOptions = @('--sun-misc-unsafe-memory-access=allow') }

foreach ($htmlFile in $toConvert) {
    $pdf = Get-PdfPath $htmlFile
    Write-Host "Converting $htmlFile"
    & $java -jar $jar $htmlFile $pdf
    $exitCode = $LASTEXITCODE
    if ($exitCode -eq 0 -and ($Inspect -or $Text)) {
        $inspectArgs = $javaOptions + @('-jar', $jar, '--inspect', $pdf)
        if ($Text) { $inspectArgs += '--text' }
        & $java @inspectArgs
        $exitCode = $LASTEXITCODE
    }
    if ($exitCode -ne 0) {
        if (-not $All) { exit $exitCode }
        $failed += $htmlFile
    }
}

# --- 5. Report (-All) or open the PDF ----------------------------------------------------------
if ($All) {
    $converted = $htmlFiles.Count - $failed.Count
    Write-Host ''
    Write-Host "Converted $converted of $($htmlFiles.Count) documents into $outputDir"
    if ($failed.Count -gt 0) {
        Write-Host 'Failed:' -ForegroundColor Red
        $failed | ForEach-Object { Write-Host "  $([IO.Path]::GetFileNameWithoutExtension($_))" -ForegroundColor Red }
        exit 1
    }
    exit 0
}
if (-not $NoOpen) { Invoke-Item -LiteralPath (Get-PdfPath $htmlFiles[0]) }

# --- 6. -Watch: keep converting on every change until Ctrl+C ----------------------------------
# The PDF is already up to date, so Java only converts again when a file changes. A failed
# conversion is printed and watching goes on.
if ($Watch) {
    $watchArgs = @()
    if ($Inspect -or $Text) { $watchArgs += $javaOptions }
    $watchArgs += @('-jar', $jar, '--watch', $htmlFiles[0], (Get-PdfPath $htmlFiles[0]))
    if ($Text) { $watchArgs += '--text' } elseif ($Inspect) { $watchArgs += '--inspect' }
    & $java @watchArgs
    exit $LASTEXITCODE
}
exit 0
