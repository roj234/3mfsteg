@echo off
pushd %~dp0
setlocal enabledelayedexpansion
:start
if exist bin\env.cmd call bin\env.cmd
if not exist "%JAVA%" goto :findJava
:runFMD
if "%USE_OPENCONSOLE%" == "Y" (
start bin\OpenConsole "%JAVA%" -server -XX:+UseParallelGC -Xmx1G -ea -XX:+UnlockExperimentalVMOptions -XX:+EnableJVMCI -cp bin\MCMake.jar roj.asmx.launcher.EntryPoint roj.plugins.ci.FMD %*
) else (
"%JAVA%" -server -XX:+UseParallelGC -Xmx1G -ea -XX:+UnlockExperimentalVMOptions -XX:+EnableJVMCI -cp bin\MCMake.jar roj.asmx.launcher.EntryPoint roj.plugins.ci.FMD %*
pause
)
exit /b
:findJava
title 选择您的爪洼
set num=0

for %%i in ("%ProgramFiles%", "%ProgramFiles(x86)%", "D:", "E:", "F:", "%CD%") do call :findJavaInPathRecursive %%i

color 74
echo 输入序号以选择您心仪的爪洼运行时版本 (JDK17或更高)
echo 如果啥都没有请安装一个爪洼
set /a "num=%num%-1"
for /L %%i in (0,1,%num%) do (
	echo %%i. 版本 !JAVA%%i_V! 位置 !JAVA%%i!
)
:selectJava
for /F "tokens=2 delims=键" %%L in ('xcopy /w . 2^>nul') do set num=%%L
echo %num%
if "!JAVA%num%!"=="" (
	echo 输入错误
	goto :selectJava
)
echo set JAVA=!JAVA%num%:~1,-1!> bin\env.cmd

echo 您是否需要使用OpenConsole, 区分大小写, 键入Y启用.
for /F "tokens=2 delims=键" %%L in ('xcopy /w . 2^>nul') do set num=%%L
echo set USE_OPENCONOSOLE=%num%>> bin\env.cmd

goto :start
:findJavaInPathRecursive
set v=%1
for /D %%j in ("%v:~1,-1%\*") do (
	if exist %%j\bin\java.exe (
		call :tryCallJava "%%j\bin\java.exe"
	) else if exist %%j\jre\bin\java.exe (
		call :tryCallJava "%%j\jre\bin\java.exe"
	)
	if "%2" == "" call :findJavaInPathRecursive "%%j" y
)
goto :eof
:tryCallJava
%1 -version 2>"%TMP%\jv"
for /F "usebackq tokens=3" %%i in ("%TMP%\jv") do (
	call :addJava %1 %%i
	goto :eof
)
goto :eof
:addJava
set JAVA%num%=%1
set JAVA%num%_V=%2
set /a "num=%num%+1"
goto :eof
