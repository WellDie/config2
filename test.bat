@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"
if not exist build\test-classes mkdir build\test-classes
(
  for %%F in (src\main\java\ru\mirea\cargograph\*.java) do echo %%F
  for %%F in (tests\*.java) do echo %%F
) > build\test-sources.txt
javac --release 17 -encoding UTF-8 -d build\test-classes @build\test-sources.txt
if errorlevel 1 exit /b 1
set "CARGOGRAPH_JAVA_ENCODING=-Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8"
java %CARGOGRAPH_JAVA_ENCODING% -cp build\test-classes ru.mirea.cargograph.TestSuite %*
exit /b %errorlevel%
