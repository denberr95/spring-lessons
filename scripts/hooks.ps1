# Installs, runs or updates the pre-commit hooks.
$scriptArgs = @($args)
. (Join-Path (Join-Path $PSScriptRoot 'lib') 'common.ps1')

$Usage = @'
Usage: .\dev.ps1 hooks <action>

Actions:
  install  Install the pre-commit and commit-msg Git hooks
  run      Run every hook on every file
  update   Update the hook revisions in .pre-commit-config.yaml
'@

$HookCommands = @{
    'install' = @('install')
    'run'     = @('run', '--all-files')
    'update'  = @('autoupdate')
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
    if ($action -ceq '') {
        Exit-WithUsageError 'Missing action'
    }
    if (-not ($HookCommands.Keys -ccontains $action)) {
        Exit-WithUsageError "Unknown action: $action"
    }
    Assert-NoMoreArguments $rest
    Assert-Command 'pre-commit'
    Invoke-Logged 'pre-commit' $HookCommands[$action]
}

Push-Location -LiteralPath $RootDir
try {
    Invoke-Main $scriptArgs
}
finally {
    Pop-Location
}
