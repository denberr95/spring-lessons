# Packages the application JAR into bin/.
$scriptArgs = @($args)
. (Join-Path (Join-Path $PSScriptRoot 'lib') 'common.ps1')

$Usage = @'
Usage: .\dev.ps1 build [--skip-tests]

Run a clean build and write the JAR to bin/app.jar.
  --skip-tests  Skip the tests: the build does not need the local infrastructure
'@

function Invoke-Main([object[]]$Arguments) {
    $skipTests = $false
    $remaining = @($Arguments)
    if ($remaining.Count -gt 0) {
        $first = [string]$remaining[0]
        if ($first -cin $HelpArguments) {
            Write-Host $Usage
            return
        }
        if ($first -ceq '--skip-tests') {
            $skipTests = $true
            $remaining = @(Get-RestArguments $remaining)
        }
    }
    Assert-NoMoreArguments $remaining
    Assert-Command 'mvn'
    if ($skipTests) {
        Invoke-Maven @('clean', 'package', '-DskipTests=true')
    }
    else {
        Write-InfraWarning
        Invoke-Maven @('clean', 'package')
    }
}

Push-Location -LiteralPath $RootDir
try {
    Invoke-Main $scriptArgs
}
finally {
    Pop-Location
}
