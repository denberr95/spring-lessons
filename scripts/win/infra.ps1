# Starts, stops and removes the local infrastructure of the project with Podman Compose.
$scriptArgs = @($args)
. (Join-Path (Join-Path $PSScriptRoot 'lib') 'common.ps1')

$ComposeKeycloakExportFile = './collections/compose-keycloak-export.yaml'
$KeycloakVolume = "${ProjectName}_keycloak-data"
$HealthCheckedServices = @('springdb', 'kafka', 'keycloak')
$HealthTimeoutSeconds = 300

$Usage = @'
Usage: .\dev.ps1 infra <action>

Actions:
  up                    Start the containers and wait until springdb, kafka and keycloak are healthy
  stop                  Stop the containers and keep their data
  down [--skip-export]  Export the Keycloak realm, then remove the containers, the network and the volumes
  export                Export the Keycloak realm to collections/keycloak/export
  status                List the containers of the project
'@

# Exports the realm from the Keycloak volume. Keycloak must not run while its data is read.
function Export-Realm {
    Invoke-Compose @('--file', $ComposeKeycloakExportFile, 'run', '--rm', 'keycloak-export')
}

function Start-Infra {
    Invoke-ComposeEnv @('up', '--force-recreate', '--remove-orphans', '--detach')
    Wait-Healthy -Services $HealthCheckedServices -TimeoutSeconds $HealthTimeoutSeconds
    Write-Info 'The local infrastructure is ready'
}

function Remove-Infra([object[]]$Options) {
    $skipExport = $false
    $remaining = @($Options)
    if ($remaining.Count -gt 0 -and ([string]$remaining[0]) -ceq '--skip-export') {
        $skipExport = $true
        $remaining = @(Get-RestArguments $remaining)
    }
    Assert-NoMoreArguments $remaining
    Assert-PodmanCompose
    Invoke-ComposeAll @('stop')
    if ($skipExport) {
        Write-Info 'Keycloak realm export skipped'
    }
    elseif (Test-CommandSucceeds 'podman' @('volume', 'exists', $KeycloakVolume)) {
        Export-Realm
    }
    else {
        Write-Info 'Keycloak volume not found: nothing to export'
    }
    Invoke-ComposeAll @('down', '--volumes', '--remove-orphans')
    Write-Info 'The local infrastructure is removed'
}

function Export-InfraRealm {
    $keycloakContainer = Get-ContainerName 'keycloak'
    if (-not (Test-CommandSucceeds 'podman' @('volume', 'exists', $KeycloakVolume))) {
        Exit-WithError 'Keycloak volume not found: start the infrastructure first with .\dev.ps1 infra up'
    }
    $wasRunning = Get-CommandOutput 'podman' @('inspect', '--format', '{{.State.Running}}', $keycloakContainer)
    if ($wasRunning -ceq 'true') {
        Invoke-ComposeEnv @('stop', 'keycloak')
    }
    Export-Realm
    if ($wasRunning -ceq 'true') {
        Invoke-ComposeEnv @('start', 'keycloak')
    }
    Write-Info 'Keycloak realm exported to collections/keycloak/export'
}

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
            Assert-PodmanCompose
            Start-Infra
        }
        'stop' {
            Assert-NoMoreArguments $rest
            Assert-PodmanCompose
            Invoke-ComposeAll @('stop')
        }
        'down' {
            Remove-Infra $rest
        }
        'export' {
            Assert-NoMoreArguments $rest
            Assert-PodmanCompose
            Export-InfraRealm
        }
        'status' {
            Assert-NoMoreArguments $rest
            Assert-PodmanCompose
            Invoke-ComposeAll @('ps')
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
