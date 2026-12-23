# Builds the container image of the application.
$scriptArgs = @($args)
. (Join-Path (Join-Path $PSScriptRoot 'lib') 'common.ps1')

$ImageTag = 'spring-lessons:latest'

$Usage = @'
Usage: .\dev.ps1 image

Package the JAR without the tests, then build the spring-lessons:latest image from the Containerfile.
The JRE image tag comes from IMAGE_JRE in collections/.env.
'@

function Invoke-Main([object[]]$Arguments) {
    if ($Arguments.Count -gt 0 -and ([string]$Arguments[0]) -cin $HelpArguments) {
        Write-Host $Usage
        return
    }
    Assert-NoMoreArguments $Arguments
    Assert-Command @('mvn', 'podman')
    Assert-EnvFile
    $imageJre = Get-EnvValue 'IMAGE_JRE'
    Invoke-Maven @('clean', 'package', '-DskipTests=true')
    Invoke-Logged 'podman' @('build', '--rm=true', '--file', 'Containerfile', '--build-arg', "IMAGE_JRE=$imageJre", '--tag', $ImageTag, '.')
}

Push-Location -LiteralPath $RootDir
try {
    Invoke-Main $scriptArgs
}
finally {
    Pop-Location
}
