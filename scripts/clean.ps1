# Removes the build output and the local logs.
$scriptArgs = @($args)
. (Join-Path (Join-Path $PSScriptRoot 'lib') 'common.ps1')

$CleanedDirectories = @('bin', 'logs', 'target')

$Usage = @'
Usage: .\dev.ps1 clean

Remove the bin/, logs/ and target/ folders.
'@

function Invoke-Main([object[]]$Arguments) {
    if ($Arguments.Count -gt 0 -and ([string]$Arguments[0]) -cin $HelpArguments) {
        Write-Host $Usage
        return
    }
    Assert-NoMoreArguments $Arguments
    foreach ($directory in $CleanedDirectories) {
        if (Test-Path -LiteralPath $directory -PathType Container) {
            Write-Host "[INFO] `$ Remove-Item -Recurse -Force $directory"
            Remove-Item -LiteralPath $directory -Recurse -Force
        }
    }
    Write-Info 'Build output and logs removed'
}

Push-Location -LiteralPath $RootDir
try {
    Invoke-Main $scriptArgs
}
finally {
    Pop-Location
}
