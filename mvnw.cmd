@echo off
setlocal

set "BASE_DIR=%~dp0"
set "MVN_VERSION=3.9.9"
set "MVN_URL=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/%MVN_VERSION%/apache-maven-%MVN_VERSION%-bin.zip"
set "WRAPPER_DIR=%USERPROFILE%\.m2\wrapper\dists\apache-maven-%MVN_VERSION%"
set "MVN_BIN=%WRAPPER_DIR%\apache-maven-%MVN_VERSION%\bin\mvn.cmd"

if not exist "%MVN_BIN%" (
    echo Downloading Apache Maven %MVN_VERSION%...
    powershell -NoProfile -ExecutionPolicy Bypass -Command "New-Item -ItemType Directory -Force -Path '%WRAPPER_DIR%' | Out-Null; $zip = Join-Path '%WRAPPER_DIR%' 'maven.zip'; Invoke-WebRequest -Uri '%MVN_URL%' -OutFile $zip; Expand-Archive -Path $zip -DestinationPath '%WRAPPER_DIR%' -Force; Remove-Item $zip"
    if errorlevel 1 (
        echo Failed to download Maven. Please install Apache Maven manually.
        exit /b 1
    )
)

call "%MVN_BIN%" %*
exit /b %errorlevel%
