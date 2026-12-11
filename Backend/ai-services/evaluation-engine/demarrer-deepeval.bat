@echo off
setlocal
title DeepEval - evaluation-engine (port 8190)
cd /d "%~dp0"

echo.
echo ===== DeepEval pour M4 =====
echo Dossier : %CD%

rem --- Le chemin doit etre court (Windows refuse les chemins trop longs) ---
set "P=%CD%"
if not "%P:~40,1%"=="" (
  echo.
  echo ATTENTION : ce dossier est dans un chemin trop long.
  echo Copie le dossier evaluation-engine dans C:\AAEL puis relance.
  pause
  exit /b 1
)

rem --- 1. Trouver Python ---
set "PYEXE="
set "PYARG="
if exist "%USERPROFILE%\anaconda3\python.exe" set "PYEXE=%USERPROFILE%\anaconda3\python.exe"
if not defined PYEXE if exist "%USERPROFILE%\miniconda3\python.exe" set "PYEXE=%USERPROFILE%\miniconda3\python.exe"
if not defined PYEXE if exist "%ProgramData%\anaconda3\python.exe" set "PYEXE=%ProgramData%\anaconda3\python.exe"
if not defined PYEXE (
  where py >nul 2>nul
  if not errorlevel 1 (
    set "PYEXE=py"
    set "PYARG=-3"
  )
)
if not defined PYEXE (
  echo.
  echo ERREUR : Python est introuvable sur ce PC.
  pause
  exit /b 1
)

rem --- 2. Premiere installation (une seule fois, peut durer 5 a 10 minutes) ---
if not exist ".venv\installe.ok" (
  echo.
  echo Premiere installation : creation de l'environnement Python...
  if not exist ".venv\Scripts\python.exe" (
    "%PYEXE%" %PYARG% -m venv .venv
    if errorlevel 1 (
      echo ERREUR : creation de l'environnement impossible.
      pause
      exit /b 1
    )
  )
  echo Installation de DeepEval et des autres paquets ^(patiente, ne ferme pas^)...
  ".venv\Scripts\python.exe" -m pip install -r requirements.txt
  if errorlevel 1 (
    echo.
    echo ERREUR : l'installation a echoue. Envoie une capture de ce message.
    pause
    exit /b 1
  )
  echo ok> ".venv\installe.ok"
)

rem --- 3. Promptfoo (tests de securite), une seule fois ---
if not exist "node_modules" (
  where npm >nul 2>nul
  if errorlevel 1 (
    echo Node.js absent : Promptfoo ne sera pas installe ^(DeepEval marche quand meme^).
  ) else (
    echo Installation de Promptfoo...
    call npm install
  )
)

rem --- 4. Cle Gemini (jamais ecrite dans un fichier) ---
echo.
echo Colle ta cle Gemini ^(clic droit pour coller^), puis appuie sur Entree.
set /p GOOGLE_API_KEY=Cle Gemini : 
set JUDGE_PROVIDER=gemini
set JUDGE_MODEL=gemini-3.5-flash-lite

cls
echo Demarrage de DeepEval sur http://localhost:8190 ...
echo Compte environ 1 minute. Laisse cette fenetre OUVERTE pendant la demo.
echo.
".venv\Scripts\python.exe" -m uvicorn app.main:app --port 8190
echo.
echo Le service s'est arrete.
pause
