@echo off
rem Fabrique l'APK d'OHealth patche et signe, dans ce dossier.
rem   fabriquer-apk.cmd                 remplace OHealth (le desinstaller avant)
rem   fabriquer-apk.cmd copie           copie installee a cote d'OHealth
rem   fabriquer-apk.cmd copie journal   copie avec le journal de diagnostic (Telechargements\OHealth-journal)
rem L'APKM d'OHealth (APKMirror) est pris dans ce dossier ; on peut aussi donner son chemin,
rem ou glisser un APKM sur ce fichier.
setlocal
set "APKM="
set "COPIE="
set "JOURNAL="
for %%A in (%*) do (
  if /i "%%~A"=="copie" (
    set "COPIE=-Pcopie"
  ) else if /i "%%~A"=="journal" (
    set "JOURNAL=-Pjournal"
  ) else (
    set APKM="-Papkm=%%~fA"
  )
)

rem Les sorties de compilation vont hors de ce dossier (voir build.gradle.kts).
set "OHEALTH_PATCHS_BUILD=%USERPROFILE%\.ohealth-patchs\build"

call "%~dp0gradlew.bat" -p "%~dp0." --project-cache-dir "%USERPROFILE%\.ohealth-patchs\gradle-projet" fabriquerApk %APKM% %COPIE% %JOURNAL% --console=plain
set "CODE=%ERRORLEVEL%"
pause
exit /b %CODE%
