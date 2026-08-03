@echo off
setlocal

set "JAVA_HOME=C:\Program Files\Java\jdk-25+25"
cd /d C:\Workspace\gordion\PolygonWallpaperCreator
mvn clean javafx:run

endlocal