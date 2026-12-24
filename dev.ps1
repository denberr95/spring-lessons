# Entry point of the development commands on Windows. Run .\dev.ps1 help for the list.
# Each command runs a script under scripts\win\, which you can also run directly.
# Compatible with Windows PowerShell 5.1 and PowerShell 7+.
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$commandArgs = @($args)
$scriptsDir = Join-Path (Join-Path $PSScriptRoot 'scripts') 'win'
$scriptCommands = @('infra', 'run', 'test', 'verify', 'build', 'image', 'app', 'deps', 'format', 'hooks', 'clean')

$Usage = @'
Usage: .\dev.ps1 <command> [arguments]

Local infrastructure:
  infra up                    Start the containers and wait until they are healthy
  infra stop                  Stop the containers and keep their data
  infra down [--skip-export]  Export the Keycloak realm, then remove the containers, the network and the volumes
  infra export                Export the Keycloak realm to collections/keycloak/export
  infra status                List the containers of the project

Application:
  run                         Run the application from the sources
  debug [port]                Run it with the debugger listening on localhost:port (default 5005)
  test [maven arguments]      Run the tests, for example: .\dev.ps1 test -Dtest=BooksRestControllerTest
  verify [maven arguments]    Run a clean build with every test and the coverage check
  build [--skip-tests]        Package the JAR into bin/
  image                       Build the spring-lessons:latest container image
  app up | app stop           Start or stop the application container with the infrastructure

Maintenance:
  deps tree|updates|plugins   Write a Maven dependency report to logs/
  format                      Apply the Google Java Style with Spotless
  hooks install|run|update    Install, run or update the pre-commit hooks
  clean                       Remove bin/, logs/ and target/
  help                        Show this help

Run .\dev.ps1 <command> help for the details of a command.
'@

$commandName = ''
if ($commandArgs.Count -gt 0) {
    $commandName = [string]$commandArgs[0]
}
$rest = @()
if ($commandArgs.Count -gt 1) {
    $rest = @($commandArgs[1..($commandArgs.Count - 1)])
}

# A script that runs no external command leaves the exit code unset: start from success.
$global:LASTEXITCODE = 0
if ($scriptCommands -ccontains $commandName) {
    & (Join-Path $scriptsDir "$commandName.ps1") @rest
    exit $LASTEXITCODE
}
if ($commandName -ceq 'debug') {
    & (Join-Path $scriptsDir 'run.ps1') '--debug' @rest
    exit $LASTEXITCODE
}
if (@('help', '-h', '--help') -ccontains $commandName) {
    Write-Host $Usage
    exit 0
}
if ($commandName -ceq '') {
    [Console]::Error.WriteLine('[ERROR] Missing command')
    [Console]::Error.WriteLine($Usage)
    exit 2
}
[Console]::Error.WriteLine("[ERROR] Unknown command: $commandName. Run .\dev.ps1 help for the list of commands.")
exit 2
