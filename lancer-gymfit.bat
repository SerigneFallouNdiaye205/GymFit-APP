@echo off
rem Lanceur GymFit : nettoyage puis demarrage de l'application JavaFX.
rem Equivalent de :  mvn clean javafx:run  (avec un espace entre les deux !)
cd /d "%~dp0"
call mvn clean javafx:run %*
