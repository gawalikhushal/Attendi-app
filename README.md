# Attendi - Student Attendance Analysis System

A modern, comprehensive web application built for teachers and academic coordinators to analyze student attendance data from Excel/CSV files, discover behavioral patterns (such as subject-wise attendance dips, period/hour bunking heatmaps, and day-of-week trends), generate weekly and monthly class reports, and produce official parent notification PDFs with parent signature slips.

---

## 🌟 Key Features

### 1. Multi-Format Excel & CSV Parser
- **Detailed Period Log Format**: Supports standard log columns: Date, Roll No / Student ID, Name, Class, Subject, Period/Hour, and Attendance Status (`P`, `A`, `L`, `Present`, `Absent`, etc.).
- **Timetable Matrix Format**: Supports spreadsheets where rows are students and columns are dates/periods (e.g. `2026-03-01 Period 1 (Math)`).
- **Sample Templates**: 1-click downloads for clean `.xlsx` templates.

### 2. Behavioral Intelligence & Pattern Detective
- **Period / Hourly Leaving Analysis**: Pinpoints exactly which hours students leave or skip classes (e.g. Period 5 after lunch or early morning Period 1).
- **Day-of-Week Absenteeism Curve**: Detects recurring weekly spikes (e.g. Friday slump or Monday blues).
- **Partial-Day Bunking**: Identifies students who attended morning roll-call but went missing during afternoon classes.
- **Consecutive Streak Detection**: Tracks students with active 2, 3, or more consecutive missed days.

### 3. Teacher Action Center & Defaulter Tracking
- Instant identification of students below target attendance (e.g. < 75% or custom threshold).
- Tiers: Critical (< 65%), Warning (65-75%), and Healthy (≥ 75%).
- Automated calculation of classes required to reach compliance.

### 4. Official Individual Parent PDF Reports
- Printable, formal institutional letterhead.
- Visual attendance summary cards, key statistics, and subject-wise ledger.
- Behavioral flags (e.g. "70% of absences occur during Friday afternoon periods").
- Official Teacher Remarks & Parent Acknowledgement / Signature tear-off slip at the bottom.
- **Batch Export**: Download a ZIP archive containing all defaulter parent notices in 1 click.

### 5. Class-Wide Periodic Reports
- **Weekly Progress**: Week-by-week attendance % progression chart and aggregate ledger.
- **Monthly Summary**: Month-over-month comparisons.
- **CSV Export**: Export periodic reports for academic records.

### 6. Google Sheets Live Sync
- Direct connection to live Google Sheets via shareable links.
- Instant refresh without re-uploading spreadsheets.

---

## 🚀 Quick Start Guide

### Prerequisites
- Python 3.10+ (Python 3.13 tested)
- Node.js 18+ (Node.js 24 tested)

### Running on Windows
Simply double-click:
```bash
run_app.bat
```
Or run in PowerShell:
```powershell
.\run_app.ps1
```
This automatically launches both the FastAPI backend on port `8000` and Vite React frontend on port `5173`, opening your default browser to `http://localhost:5173`.

### Manual Startup

#### 1. Backend
```bash
cd backend
# Create and activate virtual environment
python -m venv venv
venv\Scripts\activate

# Install dependencies
pip install -r requirements.txt

# Run server
uvicorn app.main:app --reload --port 8000
```

#### 2. Frontend
```bash
cd frontend
npm install
npm run dev
```

Visit: `http://localhost:5173`

---

## 📁 Project Structure

```
Attendi - Student Attendance Analysis system/
├── backend/
│   ├── app/
│   │   ├── main.py              # FastAPI server & endpoints
│   │   ├── parser.py            # Intelligent Excel & CSV attendance parser
│   │   ├── analytics.py         # Behavioral & statistical analytics engine
│   │   ├── pdf_generator.py     # ReportLab parent notification PDF generator
│   │   ├── sample_data.py       # Realistic student behavior generator
│   │   ├── google_sheets.py     # Google Sheets live sync handler
│   │   └── models.py            # Pydantic data schemas
│   ├── requirements.txt         # Python dependencies
│   ├── create_samples.py        # Generates sample Excel files
│   └── test_backend.py          # Backend test verification suite
├── frontend/
│   ├── src/
│   │   ├── components/
│   │   │   ├── Navbar.jsx               # Header & active dataset status
│   │   │   ├── UploadModal.jsx          # Drag-and-drop Excel upload
│   │   │   ├── OverviewTab.jsx          # Executive dashboard & defaulter alerts
│   │   │   ├── SubjectTab.jsx           # Subject comparison & insights
│   │   │   ├── PatternDetectiveTab.jsx  # Hourly bunking, day trends & streaks
│   │   │   ├── WeeklyMonthlyTab.jsx     # Periodic reports & CSV export
│   │   │   ├── StudentDirectoryTab.jsx  # Student directory & 1-click PDF actions
│   │   │   ├── StudentDetailModal.jsx   # In-depth student drilldown modal
│   │   │   └── GoogleSheetsTab.jsx      # Google Sheets live sync
│   │   ├── services/
│   │   │   └── api.js                   # Backend API client
│   │   ├── App.jsx
│   │   ├── index.css
│   │   └── main.jsx
│   ├── package.json
│   ├── tailwind.config.js
│   └── vite.config.js
├── sample_data/
│   ├── sample_attendance_detailed_log.xlsx
│   └── sample_attendance_matrix.xlsx
├── run_app.bat                  # One-click Windows runner
├── run_app.ps1                  # PowerShell runner
└── README.md
```
