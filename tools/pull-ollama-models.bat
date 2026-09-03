@echo off
setlocal enabledelayedexpansion
chcp 65001 >nul

set "OLLAMA=%LOCALAPPDATA%\Programs\Ollama\ollama.exe"
if not exist "%OLLAMA%" set "OLLAMA=C:\Users\35569\AppData\Local\Programs\Ollama\ollama.exe"

echo ============================================
echo  TDS M5 - Ollama model pull
echo  1. nomic-embed-text   (~274 MB)  embedding
echo  2. qwen2.5:7b-instruct (~4.7 GB) LLM
echo ============================================
echo.

echo [0/3] Checking Ollama service on 11434 ...
curl -s -m 3 http://localhost:11434/api/tags >nul 2>&1
if errorlevel 1 (
    echo.
    echo [ERROR] Ollama is NOT running.
    echo Open another CMD window and run:  ollama serve
    echo Then run this script again.
    pause
    exit /b 1
)
echo        Ollama is up.
echo.

echo [1/3] Pulling nomic-embed-text ^(~274 MB^) ...
"%OLLAMA%" pull nomic-embed-text
if errorlevel 1 goto fail

echo.
echo [2/3] Pulling qwen2.5:7b-instruct ^(~4.7 GB, this takes a while^) ...
"%OLLAMA%" pull qwen2.5:7b-instruct
if errorlevel 1 goto fail

echo.
echo [3/3] Smoke test ...
"%OLLAMA%" run qwen2.5:7b-instruct "say ok" 

echo.
echo ============================================
echo  Done. Installed models:
"%OLLAMA%" list
echo ============================================
pause
exit /b 0

:fail
echo.
echo [ERROR] Pull failed. Check network / disk space and retry.
pause
exit /b 1
