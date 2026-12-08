@REM Minimal Maven wrapper for Windows: downloads the Maven version pinned in
@REM .mvn\wrapper\maven-wrapper.properties into %USERPROFILE%\.m2\wrapper on first use.
@echo off
setlocal
set "BASEDIR=%~dp0"
for /f "tokens=1,* delims==" %%A in (%BASEDIR%.mvn\wrapper\maven-wrapper.properties) do (
  if "%%A"=="distributionUrl" set "URL=%%B"
)
for %%F in ("%URL%") do set "ZIP=%%~nF"
set "NAME=%ZIP:-bin=%"
set "DEST=%USERPROFILE%\.m2\wrapper\dists\%NAME%"
set "MVN=%DEST%\%NAME%\bin\mvn.cmd"

if not exist "%MVN%" (
  echo Downloading %NAME%...
  if not exist "%DEST%" mkdir "%DEST%"
  powershell -NoProfile -Command "Invoke-WebRequest -Uri '%URL%' -OutFile '%DEST%\download.zip'; Expand-Archive -Force '%DEST%\download.zip' '%DEST%'; Remove-Item '%DEST%\download.zip'"
)

"%MVN%" -f "%BASEDIR%pom.xml" %*
