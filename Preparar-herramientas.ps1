$ErrorActionPreference = 'Stop'
$toolsLupa = Join-Path $PSScriptRoot 'tools'
New-Item -ItemType Directory -Path $toolsLupa -Force | Out-Null
$downloadsLupa = @(
    @{Name='jdk'; Url='https://aka.ms/download-jdk/microsoft-jdk-17-windows-x64.zip'},
    @{Name='build-tools'; Url='https://dl.google.com/android/repository/build-tools_r35_windows.zip'},
    @{Name='platform'; Url='https://dl.google.com/android/repository/platform-35_r02.zip'}
)
$jobsLupa = foreach ($itemLupa in $downloadsLupa) {
    Start-Job -ArgumentList $toolsLupa,$itemLupa.Name,$itemLupa.Url -ScriptBlock {
        param($folder,$name,$url)
        $ErrorActionPreference = 'Stop'
        $archive = Join-Path $folder ($name + '.zip')
        if (-not (Test-Path -LiteralPath (Join-Path $folder $name))) {
            Invoke-WebRequest -Uri $url -OutFile $archive -UseBasicParsing
            Expand-Archive -LiteralPath $archive -DestinationPath (Join-Path $folder $name) -Force
        }
        Write-Output ($name + ' listo')
    }
}
$jobsLupa | Wait-Job | Receive-Job -ErrorAction Stop
if (@($jobsLupa | Where-Object State -ne 'Completed').Count) { throw 'No se completaron las descargas.' }
