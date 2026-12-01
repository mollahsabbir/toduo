param([string]$SdkRoot,[string]$JavaHome,[switch]$Run,[string]$Serial,[string]$Adb)
$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
. "$PSScriptRoot\AndroidTools.ps1"
$tc = Resolve-Toolchain $SdkRoot $JavaHome
& "$project\build.ps1" -SdkRoot $tc.Sdk -JavaHome (Split-Path -Parent $tc.JavaBin) -Debug
Reset-Output 'model-tests'
& "$($tc.JavaBin)\javac.exe" --release 8 -d "$project\build\model-tests" "$project\app\src\main\java\io\toduo\PageDocument.java" "$project\app\src\main\java\io\toduo\Viewport.java" "$project\tests\java\io\toduo\ModelTests.java"
Assert-Command 'Compile model tests'
& "$($tc.JavaBin)\java.exe" -ea -cp "$project\build\model-tests" io.toduo.ModelTests
Assert-Command 'Model tests'
foreach ($name in @('test-classes','test-dex')) { Reset-Output $name }
& "$($tc.BuildTools)\aapt2.exe" link -o "$project\build\test-base.apk" -I $tc.AndroidJar --manifest "$project\tests\AndroidManifest.xml"
Assert-Command 'Link instrumentation'
$sources = @(Get-ChildItem "$project\tests\java" -Filter '*.java' -Recurse | ForEach-Object FullName)
& "$($tc.JavaBin)\javac.exe" -encoding UTF-8 --release 8 -classpath "$($tc.AndroidJar);$project\build\classes.jar" -d "$project\build\test-classes" @sources
Assert-Command 'Compile instrumentation'
& "$($tc.JavaBin)\jar.exe" cf "$project\build\tests.jar" -C "$project\build\test-classes" .
Assert-Command 'Package instrumentation'
& "$($tc.JavaBin)\java.exe" -cp "$($tc.BuildTools)\lib\d8.jar" com.android.tools.r8.D8 --lib $tc.AndroidJar --lib "$project\build\classes.jar" --min-api 30 --output "$project\build\test-dex" "$project\build\tests.jar"
Assert-Command 'Dex instrumentation'
& "$($tc.JavaBin)\jar.exe" uf "$project\build\test-base.apk" -C "$project\build\test-dex" classes.dex
Assert-Command 'Package test dex'
Sign-Apk $tc "$project\build\test-base.apk" "$project\build\tests.apk"
if ($Run) {
    if (!$Serial) { throw 'Supply the explicit connected device -Serial.' }
    if (!$Adb) { $Adb = "$project\.local\platform-tools\adb.exe" }
    & $Adb -s $Serial install -r "$project\dist\ToDuo-debug.apk"
    Assert-Command 'Install app'
    & $Adb -s $Serial install -r "$project\build\tests.apk"
    Assert-Command 'Install tests'
    $result = & $Adb -s $Serial shell am instrument -w io.toduo.tests/io.toduo.DeviceTests
    Assert-Command 'Run device instrumentation'
    if (($result -join "`n") -notmatch 'TODUO_TESTS_PASSED') { $result;throw 'Device tests failed.' }
    $summary = $result | Where-Object { $_ -match '^\d+ assertions$' }
    Write-Output "PASS: $summary on $Serial"
}
