@echo off
setlocal
cd /d "%~dp0"
if not exist build mkdir build
if not exist build exit /b 1
setlocal EnableDelayedExpansion
(for /r src\main\java %%F in (*.java) do (
    set "file=%%~fF"
    set "rel=!file:*\src\main\java\=!"
    echo "src/main/java/!rel:\=/!"
)) > build\sources.txt
javac -J-Dfile.encoding=UTF-8 --release 17 -encoding UTF-8 -d build -cp "lib/*" @build\sources.txt
exit /b %errorlevel%
