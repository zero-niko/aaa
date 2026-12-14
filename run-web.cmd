@echo off
setlocal
chcp 65001 >nul
cd /d "%~dp0"
call compile.cmd || exit /b 1
java -Dlibrary.openBrowser=true -Dfile.encoding=UTF-8 -cp "build;src/main/resources;lib/*" com.hznu.library.web.WebServer %*
exit /b %errorlevel%
