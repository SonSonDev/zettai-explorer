<#
Builds the signed release APK for a version and publishes it as a GitHub release.

  .\release.ps1 -Version 1.1             check + build only (the tag is removed again, nothing is pushed)
  .\release.ps1 -Version 1.1 -Publish    tag v1.1, build, push master and the tag, create the GitHub release

The app version comes from the Git tag (see docs/DECISIONS.md), so the tag is created before the build.
Needs: keystore.properties (signing key), gh logged in (gh auth login), a clean tracked tree on master.
#>
param(
    [Parameter(Mandatory = $true)][string]$Version,
    [switch]$Publish
)

$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$tag = "v$Version"

function Fail($message) { Write-Host "ERROR: $message" -ForegroundColor Red; exit 1 }
function Step($message) { Write-Host "==> $message" -ForegroundColor Cyan }

# The PATH of an already open terminal does not know a tool installed since (gh).
$env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' + [Environment]::GetEnvironmentVariable('Path', 'User')

Step "Checks"
if ($Version -notmatch '^\d+\.\d+(\.\d+)?$') { Fail "Version must look like 1.2 or 1.2.3 (got '$Version')." }
if (-not (Test-Path 'keystore.properties')) { Fail "keystore.properties is missing: the APK would be signed with the debug key." }
if (-not (Get-Command gh -ErrorAction SilentlyContinue)) { Fail "gh is not installed (winget install GitHub.cli)." }
gh auth status *> $null
if ($LASTEXITCODE -ne 0) { Fail "gh is not logged in (gh auth login)." }
if ((git rev-parse --abbrev-ref HEAD) -ne 'master') { Fail "Releases are made from master." }
if (git status --porcelain --untracked-files=no) { Fail "Uncommitted changes in tracked files: commit them first." }
if (git tag --list $tag) { Fail "Tag $tag already exists." }
git fetch origin --quiet
if ((git rev-list --count 'HEAD..origin/master') -ne '0') { Fail "origin/master has commits that are not here: pull first." }

# No tag yet (first release): git describe fails on stderr, which must not stop the script.
$ErrorActionPreference = 'Continue'
$previousTag = git describe --tags --abbrev=0 --match 'v*' 2>$null
$ErrorActionPreference = 'Stop'
$logRange = if ($previousTag) { "$previousTag..HEAD" } else { 'HEAD' }
$notes = (git log $logRange --pretty=format:'- %s') -join "`n"
if (-not $notes) { Fail "No commit since ${previousTag}: nothing to release." }

$created = $false
try {
    Step "Tag $tag (local) and build"
    git tag $tag
    $created = $true
    & .\gradlew.bat assembleRelease
    if ($LASTEXITCODE -ne 0) { Fail "Build failed." }

    $outDir = 'app\build\outputs\apk\release'
    $meta = Get-Content "$outDir\output-metadata.json" -Raw | ConvertFrom-Json
    $built = $meta.elements[0].versionName
    if ($built -ne $Version) { Fail "The APK says version '$built', expected '$Version'." }

    $apk = "$outDir\zettai-explorer-$Version.apk"
    Copy-Item "$outDir\app-release.apk" $apk -Force

    $apksigner = Get-ChildItem "$env:LOCALAPPDATA\Android\Sdk\build-tools\*\apksigner.bat" -ErrorAction SilentlyContinue |
        Sort-Object FullName | Select-Object -Last 1
    if ($apksigner) {
        # apksigner writes a Java warning on stderr: not an error here.
        $ErrorActionPreference = 'Continue'
        $certs = & $apksigner.FullName verify --print-certs $apk 2>&1 | Out-String
        $ErrorActionPreference = 'Stop'
        if ($certs -notmatch "certificate SHA-256") { Fail "apksigner does not verify the APK: $certs" }
        if ($certs -match "Android Debug") { Fail "The APK is signed with the debug key." }
        Write-Host "Signature checked (not the debug key)."
    } else {
        Write-Host "apksigner not found: signature not checked." -ForegroundColor Yellow
    }

    $sizeMb = [math]::Round((Get-Item $apk).Length / 1MB, 1)
    Write-Host "Ready: $apk ($sizeMb MB, version $built, versionCode $($meta.elements[0].versionCode))"
    Write-Host "Notes:`n$notes"

    if (-not $Publish) {
        Write-Host "Check only: nothing pushed. Run again with -Publish to release." -ForegroundColor Yellow
        return
    }

    Step "Push and create the GitHub release"
    git push origin master $tag
    if ($LASTEXITCODE -ne 0) { Fail "git push failed." }
    $created = $false # the tag is on the remote now: keep it whatever happens next
    $notesFile = New-TemporaryFile
    Set-Content -Path $notesFile -Value $notes -Encoding utf8
    gh release create $tag $apk --title $tag --notes-file $notesFile
    Remove-Item $notesFile -ErrorAction SilentlyContinue
    if ($LASTEXITCODE -ne 0) { Fail "gh release create failed (the tag $tag is pushed: create the release on GitHub or retry gh)." }
}
finally {
    # Local tag left over from a check or a failure: remove it so that the next run starts clean.
    if ($created) { git tag -d $tag *> $null }
}
