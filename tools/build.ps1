param(
    [Parameter(Mandatory = $true)] [string] $BaseJar,
    [Parameter(Mandatory = $true)] [string] $RuntimeLib,
    [Parameter(Mandatory = $true)] [string] $AsmJar,
    [string] $Jdk = "",
    [string] $OutDir = "dist",
    [string] $FromVersion = "1.23.10.13515",
    [string] $ToVersion = "1.23.10.11269",
    [switch] $StripMetaImages
)

$ErrorActionPreference = "Stop"

function Resolve-Tool([string] $Name, [string] $JdkDir) {
    if ($JdkDir) {
        $candidate = Join-Path $JdkDir "bin\$Name.exe"
        if (Test-Path -LiteralPath $candidate) { return $candidate }
    }

    $command = Get-Command $Name -ErrorAction SilentlyContinue
    if ($command) { return $command.Source }

    throw "Cannot find $Name. Pass -Jdk or add it to PATH."
}

function Replace-AsciiBytes([byte[]] $Data, [string] $From, [string] $To) {
    $fromBytes = [Text.Encoding]::ASCII.GetBytes($From)
    $toBytes = [Text.Encoding]::ASCII.GetBytes($To)

    if ($fromBytes.Length -ne $toBytes.Length) {
        throw "Version strings must have the same byte length."
    }

    for ($i = 0; $i -le $Data.Length - $fromBytes.Length; $i++) {
        $match = $true
        for ($j = 0; $j -lt $fromBytes.Length; $j++) {
            if ($Data[$i + $j] -ne $fromBytes[$j]) { $match = $false; break }
        }

        if ($match) {
            [Array]::Copy($toBytes, 0, $Data, $i, $toBytes.Length)
            return $true
        }
    }

    return $false
}

$repo = Split-Path -Parent $PSScriptRoot
$build = Join-Path $repo "build"
$classes = Join-Path $build "classes"
$asmClasses = Join-Path $build "asm"
$baseClasses = Join-Path $build "base"
$patched = Join-Path $build "patched"
$outPath = Join-Path $repo $OutDir
$outJar = Join-Path $outPath "scr-pkj.jar"

foreach ($path in @($build, $classes, $asmClasses, $baseClasses, $patched, $outPath)) {
    New-Item -ItemType Directory -Force -Path $path | Out-Null
}

$javac = Resolve-Tool "javac" $Jdk
$java = Resolve-Tool "java" $Jdk
$jar = Resolve-Tool "jar" $Jdk

if (-not (Test-Path -LiteralPath $BaseJar)) { throw "Base jar not found: $BaseJar" }
if (-not (Test-Path -LiteralPath $RuntimeLib)) { throw "RuntimeLib not found: $RuntimeLib" }
if (-not (Test-Path -LiteralPath $AsmJar)) { throw "AsmJar not found: $AsmJar" }

$baseJar = (Resolve-Path -LiteralPath $BaseJar).Path
$runtimeLib = (Resolve-Path -LiteralPath $RuntimeLib).Path
$asmJar = (Resolve-Path -LiteralPath $AsmJar).Path

Write-Host "Compiling mod sources..."
$sources = Get-ChildItem (Join-Path $repo "src\main\java") -Recurse -File -Filter "*.java" | ForEach-Object { $_.FullName }
$classpath = "$baseJar;$runtimeLib\*"
& $javac -encoding UTF-8 -proc:none -cp $classpath -d $classes $sources
if ($LASTEXITCODE -ne 0) { throw "javac failed." }

Write-Host "Compiling ASM patchers..."
$asmSources = Get-ChildItem (Join-Path $repo "tools\asm-src") -File -Filter "*.java" | ForEach-Object { $_.FullName }
& $javac -encoding UTF-8 -proc:none -cp "$asmJar;$baseJar;$runtimeLib\*" -d $asmClasses $asmSources
if ($LASTEXITCODE -ne 0) { throw "ASM javac failed." }

Write-Host "Extracting base classes for bytecode/version patches..."
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::OpenRead($baseJar)
try {
    foreach ($name in @(
        "org/fogofwarlabs/sc4j/scr/client/GameClientState.class",
        "org/fogofwarlabs/sc4j/scr/client/ui/command/ButtonConditionEvaluator.class",
        "org/fogofwarlabs/sc4j/scr/ScrMod.class"
    )) {
        $entry = $zip.Entries | Where-Object { $_.FullName -eq $name }
        if (-not $entry) { throw "Base jar is missing $name" }
        $target = Join-Path $baseClasses ($name -replace "/", "\")
        New-Item -ItemType Directory -Force -Path (Split-Path $target) | Out-Null
        [IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $target, $true)
    }
} finally {
    $zip.Dispose()
}

Write-Host "Applying wheel-zoom and structure-menu ASM patches..."
$gameState = Join-Path $baseClasses "org\fogofwarlabs\sc4j\scr\client\GameClientState.class"
$condition = Join-Path $baseClasses "org\fogofwarlabs\sc4j\scr\client\ui\command\ButtonConditionEvaluator.class"
$gameStateOut = Join-Path $patched "org\fogofwarlabs\sc4j\scr\client\GameClientState.class"
$conditionOut = Join-Path $patched "org\fogofwarlabs\sc4j\scr\client\ui\command\ButtonConditionEvaluator.class"
New-Item -ItemType Directory -Force -Path (Split-Path $gameStateOut), (Split-Path $conditionOut) | Out-Null

& $java -cp "$asmJar;$asmClasses" PatchWheelZoom $gameState $gameStateOut
if ($LASTEXITCODE -ne 0) { throw "PatchWheelZoom failed." }
& $java -cp "$asmJar;$asmClasses" PatchStructureMenu $condition $conditionOut
if ($LASTEXITCODE -ne 0) { throw "PatchStructureMenu failed." }

Write-Host "Patching game version constant..."
$scrModIn = Join-Path $baseClasses "org\fogofwarlabs\sc4j\scr\ScrMod.class"
$scrModOut = Join-Path $patched "org\fogofwarlabs\sc4j\scr\ScrMod.class"
New-Item -ItemType Directory -Force -Path (Split-Path $scrModOut) | Out-Null
[byte[]] $scrModBytes = [IO.File]::ReadAllBytes($scrModIn)
if (-not (Replace-AsciiBytes $scrModBytes $FromVersion $ToVersion)) {
    throw "Version strings '$FromVersion' not found in ScrMod.class. Use -FromVersion matching your base jar."
}
[IO.File]::WriteAllBytes($scrModOut, $scrModBytes)

Write-Host "Assembling jar..."
Copy-Item -LiteralPath $baseJar -Destination $outJar -Force
Copy-Item -Path (Join-Path $patched "*") -Destination $classes -Recurse -Force
Copy-Item -Path (Join-Path $repo "src\main\resources\*") -Destination $classes -Recurse -Force
Copy-Item -LiteralPath (Join-Path $repo "meta\sc4j-mod.json") -Destination (Join-Path $classes "sc4j-mod.json") -Force

Push-Location $classes
try {
    & $jar --update --file $outJar .
    if ($LASTEXITCODE -ne 0) { throw "jar update failed." }
} finally {
    Pop-Location
}

if ($StripMetaImages) {
    $zip = [IO.Compression.ZipFile]::Open($outJar, [IO.Compression.ZipArchiveMode]::Update)
    try {
        foreach ($name in @("meta/banner.png", "meta/icon.png")) {
            $entry = $zip.GetEntry($name)
            if ($entry) { $entry.Delete() }
        }
    } finally {
        $zip.Dispose()
    }
}

$hash = (Get-FileHash -LiteralPath $outJar -Algorithm SHA256).Hash
"$hash  scr-pkj.jar" | Set-Content -LiteralPath (Join-Path $outPath "SHA256SUMS.txt") -Encoding ASCII
Write-Host "Built $outJar"
Write-Host "SHA-256 $hash"
