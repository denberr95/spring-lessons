# Runs a clean build with every test and the JaCoCo coverage check.
$scriptArgs = @($args)
. (Join-Path (Join-Path $PSScriptRoot 'lib') 'common.ps1')

$Usage = @'
Usage: .\dev.ps1 verify [maven arguments]

Run a clean build with every test and the coverage check (95% of lines, 80% of branches).
The arguments go to Maven. The report is written to target/site/jacoco/index.html.
'@

function Invoke-Main([object[]]$Arguments) {
    if ($Arguments.Count -gt 0 -and ([string]$Arguments[0]) -cin $HelpArguments) {
        Write-Host $Usage
        return
    }
    Assert-Command 'mvn'
    Write-InfraWarning
    Invoke-Maven (@('clean', 'verify') + [string[]]$Arguments)
}

Push-Location -LiteralPath $RootDir
try {
    Invoke-Main $scriptArgs
}
finally {
    Pop-Location
}
