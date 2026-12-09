$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (Test-Path signing.properties) { Write-Output 'Signing configuration already exists'; exit 0 }
$javaRoot = $env:JAVA_HOME
if (-not $javaRoot) { throw 'Set JAVA_HOME to a JDK 17 or newer' }
New-Item -ItemType Directory -Force .signing | Out-Null
if (Test-Path .signing/customnotifier.p12) { throw 'Existing key found: restore signing.properties instead of replacing the key' }
$keyPassword = [guid]::NewGuid().ToString('N')
$passwordFile = Join-Path $PSScriptRoot '.signing/password.txt'
[IO.File]::WriteAllText($passwordFile, $keyPassword, [Text.Encoding]::ASCII)
& "$javaRoot/bin/keytool.exe" -genkeypair -keystore .signing/customnotifier.p12 -storetype PKCS12 -alias customnotifier -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=CustomNotifier local release' -storepass:file $passwordFile -keypass:file $passwordFile
if ($LASTEXITCODE -ne 0) { throw 'Key generation failed' }
$properties = "storeFile=.signing/customnotifier.p12`nstorePassword=$keyPassword`nkeyAlias=customnotifier`nkeyPassword=$keyPassword`n"
[IO.File]::WriteAllText((Join-Path $PSScriptRoot 'signing.properties'), $properties, [Text.Encoding]::ASCII)
Write-Output 'Local release key created. Keep .signing and signing.properties private and backed up.'
