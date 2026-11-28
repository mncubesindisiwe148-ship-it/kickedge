@echo off
rem Builds KickEdge as a Windows app: dist\KickEdge\KickEdge.exe
rem Needs on PATH: Node.js, Java 21 JDK (includes jpackage), Maven.
setlocal
cd /d "%~dp0"

echo === 1/4 Building the website ===
cd frontend
call npm install || goto :fail
call npm run build || goto :fail
cd ..

echo === 2/4 Copying the website into the server ===
if exist backend\src\main\resources\static rmdir /s /q backend\src\main\resources\static
mkdir backend\src\main\resources\static
xcopy /e /i /y frontend\dist\kickedge-web\browser backend\src\main\resources\static >nul || goto :fail

echo === 3/4 Building the server (runs the tests) ===
cd backend
call mvn -B package || goto :fail
cd ..

echo === 4/4 Making the .exe ===
if exist build\input rmdir /s /q build\input
mkdir build\input
copy backend\target\kickedge-api-1.0.0.jar build\input\ >nul || goto :fail
if exist dist\KickEdge rmdir /s /q dist\KickEdge
jpackage --type app-image --name KickEdge --input build\input --main-jar kickedge-api-1.0.0.jar ^
  --main-class org.springframework.boot.loader.launch.JarLauncher ^
  --java-options "-Dspring.profiles.active=personal" --win-console --dest dist || goto :fail

echo.
echo Done. Run dist\KickEdge\KickEdge.exe
echo Sign in with admin@kickedge.local / ChangeMe-Now-12345
exit /b 0

:fail
echo.
echo BUILD FAILED - see the messages above.
exit /b 1
