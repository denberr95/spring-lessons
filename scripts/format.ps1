# Formats the Java sources with Spotless (Google Java Style).
$scriptArgs = @($args)
. (Join-Path (Join-Path $PSScriptRoot 'lib') 'common.ps1')

$Usage = @'
Usage: .\dev.ps1 format

Apply the Google Java Style to the Java sources with Spotless.
'@

function Invoke-Main([object[]]$Arguments) {
    if ($Arguments.Count -gt 0 -and ([string]$Arguments[0]) -cin $HelpArguments) {
        Write-Host $Usage
        return
    }
    Assert-NoMoreArguments $Arguments
    Assert-Command 'mvn'
    Invoke-Maven @('spotless:apply')
}

Push-Location -LiteralPath $RootDir
try {
    Invoke-Main $scriptArgs
}
finally {
    Pop-Location
}
