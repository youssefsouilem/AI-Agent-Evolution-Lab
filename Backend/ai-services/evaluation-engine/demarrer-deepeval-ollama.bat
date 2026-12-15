@echo off
setlocal
title DeepEval + Ollama - evaluation-engine (port 8190)
cd /d "%~dp0"

echo.
echo ===== DeepEval pour M4 (juge local Ollama) =====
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

rem --- 4. Juge local Ollama (aucune cle API) ---
set "OLLAMA_EXE="
where ollama >nul 2>nul
if not errorlevel 1 set "OLLAMA_EXE=ollama"
if not defined OLLAMA_EXE if exist "%LOCALAPPDATA%\Programs\Ollama\ollama.exe" set "OLLAMA_EXE=%LOCALAPPDATA%\Programs\Ollama\ollama.exe"
if not defined OLLAMA_EXE (
  echo.
  echo ERREUR : Ollama est introuvable. Installe-le depuis https://ollama.com/download puis relance.
  pause
  exit /b 1
)
set JUDGE_PROVIDER=ollama
set JUDGE_MODEL=llama3.1:8b
set OLLAMA_BASE_URL=http://localhost:11434
echo.
echo Telechargement du modele %JUDGE_MODEL% ^(une seule fois, environ 5 Go, patiente^)...
"%OLLAMA_EXE%" pull %JUDGE_MODEL%
if errorlevel 1 (
  echo.
  echo ERREUR : le modele n'a pas pu etre telecharge. Verifie que la fenetre Ollama est ouverte et que tu as internet.
  pause
  exit /b 1
)

cls
echo Demarrage de DeepEval sur http://localhost:8190 ...
echo Compte environ 1 minute. Laisse cette fenetre OUVERTE pendant la demo.
echo.
".venv\Scripts\python.exe" -m uvicorn app.main:app --port 8190
echo.
echo Le service s'est arrete.
pause
