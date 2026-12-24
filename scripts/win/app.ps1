# Starts or stops the local infrastructure together with the application container.
$scriptArgs = @($args)
. (Join-Path (Join-Path $PSScriptRoot 'lib') 'common.ps1')

$Usage = @'
Usage: .\dev.ps1 app <action>

Actions:
  up    Package the JAR without the tests, rebuild the application image and start it with the infrastructure
  stop  Stop the application container and the infrastructure
'@

function Invoke-Main([object[]]$Arguments) {
    $action = ''
    if ($Arguments.Count -gt 0) {
        $action = [string]$Arguments[0]
    }
    $rest = @(Get-RestArguments $Arguments)
    if ($action -cin $HelpArguments) {
        Write-Host $Usage
        return
    }
    switch -CaseSensitive ($action) {
        'up' {
            Assert-NoMoreArguments $rest
            Assert-Command 'mvn'
            Assert-PodmanCompose
            Invoke-Maven @('clean', 'package', '-DskipTests=true')
            Invoke-ComposeAll @('up', '--build', '--force-recreate', '--remove-orphans', '--detach')
            Write-Info 'The application starts on http://localhost:8888/spring-app'
        }
        'stop' {
            Assert-NoMoreArguments $rest
            Assert-PodmanCompose
            Invoke-ComposeAll @('stop')
        }
        '' {
            Exit-WithUsageError 'Missing action'
        }
        default {
            Exit-WithUsageError "Unknown action: $action"
        }
    }
}

Push-Location -LiteralPath $RootDir
try {
    Invoke-Main $scriptArgs
}
finally {
    Pop-Location
}
