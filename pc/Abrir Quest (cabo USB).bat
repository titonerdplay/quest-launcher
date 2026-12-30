@echo off
chcp 65001 >nul
cd /d "%~dp0"
set "ADB=adb"
where adb >nul 2>nul && goto conectar
set "ADB=%~dp0platform-tools\adb.exe"
if exist "%ADB%" goto conectar
echo Baixando a ferramenta oficial do Google (platform-tools), so na primeira vez...
powershell -NoProfile -Command "$ErrorActionPreference='Stop'; Invoke-WebRequest 'https://dl.google.com/android/repository/platform-tools-latest-windows.zip' -OutFile 'pt.zip'; Expand-Archive 'pt.zip' -DestinationPath '.' -Force; Remove-Item 'pt.zip'"
if errorlevel 1 ( echo Nao consegui baixar. & pause & exit /b 1 )
:conectar
echo Ligue o cabo, abra o launcher no Quest e toque em Permitir, se ele perguntar.
"%ADB%" wait-for-usb-device
"%ADB%" -d forward tcp:8080 tcp:8080
if errorlevel 1 ( echo Falhou. Confira o modo desenvolvedor e o cabo. & pause & exit /b 1 )
start http://localhost:8080
echo Pronto. Pode fechar esta janela.
pause
