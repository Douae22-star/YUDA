@echo off
rem Cree l application YUDA (dist\YUDA\YUDA.exe) avec son icone, a partir de client\target\client.jar.
rem A relancer apres chaque "package" Maven pour mettre l application a jour.
cd /d "%~dp0"
if not exist client\target\client.jar (
    echo client\target\client.jar introuvable : lancez d abord clean puis package dans Maven.
    pause
    exit /b 1
)
rem On efface seulement les dossiers crees par ce script
if exist dist\YUDA rmdir /s /q dist\YUDA
if exist livraison rmdir /s /q livraison
mkdir livraison
copy client\target\client.jar livraison\ >nul
echo Creation de l application YUDA (1 a 2 minutes)...
jpackage --type app-image --name YUDA --input livraison --main-jar client.jar --main-class ma.ensi.messagerie.client.Launcher --icon yuda.ico --dest dist --app-version 1.0 --vendor "ENSI Tanger"
if errorlevel 1 (
    echo ERREUR pendant la creation : envoyez une capture de cette fenetre.
    pause
    exit /b 1
)
rmdir /s /q livraison
echo.
echo Application creee : dist\YUDA\YUDA.exe
pause
