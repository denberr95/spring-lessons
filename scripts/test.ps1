# Runs the tests with Maven. The integration tests need the local infrastructure.
$scriptArgs = @($args)
. (Join-Path (Join-Path $PSScriptRoot 'lib') 'common.ps1')

$Usage = @'
Usage: .\dev.ps1 test [maven arguments]

Run the tests. The arguments go to Maven, for example:
  .\dev.ps1 test -Dtest=BooksRestControllerTest
'@

function Invoke-Main([object[]]$Arguments) {
    if ($Arguments.Count -gt 0 -and ([string]$Arguments[0]) -cin $HelpArguments) {
        Write-Host $Usage
        return
    }
    Assert-Command 'mvn'
    Write-InfraWarning
    Invoke-Maven (@('test') + [string[]]$Arguments)
}

Push-Location -LiteralPath $RootDir
try {
    Invoke-Main $scriptArgs
}
finally {
    Pop-Location
}
