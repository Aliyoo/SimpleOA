@echo off
setlocal DisableDelayedExpansion

rem ============================================================================
rem Simple OA Backend Windows Startup Script
rem Layout: thin JAR + external lib\ + external configs\ + .env
rem ============================================================================

set "APP_HOME=%~dp0"
if "%APP_HOME:~-1%"=="\" set "APP_HOME=%APP_HOME:~0,-1%"

set "IS_INTERACTIVE=0"
setlocal EnableDelayedExpansion
if /i not "!cmdcmdline!"=="!cmdcmdline:%~nx0=!" (
    endlocal
    set "IS_INTERACTIVE=1"
) else (
    endlocal
)

rem ---------------- 1. Locate and load .env ----------------
set "ENV_FILE=%APP_HOME%\.env"
if not exist "%ENV_FILE%" (
    if exist "%APP_HOME%\target\.env" (
        set "ENV_FILE=%APP_HOME%\target\.env"
    )
)

if not exist "%ENV_FILE%" (
    echo [ERROR] Environment file not found: "%APP_HOME%\.env"
    echo [HINT]  Copy ".env.example" to ".env" and fill in DB / Redis / JWT settings first.
    goto :fail
)

echo [INFO] Loading environment variables from: "%ENV_FILE%"
for /f "usebackq eol=# tokens=1,* delims==" %%A in ("%ENV_FILE%") do (
    set "_env_key=%%A"
    set "_env_val=%%B"
    call :apply_env_var
)
set "_env_key="
set "_env_val="

rem ---------------- 2. Locate application JAR ----------------
set "DEPLOY_DIR="
set "APP_JAR="

for %%F in ("%APP_HOME%\simple-oa-*.jar") do (
    if not defined APP_JAR (
        set "APP_JAR=%%~fF"
        set "DEPLOY_DIR=%APP_HOME%"
    )
)

if not defined APP_JAR (
    for %%F in ("%APP_HOME%\target\simple-oa-*.jar") do (
        if not defined APP_JAR (
            set "APP_JAR=%%~fF"
            set "DEPLOY_DIR=%APP_HOME%\target"
        )
    )
)

if not defined APP_JAR (
    echo [ERROR] Application JAR ^(simple-oa-*.jar^) not found in "%APP_HOME%" or "%APP_HOME%\target".
    echo [HINT]  Run "mvn clean package -DskipTests" in oa-backend first.
    goto :fail
)

rem ---------------- 3. Verify lib\ and configs\ directories ----------------
set "LIB_DIR=%DEPLOY_DIR%\lib"
if not exist "%LIB_DIR%\*.jar" (
    echo [ERROR] Dependency directory missing or empty: "%LIB_DIR%"
    echo [HINT]  Ensure packaging generated the separated lib\ directory.
    goto :fail
)

if not defined APP_CONFIG_DIR set "APP_CONFIG_DIR=configs"
setlocal EnableDelayedExpansion
set "_cfg_drive=!APP_CONFIG_DIR:~1,1!"
set "_cfg_first=!APP_CONFIG_DIR:~0,1!"
if "!_cfg_drive!"==":" (
    set "_resolved_cfg=!APP_CONFIG_DIR!"
) else if "!_cfg_first!"=="\" (
    set "_resolved_cfg=!APP_CONFIG_DIR!"
) else (
    set "_resolved_cfg=!DEPLOY_DIR!\!APP_CONFIG_DIR!"
)
for /f "delims=" %%C in ("!_resolved_cfg!") do (
    endlocal
    set "CONFIG_DIR=%%C"
)

if not exist "%CONFIG_DIR%\application.yml" (
    echo [ERROR] Configuration file not found: "%CONFIG_DIR%\application.yml"
    echo [HINT]  Ensure the separated configs\ directory contains application.yml.
    goto :fail
)

rem ---------------- 4. Verify Java runtime (JDK 17+ required) ----------------
set "JAVA_CMD=java"
if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\java.exe" (
        set "JAVA_CMD=%JAVA_HOME%\bin\java.exe"
    ) else (
        echo [WARN] JAVA_HOME is set to "%JAVA_HOME%", but "%JAVA_HOME%\bin\java.exe" was not found; falling back to PATH.
    )
)

"%JAVA_CMD%" -version >nul 2>&1
if errorlevel 1 (
    echo [ERROR] Java runtime not found. Please install JDK 17+ or configure JAVA_HOME in ".env".
    goto :fail
)

set "JAVA_VER_STR="
set "_jver_tmp=%TEMP%\simpleoa_jver_%RANDOM%.txt"
"%JAVA_CMD%" -version >"%_jver_tmp%" 2>&1
for /f "usebackq tokens=1,2,3" %%A in ("%_jver_tmp%") do (
    if /i "%%B"=="version" if not defined JAVA_VER_STR set "JAVA_VER_STR=%%~C"
)
if exist "%_jver_tmp%" del /f /q "%_jver_tmp%" >nul 2>&1
set "_jver_tmp="

set "JAVA_MAJOR="
if defined JAVA_VER_STR (
    for /f "tokens=1 delims=.-_" %%M in ("%JAVA_VER_STR%") do set "JAVA_MAJOR=%%M"
)
if not defined JAVA_MAJOR goto :after_java_ver_check
setlocal EnableDelayedExpansion
echo !JAVA_MAJOR!| findstr /r "^[0-9][0-9]*$" >nul 2>&1
if errorlevel 1 (
    endlocal
    goto :after_java_ver_check
)
if !JAVA_MAJOR! LSS 17 (
    endlocal
    echo [ERROR] JDK 17+ is required ^(class version 61.0^), but detected Java "%JAVA_VER_STR%" at "%JAVA_CMD%".
    echo [HINT]  Install JDK 17+ and set JAVA_HOME in ".env" ^(e.g. JAVA_HOME=D:\simple-oa\jdk-17.0.21.1+2^).
    goto :fail
)
endlocal
:after_java_ver_check

rem ---------------- 5. Defaults and directories ----------------
if not defined JAVA_OPTS set "JAVA_OPTS=-Xms512m -Xmx1024m -Dfile.encoding=UTF-8"
if not defined SERVER_PORT set "SERVER_PORT=8989"
if not defined DB_HOST set "DB_HOST=localhost"
if not defined DB_PORT set "DB_PORT=3306"
if not defined DB_NAME set "DB_NAME=simple_oa"
if not defined REDIS_HOST set "REDIS_HOST=localhost"
if not defined REDIS_PORT set "REDIS_PORT=6379"
if not defined REDIS_DATABASE set "REDIS_DATABASE=0"
if not defined FILE_UPLOAD_PATH set "FILE_UPLOAD_PATH=uploads"
if not defined LOG_PATH set "LOG_PATH=logs"
if not defined LOG_FILE set "LOG_FILE=%LOG_PATH%/simple-oa.log"

setlocal EnableDelayedExpansion
if not defined JWT_SECRET (
    echo [WARN] JWT_SECRET is empty in .env; falling back to development default!
) else if "!JWT_SECRET!"=="replace-with-a-strong-random-secret-key-at-least-32-bytes" (
    echo [WARN] JWT_SECRET is still using the placeholder from .env.example. Replace it in production!
)
endlocal

cd /d "%DEPLOY_DIR%"
if not exist "%FILE_UPLOAD_PATH%" (
    mkdir "%FILE_UPLOAD_PATH%" >nul 2>&1
)
if not exist "%LOG_PATH%" (
    mkdir "%LOG_PATH%" >nul 2>&1
)

set "CONFIG_DIR_URI=%CONFIG_DIR:\=/%"
set "CONFIG_URI=file:%CONFIG_DIR_URI%/"
set "LOG_CONFIG_ARG="
if exist "%CONFIG_DIR%\logback-spring.xml" (
    if not defined LOG_CONFIG (
        set "LOG_CONFIG_ARG=--logging.config=file:%CONFIG_DIR_URI%/logback-spring.xml"
    )
)
set "PROFILE_ARG="
if defined SPRING_PROFILES_ACTIVE (
    set "PROFILE_ARG=--spring.profiles.active=%SPRING_PROFILES_ACTIVE%"
)

echo ============================================================================
echo [INFO] Starting Simple OA Backend
echo [INFO] Java Cmd    : %JAVA_CMD% (%JAVA_VER_STR%)
echo [INFO] Deploy Dir  : %DEPLOY_DIR%
echo [INFO] App JAR     : %APP_JAR%
echo [INFO] Lib Dir     : %LIB_DIR%
echo [INFO] Config Dir  : %CONFIG_DIR%
echo [INFO] Log File    : %LOG_FILE%
echo [INFO] Server Port : %SERVER_PORT%
echo [INFO] Database    : %DB_HOST%:%DB_PORT%/%DB_NAME%
echo [INFO] Redis       : %REDIS_HOST%:%REDIS_PORT%/db%REDIS_DATABASE%
if defined SPRING_PROFILES_ACTIVE (
    echo [INFO] Profile     : %SPRING_PROFILES_ACTIVE%
) else (
    echo [INFO] Profile     : default
)
echo ============================================================================

if defined LOG_CONFIG_ARG (
    "%JAVA_CMD%" %JAVA_OPTS% -jar "%APP_JAR%" --spring.config.location="%CONFIG_URI%" "%LOG_CONFIG_ARG%" %PROFILE_ARG% %*
) else (
    "%JAVA_CMD%" %JAVA_OPTS% -jar "%APP_JAR%" --spring.config.location="%CONFIG_URI%" %PROFILE_ARG% %*
)
set "EXIT_CODE=%ERRORLEVEL%"

if not "%EXIT_CODE%"=="0" (
    echo [ERROR] Application exited with code %EXIT_CODE%.
    if "%IS_INTERACTIVE%"=="1" pause
    exit /b %EXIT_CODE%
)

exit /b 0

:apply_env_var
for /f "tokens=1" %%K in ("%_env_key%") do set "_env_key=%%K"
if not defined _env_key goto :eof
if "%_env_key:~0,1%"=="#" goto :eof
if not defined _env_val (
    set "%_env_key%="
    goto :eof
)
setlocal EnableDelayedExpansion
set _q="
if not "!_env_val:~1,1!"=="" if "!_env_val:~0,1!"=="!_q!" if "!_env_val:~-1!"=="!_q!" (
    endlocal
    set "%_env_key%=%_env_val:~1,-1%"
    goto :eof
)
endlocal
set "%_env_key%=%_env_val%"
goto :eof

:fail
if "%IS_INTERACTIVE%"=="1" pause
exit /b 1
