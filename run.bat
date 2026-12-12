@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"
if not exist build\classes mkdir build\classes
(
  for %%F in (src\main\java\ru\mirea\cargograph\*.java) do echo %%F
) > build\sources.txt
javac --release 17 -encoding UTF-8 -d build\classes @build\sources.txt
if errorlevel 1 exit /b 1
set "CARGOGRAPH_JAVA_ENCODING=-Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8"
java %CARGOGRAPH_JAVA_ENCODING% -cp build\classes ru.mirea.cargograph.Main %*
exit /b %errorlevel%
