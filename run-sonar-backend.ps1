param(
    [string]$HostUrl = "http://localhost:9000",
    [string]$Token = $env:SONAR_TOKEN,
    [string]$ProjectKeyPrefix = "quickbite",
    [string]$LocalRepository = "C:\tmp\quickbite-m2repo",
    [switch]$SkipTests,
    [switch]$ExcludeApplicationContextTests,
    [switch]$SkipSonarUpload
)

$ErrorActionPreference = "Stop"

if (-not $SkipSonarUpload -and -not $Token) {
    throw "Set SONAR_TOKEN first or pass -Token. Do not commit the token into project files."
}

function Resolve-MavenCommand {
    $mvnOnPath = Get-Command mvn -ErrorAction SilentlyContinue
    if ($mvnOnPath) {
        return $mvnOnPath.Source
    }

    $mavenWrapperDists = Join-Path $HOME ".m2\wrapper\dists"
    if (Test-Path $mavenWrapperDists) {
        $downloadedMaven = Get-ChildItem -Path $mavenWrapperDists -Recurse -Filter mvn.cmd -ErrorAction SilentlyContinue |
            Select-Object -First 1

        if ($downloadedMaven) {
            return $downloadedMaven.FullName
        }
    }

    return ".\mvnw.cmd"
}

function Get-MavenJavaMajorVersion {
    $versionOutput = & $mavenCommand -version 2>&1
    $javaVersionLine = $versionOutput | Where-Object { $_ -match "^Java version:" } | Select-Object -First 1

    if ($javaVersionLine -match "Java version:\s+(\d+)") {
        return [int]$Matches[1]
    }

    return $null
}

function Resolve-Jdk21Home {
    $candidates = @(
        $env:JAVA_HOME,
        "C:\Program Files\Java\jdk-21.0.10",
        "C:\Program Files\Java\jdk-21",
        "C:\Program Files\Java\latest"
    ) | Where-Object { $_ }

    foreach ($candidate in $candidates) {
        $javaExe = Join-Path $candidate "bin\java.exe"
        if (Test-Path $javaExe) {
            $previousErrorActionPreference = $ErrorActionPreference
            $ErrorActionPreference = "Continue"
            $versionOutput = & $javaExe -version 2>&1
            $ErrorActionPreference = $previousErrorActionPreference
            if ($versionOutput -match 'version "21\.') {
                return $candidate
            }
        }
    }

    $jdk21 = Get-ChildItem -Path "C:\Program Files\Java" -Directory -Filter "jdk-21*" -ErrorAction SilentlyContinue |
        Select-Object -First 1

    if ($jdk21) {
        return $jdk21.FullName
    }

    return $null
}

function Assert-MavenUsesJava21 {
    $majorVersion = Get-MavenJavaMajorVersion
    if ($majorVersion -ge 21) {
        return
    }

    $jdk21Home = Resolve-Jdk21Home
    if ($jdk21Home) {
        Write-Host "Maven is using Java $majorVersion. Switching this run to JDK 21 at $jdk21Home..."
        $env:JAVA_HOME = $jdk21Home
        $env:Path = "$env:JAVA_HOME\bin;$env:Path"
        $majorVersion = Get-MavenJavaMajorVersion
    }

    if ($majorVersion -lt 21) {
        throw "Maven is using Java $majorVersion, but QuickBite backend requires Java 21. Set JAVA_HOME to your JDK 21 folder, then reopen PowerShell and run this script again."
    }
}

function Resolve-SonarScannerCommand {
    $scannerOnPath = Get-Command sonar-scanner -ErrorAction SilentlyContinue
    if ($scannerOnPath) {
        return $scannerOnPath.Source
    }

    $localScanner = Get-ChildItem -Path (Join-Path $PSScriptRoot ".tools") -Recurse -Filter sonar-scanner.bat -ErrorAction SilentlyContinue |
        Select-Object -First 1

    if ($localScanner) {
        return $localScanner.FullName
    }

    return $null
}

function Get-ServiceDisplayName {
    param([string]$ServiceName)

    $words = $ServiceName -split "-"
    $titleWords = foreach ($word in $words) {
        $word.Substring(0, 1).ToUpperInvariant() + $word.Substring(1)
    }

    return "QuickBite " + ($titleWords -join " ")
}

function Invoke-ServiceSonarAnalysis {
    param(
        [string]$ServiceName,
        [string]$ScannerCommand
    )

    $projectKey = "$ProjectKeyPrefix-$ServiceName"
    $projectName = Get-ServiceDisplayName -ServiceName $ServiceName
    $coverageReport = "target/site/jacoco/jacoco.xml"

    Write-Host "Uploading SonarQube analysis for $projectName ($projectKey)..."

    $scannerArgs = @(
        "-Dsonar.projectKey=$projectKey",
        "-Dsonar.projectName=$projectName",
        "-Dsonar.projectVersion=1.0",
        "-Dsonar.sources=src/main/java",
        "-Dsonar.tests=src/test/java",
        "-Dsonar.java.binaries=target/classes",
        "-Dsonar.exclusions=target/**,src/main/resources/**",
        "-Dsonar.coverage.exclusions=**/dto/**,**/entity/**,**/repository/**,**/client/**,**/config/**,**/exception/**,**/*Application.java",
        "-Dsonar.test.inclusions=**/*Test.java,**/*Tests.java",
        "-Dsonar.sourceEncoding=UTF-8",
        "-Dsonar.host.url=$HostUrl",
        "-Dsonar.token=$Token"
    )

    if (Test-Path $coverageReport) {
        $scannerArgs += "-Dsonar.coverage.jacoco.xmlReportPaths=$coverageReport"
    }
    else {
        Write-Host "No JaCoCo XML report found for $ServiceName. SonarQube will analyze code without coverage for this service."
    }

    & $ScannerCommand @scannerArgs
    if ($LASTEXITCODE -ne 0) {
        throw "SonarQube analysis failed for $ServiceName."
    }
}

$services = @(
    "api-gateway",
    "auth-service",
    "cart-service",
    "delivery-service",
    "eureka-server",
    "menu-service",
    "notification-service",
    "order-service",
    "payment-service",
    "restaurant-service",
    "review-service"
)

$jacocoVersion = "0.8.12"
$mavenCommand = Resolve-MavenCommand
if (-not (Test-Path $LocalRepository)) {
    New-Item -Path $LocalRepository -ItemType Directory -Force | Out-Null
}
$localRepositoryPath = (Resolve-Path -Path $LocalRepository).Path
Write-Host "Using Maven command: $mavenCommand"
Write-Host "Using Maven local repository: $localRepositoryPath"
Assert-MavenUsesJava21

$sonarScanner = $null
if (-not $SkipSonarUpload) {
    $sonarScanner = Resolve-SonarScannerCommand
    if (-not $sonarScanner) {
        throw "sonar-scanner is not installed or not available on PATH or .tools."
    }

    Write-Host "Using SonarScanner command: $sonarScanner"
}

foreach ($service in $services) {
    Push-Location $service
    try {
        Write-Host "Building $service and generating JaCoCo XML coverage..."

        $mavenArgs = @(
            "-Dmaven.repo.local=$localRepositoryPath",
            "-Djacoco.haltOnFailure=false",
            "clean",
            "org.jacoco:jacoco-maven-plugin:$jacocoVersion`:prepare-agent",
            "test",
            "org.jacoco:jacoco-maven-plugin:$jacocoVersion`:report"
        )

        if ($SkipTests) {
            $mavenArgs = @("-Dmaven.repo.local=$localRepositoryPath", "-Djacoco.haltOnFailure=false", "clean", "package", "-DskipTests")
        }

        if ($ExcludeApplicationContextTests) {
            $mavenArgs += "-Dtest=!*ApplicationTests"
            $mavenArgs += "-Dsurefire.failIfNoSpecifiedTests=false"
        }

        & $mavenCommand @mavenArgs
        if ($LASTEXITCODE -ne 0) {
            throw "Build or coverage generation failed for $service."
        }

        if (-not $SkipSonarUpload) {
            Invoke-ServiceSonarAnalysis -ServiceName $service -ScannerCommand $sonarScanner
        }
    }
    finally {
        Pop-Location
    }
}

if ($SkipSonarUpload) {
    Write-Host "Skipping SonarQube upload. JaCoCo reports were generated under each service target/site/jacoco folder."
    exit 0
}

Write-Host "All microservice SonarQube analyses completed successfully."
