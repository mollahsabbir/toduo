param([string]$SdkRoot, [string]$JavaHome, [switch]$Debug)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\tools\AndroidTools.ps1"
$tc = Resolve-Toolchain $SdkRoot $JavaHome
foreach ($name in @('generated','classes','dex')) { Reset-Output $name }
New-Item -ItemType Directory -Force -Path "$PSScriptRoot\dist" | Out-Null
& "$($tc.BuildTools)\aapt2.exe" compile --dir "$PSScriptRoot\app\src\main\res" -o "$PSScriptRoot\build\resources.zip"
Assert-Command 'Compile resources'
$link = @('link','-o',"$PSScriptRoot\build\base.apk",'-I',$tc.AndroidJar,'--manifest',"$PSScriptRoot\app\src\main\AndroidManifest.xml",'--java',"$PSScriptRoot\build\generated","$PSScriptRoot\build\resources.zip")
if ($Debug) { $link += '--debug-mode' }
& "$($tc.BuildTools)\aapt2.exe" @link
Assert-Command 'Link resources'
$sources = @(Get-ChildItem "$PSScriptRoot\app\src\main\java","$PSScriptRoot\build\generated" -Filter '*.java' -Recurse | ForEach-Object FullName)
& "$($tc.JavaBin)\javac.exe" -encoding UTF-8 --release 8 -classpath $tc.AndroidJar -d "$PSScriptRoot\build\classes" @sources
Assert-Command 'Compile Java'
& "$($tc.JavaBin)\jar.exe" cf "$PSScriptRoot\build\classes.jar" -C "$PSScriptRoot\build\classes" .
Assert-Command 'Package classes'
& "$($tc.JavaBin)\java.exe" -cp "$($tc.BuildTools)\lib\d8.jar" com.android.tools.r8.D8 --lib $tc.AndroidJar --min-api 30 --output "$PSScriptRoot\build\dex" "$PSScriptRoot\build\classes.jar"
Assert-Command 'Compile dex'
& "$($tc.JavaBin)\jar.exe" uf "$PSScriptRoot\build\base.apk" -C "$PSScriptRoot\build\dex" classes.dex
Assert-Command 'Package dex'
$name = if ($Debug) { 'ToDuo-debug.apk' } else { 'ToDuo.apk' }
Sign-Apk $tc "$PSScriptRoot\build\base.apk" "$PSScriptRoot\dist\$name"
Get-Item "$PSScriptRoot\dist\$name" | Select-Object FullName,Length
