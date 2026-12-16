@echo off
rem Compile le paquet de patchs (.mpp) pour Morphe Manager ou Morphe Desktop, apres les tests.
rem Le test sur le vrai OHealth utilise l'APKM range dans ce dossier (ou la variable OHEALTH_APK).
setlocal
set "OHEALTH_PATCHS_BUILD=%USERPROFILE%\.ohealth-patchs\build"
cd /d "%~dp0"
call "%~dp0gradlew.bat" --project-cache-dir "%USERPROFILE%\.ohealth-patchs\gradle-projet" test buildAndroid --console=plain
set "CODE=%ERRORLEVEL%"
if "%CODE%"=="0" echo Paquet de patchs : %OHEALTH_PATCHS_BUILD%\patches\libs\
pause
exit /b %CODE%
