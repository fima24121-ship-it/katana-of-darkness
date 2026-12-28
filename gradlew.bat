@echo off
setlocal
set VERSION=7.6.4
if not defined GRADLE_USER_HOME set GRADLE_USER_HOME=%USERPROFILE%\.gradle
set DIST=%GRADLE_USER_HOME%\wrapper\dists\gradle-%VERSION%-bin\kod-bootstrap
set GRADLE=%DIST%\gradle-%VERSION%\bin\gradle.bat
if not exist "%GRADLE%" (
  if not exist "%DIST%" mkdir "%DIST%"
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$u='https://services.gradle.org/distributions/gradle-%VERSION%-bin.zip'; Invoke-WebRequest $u -OutFile '%DIST%\gradle.zip'; Expand-Archive -Force '%DIST%\gradle.zip' '%DIST%'; Remove-Item '%DIST%\gradle.zip'"
  if errorlevel 1 exit /b 1
)
call "%GRADLE%" %*
exit /b %ERRORLEVEL%
