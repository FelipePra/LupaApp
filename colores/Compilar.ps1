$ErrorActionPreference = 'Stop'
$jdkLupa = (Get-ChildItem -LiteralPath (Join-Path (Split-Path -Parent $PSScriptRoot) 'tools\jdk') -Filter javac.exe -Recurse | Select-Object -First 1).Directory.FullName
$buildToolsLupa = (Get-ChildItem -LiteralPath (Join-Path (Split-Path -Parent $PSScriptRoot) 'tools\build-tools') -Filter aapt2.exe -Recurse | Select-Object -First 1).Directory.FullName
$androidJarLupa = (Get-ChildItem -LiteralPath (Join-Path (Split-Path -Parent $PSScriptRoot) 'tools\platform') -Filter android.jar -Recurse | Select-Object -First 1).FullName
if (-not $jdkLupa -or -not $buildToolsLupa -or -not $androidJarLupa) { throw 'Faltan herramientas. Ejecuta Preparar-herramientas.ps1.' }
$env:JAVA_HOME = Split-Path -Parent $jdkLupa
$env:PATH = $jdkLupa + ';' + $env:PATH
$outLupa = Join-Path $PSScriptRoot 'build'
foreach ($dirLupa in @('generated','classes','dex')) { New-Item -ItemType Directory -Path (Join-Path $outLupa $dirLupa) -Force | Out-Null }
function Confirmar-Lupa($etapa) { if ($LASTEXITCODE -ne 0) { throw ('Fallo en ' + $etapa) } }
& (Join-Path $buildToolsLupa 'aapt2.exe') compile --dir (Join-Path $PSScriptRoot 'res') -o (Join-Path $outLupa 'resources.zip')
Confirmar-Lupa 'compilar recursos'
& (Join-Path $buildToolsLupa 'aapt2.exe') link -o (Join-Path $outLupa 'base.apk') --manifest (Join-Path $PSScriptRoot 'AndroidManifest.xml') -I $androidJarLupa --java (Join-Path $outLupa 'generated') --min-sdk-version 30 --target-sdk-version 35 --version-code 1 --version-name 1.0 (Join-Path $outLupa 'resources.zip')
Confirmar-Lupa 'enlazar recursos'
$sourcesLupa = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src') -Recurse -Filter *.java | ForEach-Object FullName) + @(Get-ChildItem -LiteralPath (Join-Path $outLupa 'generated') -Recurse -Filter *.java | ForEach-Object FullName)
& (Join-Path $jdkLupa 'javac.exe') -encoding UTF-8 --release 8 -classpath $androidJarLupa -d (Join-Path $outLupa 'classes') @sourcesLupa
Confirmar-Lupa 'compilar Java'
& (Join-Path $jdkLupa 'jar.exe') cf (Join-Path $outLupa 'classes.jar') -C (Join-Path $outLupa 'classes') .
Confirmar-Lupa 'empaquetar clases'
& (Join-Path $jdkLupa 'java.exe') -cp (Join-Path $buildToolsLupa 'lib\d8.jar') com.android.tools.r8.D8 --lib $androidJarLupa --min-api 30 --output (Join-Path $outLupa 'dex') (Join-Path $outLupa 'classes.jar')
Confirmar-Lupa 'generar dex'
Copy-Item -LiteralPath (Join-Path $outLupa 'base.apk') -Destination (Join-Path $outLupa 'unsigned.apk') -Force
& (Join-Path $jdkLupa 'jar.exe') uf (Join-Path $outLupa 'unsigned.apk') -C (Join-Path $outLupa 'dex') classes.dex
Confirmar-Lupa 'insertar dex'
& (Join-Path $buildToolsLupa 'zipalign.exe') -f -p 4 (Join-Path $outLupa 'unsigned.apk') (Join-Path $outLupa 'aligned.apk')
Confirmar-Lupa 'alinear APK'
$keyLupa = Join-Path $PSScriptRoot 'colores-local.jks'
if (-not (Test-Path -LiteralPath $keyLupa)) {
    & (Join-Path $jdkLupa 'keytool.exe') -genkeypair -keystore $keyLupa -storepass paleta-local-build -keypass paleta-local-build -alias lupa -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Lupa Local'
    Confirmar-Lupa 'crear clave local'
}
& (Join-Path $jdkLupa 'java.exe') -jar (Join-Path $buildToolsLupa 'lib\apksigner.jar') sign --ks $keyLupa --ks-pass pass:paleta-local-build --key-pass pass:paleta-local-build --ks-key-alias lupa --out (Join-Path $PSScriptRoot 'Paleta.apk') (Join-Path $outLupa 'aligned.apk')
Confirmar-Lupa 'firmar APK'
& (Join-Path $jdkLupa 'java.exe') -jar (Join-Path $buildToolsLupa 'lib\apksigner.jar') verify --verbose (Join-Path $PSScriptRoot 'Paleta.apk')
Confirmar-Lupa 'verificar firma'
Get-Item -LiteralPath (Join-Path $PSScriptRoot 'Paleta.apk') | Select-Object FullName,Length
