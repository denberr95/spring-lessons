# Runs the application from the sources with the Spring Boot Maven plugin, optionally with the debugger.
$scriptArgs = @($args)
. (Join-Path (Join-Path $PSScriptRoot 'lib') 'common.ps1')

$DefaultDebugPort = '5005'

$Usage = @'
Usage: .\dev.ps1 run
       .\dev.ps1 debug [port]

  run           Run the application from the sources
  debug [port]  Run it with the debugger listening on localhost:port (default 5005): attach the IDE to it
'@

function Test-ValidPort([string]$Value) {
    if ($Value -notmatch '^[0-9]{1,5}$') {
        return $false
    }
    $number = [int]$Value
    return ($number -ge 1 -and $number -le 65535)
}

function Invoke-Main([object[]]$Arguments) {
    $debug = $false
    $port = $DefaultDebugPort
    $remaining = @($Arguments)
    if ($remaining.Count -gt 0) {
        $first = [string]$remaining[0]
        if ($first -cin $HelpArguments) {
            Write-Host $Usage
            return
        }
        if ($first -ceq '--debug') {
            $debug = $true
            $remaining = @(Get-RestArguments $remaining)
            if ($remaining.Count -gt 0) {
                $candidate = [string]$remaining[0]
                if ($candidate -cin $HelpArguments) {
                    Write-Host $Usage
                    return
                }
                if (-not (Test-ValidPort $candidate)) {
                    Exit-WithUsageError "Invalid port: $candidate"
                }
                $port = $candidate
                $remaining = @(Get-RestArguments $remaining)
            }
        }
    }
    Assert-NoMoreArguments $remaining
    Assert-Command 'mvn'
    Write-InfraWarning
    if ($debug) {
        Write-Info "The debugger listens on localhost:$port"
        Invoke-Maven @('spring-boot:run', "-Dspring-boot.run.jvmArguments=-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=localhost:$port")
    }
    else {
        Invoke-Maven @('spring-boot:run')
    }
}

Push-Location -LiteralPath $RootDir
try {
    Invoke-Main $scriptArgs
}
finally {
    Pop-Location
}
