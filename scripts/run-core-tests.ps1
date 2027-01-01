#!/usr/bin/env pwsh
# Compile and run the Forge-free core tests without building Minecraft.
# Usage: ./scripts/run-core-tests.ps1 [-JunitJar <path>] [-GsonJar <path>]
param(
    [string]$JunitJar = $env:STEVE_JUNIT_JAR,
    [string]$GsonJar = $env:STEVE_GSON_JAR
)

$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent $PSScriptRoot
$junitVersion = '1.11.4'
$gsonVersion = '2.10.1'
$libDir = Join-Path ([System.IO.Path]::GetTempPath()) 'steve-core-test-libs'
$outDir = Join-Path ([System.IO.Path]::GetTempPath()) 'steve-core-test-classes'
New-Item -ItemType Directory -Force -Path $libDir, $outDir | Out-Null

function Get-TestJar([string]$path, [string]$url, [string]$fallbackPath) {
    if ($path -and (Test-Path $path)) {
        Copy-Item $path $fallbackPath -Force
        return
    }
    if (Test-Path $fallbackPath) { return }

    Write-Host "Downloading $(Split-Path $fallbackPath -Leaf) ..."
    $curl = Get-Command curl.exe -ErrorAction SilentlyContinue
    if ($curl) {
        & $curl.Source -fsSL -o $fallbackPath $url
        if ($LASTEXITCODE -ne 0) { Remove-Item $fallbackPath -ErrorAction SilentlyContinue }
    }
    if (-not (Test-Path $fallbackPath)) {
        Invoke-WebRequest -Uri $url -OutFile $fallbackPath -UseBasicParsing
    }
}

$junitPath = Join-Path $libDir "junit-platform-console-standalone-$junitVersion.jar"
$gsonPath = Join-Path $libDir "gson-$gsonVersion.jar"
Get-TestJar $JunitJar "https://repo.maven.apache.org/maven2/org/junit/platform/junit-platform-console-standalone/$junitVersion/junit-platform-console-standalone-$junitVersion.jar" $junitPath
Get-TestJar $GsonJar "https://repo.maven.apache.org/maven2/com/google/code/gson/gson/$gsonVersion/gson-$gsonVersion.jar" $gsonPath

$coreDir = Join-Path $repoRoot 'src/core/java'
$testDir = Join-Path $repoRoot 'src/test/java'
$sources = @()
$sources += Get-ChildItem $coreDir -Recurse -Filter *.java | ForEach-Object FullName
if (Test-Path $testDir) {
    $sources += Get-ChildItem $testDir -Recurse -Filter *.java | ForEach-Object FullName
}
if ($sources.Count -eq 0) { throw 'No core or test sources found.' }

Remove-Item (Join-Path $outDir '*') -Recurse -Force -ErrorAction SilentlyContinue
$classPath = "$junitPath;$gsonPath"

Write-Host "Compiling $($sources.Count) source files with javac --release 17 ..."
& javac --release 17 -encoding UTF-8 -cp $classPath -d $outDir $sources
if ($LASTEXITCODE -ne 0) { throw "javac failed with exit code $LASTEXITCODE" }

& java -jar $junitPath execute --class-path "$outDir;$gsonPath" --scan-class-path $outDir --fail-if-no-tests --details=summary
if ($LASTEXITCODE -ne 0) { throw "Core tests failed with exit code $LASTEXITCODE" }
