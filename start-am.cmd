@echo off
setlocal
rem AM service launcher.
rem Default profile is sit; its Nacos is localhost:8848. If that host is
rem unreachable the failFast flag aborts startup, so probe first and degrade.
cd /d "%~dp0"

set "JAVA_HOME=<program-files>\Java\<jdk17>"
if not exist "%JAVA_HOME%\bin\java.exe" (
  echo [ERROR] JDK not found: %JAVA_HOME%
  exit /b 1
)

rem Nacos address matches the sit profile in bootstrap.yaml; overridable via env
if "%NACOS_HOST%"=="" set "NACOS_HOST=<server-ip>"
if "%NACOS_PORT%"=="" set "NACOS_PORT=8848"

echo [INFO] Probing Nacos %NACOS_HOST%:%NACOS_PORT% ...
set "NACOS_ENABLED=false"
powershell -NoProfile -Command "$c=New-Object Net.Sockets.TcpClient; try{$r=$c.BeginConnect('%NACOS_HOST%',%NACOS_PORT%,$null,$null); if($r.AsyncWaitHandle.WaitOne(2000) -and $c.Connected){exit 0}else{exit 1}}catch{exit 1}finally{$c.Close()}" >nul 2>&1
if not errorlevel 1 (
  set "NACOS_ENABLED=true"
  echo [INFO] Nacos reachable, service registration enabled
) else (
  echo [WARN] Nacos unreachable, skipping service registration
)

if not exist "core\target\am-core-0.0.1-d01.jar" (
  echo [ERROR] jar missing: core\target\am-core-0.0.1-d01.jar - run mvn package first
  exit /b 1
)

echo [INFO] Starting AM with NACOS_ENABLED=%NACOS_ENABLED% ...
"%JAVA_HOME%\bin\java.exe" -jar "core\target\am-core-0.0.1-d01.jar" >> "am-start.log" 2>&1

endlocal
