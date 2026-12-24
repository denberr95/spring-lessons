# Writes the Maven dependency reports to logs/.
$scriptArgs = @($args)
. (Join-Path (Join-Path $PSScriptRoot 'lib') 'common.ps1')

$Usage = @'
Usage: .\dev.ps1 deps <report>

Reports:
  tree     Dependency tree, written to logs/maven-dependency-tree.log
  updates  Available dependency updates, written to logs/maven-dependency-updates.log
  plugins  Available plugin updates, written to logs/maven-plugin-updates.log
'@

$Reports = @{
    'tree'    = @('dependency:tree', 'logs/maven-dependency-tree.log')
    'updates' = @('versions:display-dependency-updates', 'logs/maven-dependency-updates.log')
    'plugins' = @('versions:display-plugin-updates', 'logs/maven-plugin-updates.log')
}

# Runs a Maven goal and writes its output to the report file, in UTF-8 without BOM.
function Write-Report([string]$Goal, [string]$Report) {
    New-Item -ItemType Directory -Force -Path 'logs' | Out-Null
    Write-Host "[INFO] `$ mvn --file pom.xml --settings settings.xml --batch-mode $Goal > $Report"
    $lines = @(& mvn --file pom.xml --settings settings.xml --batch-mode $Goal)
    $exitCode = $LASTEXITCODE
    [System.IO.File]::WriteAllLines((Join-Path $RootDir $Report), [string[]]$lines)
    if ($exitCode -ne 0) {
        exit $exitCode
    }
    Write-Info "Report written to $Report"
}

function Invoke-Main([object[]]$Arguments) {
    $report = ''
    if ($Arguments.Count -gt 0) {
        $report = [string]$Arguments[0]
    }
    $rest = @(Get-RestArguments $Arguments)
    if ($report -cin $HelpArguments) {
        Write-Host $Usage
        return
    }
    if ($report -ceq '') {
        Exit-WithUsageError 'Missing report'
    }
    if (-not ($Reports.Keys -ccontains $report)) {
        Exit-WithUsageError "Unknown report: $report"
    }
    Assert-NoMoreArguments $rest
    Assert-Command 'mvn'
    Write-Report $Reports[$report][0] $Reports[$report][1]
}

Push-Location -LiteralPath $RootDir
try {
    Invoke-Main $scriptArgs
}
finally {
    Pop-Location
}
