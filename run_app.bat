@echo off
echo ===================================================
echo   Attendi - Student Attendance Analysis System
echo ===================================================
echo.

cd /d "%~dp0"

echo [1/2] Starting Python FastAPI Backend on port 8000...
start "Attendi Backend" cmd /k "backend\venv\Scripts\python.exe -m uvicorn app.main:app --app-dir backend --host 127.0.0.1 --port 8000 --reload"

echo [2/2] Starting Vite React Frontend on port 5173...
start "Attendi Frontend" cmd /k "cd frontend && npm run dev"

echo.
echo ===================================================
echo   Attendi is launching!
echo   Frontend: http://localhost:5173
echo   Backend API: http://localhost:8000/docs
echo ===================================================
echo.
timeout /t 5 >nul
start http://localhost:5173
