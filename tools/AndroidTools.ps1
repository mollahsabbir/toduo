$ErrorActionPreference = 'Stop'
function Assert-Command([string]$Label) { if ($LASTEXITCODE -ne 0) { throw "$Label failed ($LASTEXITCODE)" } }
function Resolve-Toolchain([string]$SdkRoot, [string]$JavaHome) {
    if (!$SdkRoot) { $SdkRoot = $env:ANDROID_HOME }
    if (!$SdkRoot) { $SdkRoot = $env:ANDROID_SDK_ROOT }
    if (!$SdkRoot -and (Test-Path "$PSScriptRoot\..\.local\android-sdk")) { $SdkRoot = "$PSScriptRoot\..\.local\android-sdk" }
    if (!$SdkRoot) { throw 'Supply -SdkRoot or set ANDROID_HOME to an Android SDK with platform 35 and build-tools 35.0.0.' }
    if ($JavaHome -and (Test-Path "$JavaHome\bin\javac.exe")) { $javaBin = "$JavaHome\bin" }
    elseif ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\javac.exe")) { $javaBin = "$env:JAVA_HOME\bin" }
    else { $javaBin = Split-Path -Parent (Get-Command javac.exe -ErrorAction Stop).Source }
    $sdk = [IO.Path]::GetFullPath($SdkRoot)
    $bt = Join-Path $sdk 'build-tools\35.0.0'
    $jar = Join-Path $sdk 'platforms\android-35\android.jar'
    foreach ($item in @($jar,"$bt\aapt2.exe","$bt\zipalign.exe","$bt\lib\d8.jar","$bt\lib\apksigner.jar","$javaBin\javac.exe")) {
        if (!(Test-Path -LiteralPath $item)) { throw "Missing build tool: $item" }
    }
    return [PSCustomObject]@{Sdk=$sdk;BuildTools=$bt;AndroidJar=$jar;JavaBin=$javaBin}
}
function Reset-Output([string]$Name) {
    $project = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
    $build = Join-Path $project 'build'
    $target = [IO.Path]::GetFullPath((Join-Path $build $Name))
    if (!$target.StartsWith($build + '\',[StringComparison]::OrdinalIgnoreCase)) { throw 'Invalid output path' }
    if (Test-Path -LiteralPath $target) { Remove-Item -LiteralPath $target -Force -Recurse }
    New-Item -ItemType Directory -Force -Path $target | Out-Null
}
function Sign-Apk($Toolchain,[string]$InputApk,[string]$OutputApk) {
    $project = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
    New-Item -ItemType Directory -Force -Path "$project\.local" | Out-Null
    $key = "$project\.local\toduo-development.keystore"
    if (!(Test-Path -LiteralPath $key)) {
        & "$($Toolchain.JavaBin)\keytool.exe" -genkeypair -keystore $key -storepass android -keypass android -alias toduo -dname 'CN=ToDuo Development' -keyalg RSA -keysize 2048 -validity 10000 -noprompt
        Assert-Command 'Create development signing key'
    }
    & "$($Toolchain.BuildTools)\zipalign.exe" -f -p 4 $InputApk "$InputApk.aligned"
    Assert-Command 'Align APK'
    & "$($Toolchain.JavaBin)\java.exe" -jar "$($Toolchain.BuildTools)\lib\apksigner.jar" sign --ks $key --ks-key-alias toduo --ks-pass pass:android --key-pass pass:android --out $OutputApk "$InputApk.aligned"
    Assert-Command 'Sign APK'
    & "$($Toolchain.JavaBin)\java.exe" -jar "$($Toolchain.BuildTools)\lib\apksigner.jar" verify $OutputApk
    Assert-Command 'Verify APK'
}
