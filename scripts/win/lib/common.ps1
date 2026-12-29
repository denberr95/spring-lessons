# Shared settings and helpers of the development scripts.
# Dot-source this file from a script under scripts\win\: do not run it.
# The scripts run their commands from the project root, saved in $RootDir.
# Compatible with Windows PowerShell 5.1 and PowerShell 7+.

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$ProjectName = 'spring-lessons'
$RootDir = Split-Path -Parent (Split-Path -Parent (Split-Path -Parent $PSScriptRoot))
$EnvFile = './collections/.env'
$ComposeEnvFile = './collections/compose-env.yaml'
$ComposeAppFile = './collections/compose-app.yaml'
$SetupGuide = 'docs/SETUP.md'
$ComposeProviderGuide = "$SetupGuide#compose-provider"
$HelpArguments = @('help', '-h', '--help')

function Write-Info([string]$Message) {
    Write-Host "[INFO] $Message"
}

function Write-Warn([string]$Message) {
    [Console]::Error.WriteLine("[WARN] $Message")
}

function Write-ErrorLine([string]$Message) {
    [Console]::Error.WriteLine("[ERROR] $Message")
}

# Prints the message and stops the script with exit code 1.
function Exit-WithError([string]$Message) {
    Write-ErrorLine $Message
    exit 1
}

# Prints the message and the usage of the calling script, then stops with exit code 2.
# The calling script must define the $Usage text.
function Exit-WithUsageError([string]$Message) {
    Write-ErrorLine $Message
    [Console]::Error.WriteLine($Usage)
    exit 2
}

# Returns the arguments after the first one.
function Get-RestArguments([object[]]$Arguments) {
    if ($Arguments.Count -gt 1) {
        $Arguments[1..($Arguments.Count - 1)]
    }
}

# Stops with a usage error when it receives any argument: call it with the arguments left.
function Assert-NoMoreArguments([object[]]$Arguments) {
    if ($Arguments.Count -gt 0) {
        Exit-WithUsageError "Unexpected argument: $($Arguments[0])"
    }
}

# Prints the command, then runs it. A failure stops the script with the exit code of the command.
function Invoke-Logged([string]$FilePath, [string[]]$Arguments = @()) {
    Write-Host ('[INFO] $ ' + ((@($FilePath) + $Arguments) -join ' '))
    & $FilePath @Arguments
    if ($LASTEXITCODE -ne 0) {
        exit $LASTEXITCODE
    }
}

# Runs a command without showing its output and tells whether it succeeded.
# Stderr is not turned into errors: Windows PowerShell 5.1 would stop the script.
function Test-CommandSucceeds([string]$FilePath, [string[]]$Arguments = @()) {
    $ErrorActionPreference = 'Continue'
    & $FilePath @Arguments *> $null
    return ($LASTEXITCODE -eq 0)
}

# Returns the standard output of a command, or an empty string when the command fails.
function Get-CommandOutput([string]$FilePath, [string[]]$Arguments = @()) {
    $ErrorActionPreference = 'Continue'
    $output = @(& $FilePath @Arguments 2> $null)
    if ($LASTEXITCODE -ne 0) {
        return ''
    }
    return ($output -join "`n").Trim()
}

function Test-CommandExists([string]$Name) {
    return [bool](Get-Command $Name -CommandType Application -ErrorAction SilentlyContinue)
}

function Assert-Command([string[]]$Names) {
    foreach ($name in $Names) {
        if (-not (Test-CommandExists $name)) {
            Exit-WithError "Command not found: $name. See $SetupGuide for the requirements."
        }
    }
}

function Assert-EnvFile {
    if (-not (Test-Path -LiteralPath $EnvFile -PathType Leaf)) {
        Exit-WithError "File not found: $EnvFile. The local infrastructure reads its settings from it."
    }
}

# Checks that podman compose works: it runs a compose provider, such as docker-compose or podman-compose.
function Assert-PodmanCompose {
    Assert-Command 'podman'
    Assert-EnvFile
    $ErrorActionPreference = 'Continue'
    $output = (& podman compose version 2>&1 | Out-String)
    $exitCode = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    if ($exitCode -ne 0) {
        [Console]::Error.WriteLine($output.TrimEnd())
        Exit-WithError "podman compose does not work: it needs a compose provider. See $ComposeProviderGuide."
    }
}

function Invoke-Maven([string[]]$Arguments = @()) {
    Invoke-Logged 'mvn' (@('--file', 'pom.xml', '--settings', 'settings.xml') + $Arguments)
}

function Invoke-Compose([string[]]$Arguments) {
    Invoke-Logged 'podman' (@('compose', '--project-name', $ProjectName, '--env-file', $EnvFile) + $Arguments)
}

# Compose commands on the infrastructure services only.
function Invoke-ComposeEnv([string[]]$Arguments) {
    Invoke-Compose (@('--file', $ComposeEnvFile) + $Arguments)
}

# Compose commands on the infrastructure services and the application container.
function Invoke-ComposeAll([string[]]$Arguments) {
    Invoke-Compose (@('--file', $ComposeEnvFile, '--file', $ComposeAppFile) + $Arguments)
}

# Name of the container of a service of the project, empty when it does not exist. The providers name
# the containers differently, but both set these labels.
function Get-ContainerName([string]$Service) {
    $names = Get-CommandOutput 'podman' @('ps', '--all', '--format', '{{.Names}}', '--filter', "label=com.docker.compose.project=$ProjectName", '--filter', "label=com.docker.compose.service=$Service")
    return @($names -split "`n")[0]
}

# Returns the value of a key of collections/.env.
function Get-EnvValue([string]$Key) {
    $value = $null
    foreach ($line in (Get-Content -LiteralPath $EnvFile)) {
        if ($line.StartsWith("$Key=")) {
            $value = $line.Substring($Key.Length + 1)
        }
    }
    if ($null -eq $value) {
        Exit-WithError "Key not found in ${EnvFile}: $Key"
    }
    return $value
}

# Waits until every service reports a healthy status, for at most the given number of seconds.
function Wait-Healthy([string[]]$Services, [int]$TimeoutSeconds) {
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    foreach ($service in $Services) {
        Write-Info "Waiting for $service to become healthy"
        while ($true) {
            $container = Get-ContainerName $service
            $status = ''
            if ($container) {
                $status = Get-CommandOutput 'podman' @('inspect', '--format', '{{.State.Health.Status}}', $container)
            }
            if ($status -ceq 'healthy') {
                Write-Info "$service is healthy"
                break
            }
            if ($status -ceq 'unhealthy') {
                Exit-WithError "$service is unhealthy. Read its logs with: podman logs $container"
            }
            if ((Get-Date) -ge $deadline) {
                if (-not $container) {
                    Exit-WithError "$service has no container after ${TimeoutSeconds}s"
                }
                Exit-WithError "$service is not healthy after ${TimeoutSeconds}s. Read its logs with: podman logs $container"
            }
            Start-Sleep -Seconds 3
        }
    }
}

# Warns when no container of the project is running: the application needs the infrastructure.
function Write-InfraWarning {
    if (-not (Test-CommandExists 'podman')) {
        return
    }
    $running = Get-CommandOutput 'podman' @('ps', '--quiet', '--filter', "label=com.docker.compose.project=$ProjectName", '--filter', 'status=running')
    if ([string]::IsNullOrEmpty($running)) {
        Write-Warn 'The local infrastructure is not running: start it with .\dev.ps1 infra up'
    }
}
