# Attendi - Student Attendance Analysis System Launcher
Write-Host "===================================================" -ForegroundColor Cyan
Write-Host "  Attendi - Student Attendance Analysis System" -ForegroundColor Cyan
Write-Host "===================================================" -ForegroundColor Cyan

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $ScriptDir

Write-Host "`n[1/2] Starting Python FastAPI Backend on port 8000..." -ForegroundColor Green
Start-Process cmd -ArgumentList "/k backend\venv\Scripts\python.exe -m uvicorn app.main:app --app-dir backend --host 127.0.0.1 --port 8000 --reload"

Write-Host "[2/2] Starting Vite React Frontend on port 5173..." -ForegroundColor Green
Start-Process cmd -ArgumentList "/k cd frontend && npm run dev"

Write-Host "`nAttendi is running at http://localhost:5173" -ForegroundColor Yellow
Start-Sleep -Seconds 4
Start-Process "http://localhost:5173"
