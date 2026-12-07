$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$tools = Join-Path $env:USERPROFILE '.recall-tools'
if (!$env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $tools 'sdk' }
if (!$env:JAVA_HOME) {
    $localJdk = Get-ChildItem "$tools\jdk17" -Directory -ErrorAction SilentlyContinue | Where-Object { Test-Path (Join-Path $_.FullName 'bin\jlink.exe') } | Select-Object -First 1
    if ($localJdk) { $env:JAVA_HOME = $localJdk.FullName }
    else { $env:JAVA_HOME = Split-Path (Split-Path (Get-Command javac).Source) }
}
$gradle = Join-Path $tools 'gradle-8.7\bin\gradle.bat'
if (!(Test-Path $gradle)) { $gradle = (Get-Command gradle).Source }
$private = Join-Path $env:USERPROFILE '.recall-signing'
New-Item -ItemType Directory -Force $private | Out-Null
$secret = Join-Path $private 'pass.dpapi'
$env:RECALL_KEYSTORE = Join-Path $private 'personal.p12'
if (!(Test-Path $secret)) {
    if (Test-Path $env:RECALL_KEYSTORE) { throw 'Restore the DPAPI password file before building.' }
    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    $rng.Dispose()
    ConvertTo-SecureString ([Convert]::ToBase64String($bytes)) -AsPlainText -Force | ConvertFrom-SecureString | Set-Content $secret
}
$secure = Get-Content $secret | ConvertTo-SecureString
$env:RECALL_SIGN_PASSWORD = [Net.NetworkCredential]::new('', $secure).Password
try {
    if (!(Test-Path $env:RECALL_KEYSTORE)) {
        & "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -storetype PKCS12 -keystore $env:RECALL_KEYSTORE -storepass:env RECALL_SIGN_PASSWORD -keypass:env RECALL_SIGN_PASSWORD -alias recall -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Recall Personal'
        if ($LASTEXITCODE) { throw 'Key generation failed' }
    }
    & $gradle --console=plain :app:testReleaseUnitTest :app:assembleRelease
    if ($LASTEXITCODE) { throw 'Gradle build failed' }
    $apk = Join-Path $PSScriptRoot 'app\build\outputs\apk\release\app-release.apk'
    & "$env:ANDROID_HOME\build-tools\35.0.0\apksigner.bat" verify --verbose --print-certs $apk
    if ($LASTEXITCODE) { throw 'Signature verification failed' }
    Copy-Item $apk (Join-Path $PSScriptRoot 'Recall.apk') -Force
} finally { Remove-Item Env:RECALL_SIGN_PASSWORD }

