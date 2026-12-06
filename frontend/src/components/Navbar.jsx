import React, { useState, useRef, useEffect } from 'react';
import { 
  BarChart3, 
  Upload, 
  Sparkles, 
  Sliders, 
  FileSpreadsheet,
  Search,
  X,
  User,
  Eye,
  Download,
  Flame,
  AlertTriangle
} from 'lucide-react';
import { getStudentPdfUrl } from '../services/api';

export default function Navbar({ 
  metadata, 
  threshold, 
  onThresholdChange, 
  onOpenUpload, 
  onLoadSample,
  loading,
  students = [],
  onSelectStudent
}) {
  const [searchQuery, setSearchQuery] = useState('');
  const [isSearchOpen, setIsSearchOpen] = useState(false);
  const searchRef = useRef(null);
  const inputRef = useRef(null);

  // Filter matching students by name, roll no, or enrollment
  const matchingStudents = searchQuery.trim() ? students.filter(s => {
    const q = searchQuery.toLowerCase().trim();
    return s.name.toLowerCase().includes(q) || 
           s.student_id.toLowerCase().includes(q) ||
           (s.enrollment_no && s.enrollment_no.toLowerCase().includes(q));
  }).slice(0, 8) : [];

  // Close search dropdown on click outside
  useEffect(() => {
    function handleClickOutside(e) {
      if (searchRef.current && !searchRef.current.contains(e.target)) {
        setIsSearchOpen(false);
      }
    }
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  // Keyboard shortcut '/' to focus search
  useEffect(() => {
    function handleKeyDown(e) {
      if (e.key === '/' && document.activeElement !== inputRef.current) {
        e.preventDefault();
        inputRef.current?.focus();
        setIsSearchOpen(true);
      }
      if (e.key === 'Escape') {
        setIsSearchOpen(false);
      }
    }
    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, []);

  const handleSelect = (studentId) => {
    if (onSelectStudent) {
      onSelectStudent(studentId);
    }
    setIsSearchOpen(false);
    setSearchQuery('');
  };

  return (
    <header className="bg-white border-b border-slate-200 sticky top-0 z-30 shadow-sm">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="flex items-center justify-between h-16 gap-4">
          
          {/* Logo & Title */}
          <div className="flex items-center space-x-3 flex-shrink-0">
            <div className="w-10 h-10 rounded-xl bg-gradient-to-tr from-sky-600 to-indigo-600 flex items-center justify-center text-white shadow-md">
              <BarChart3 className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center space-x-2">
                <span className="text-xl font-bold tracking-tight text-slate-900">Attendi</span>
                <span className="inline-flex items-center px-2 py-0.5 rounded text-xs font-semibold bg-sky-100 text-sky-800">
                  Teacher Portal
                </span>
              </div>
              <p className="text-xs text-slate-500 hidden lg:block">
                Student Attendance Analysis & Behavioral Intelligence
              </p>
            </div>
          </div>

          {/* Quick Search Student by Name */}
          <div className="relative flex-1 max-w-md hidden md:block" ref={searchRef}>
            <div className="relative">
              <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
              <input
                ref={inputRef}
                type="text"
                placeholder="Search student by name... (Press '/' to focus)"
                value={searchQuery}
                onChange={(e) => {
                  setSearchQuery(e.target.value);
                  setIsSearchOpen(true);
                }}
                onFocus={() => setIsSearchOpen(true)}
                className="w-full pl-10 pr-9 py-1.5 text-xs bg-slate-50 hover:bg-slate-100 focus:bg-white border border-slate-200 rounded-xl focus:ring-2 focus:ring-sky-500 focus:border-transparent focus:outline-none transition-all"
              />
              {searchQuery ? (
                <button
                  onClick={() => {
                    setSearchQuery('');
                    setIsSearchOpen(false);
                  }}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 p-0.5"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              ) : (
                <kbd className="hidden lg:inline-block absolute right-3 top-1/2 -translate-y-1/2 text-[10px] bg-slate-200 text-slate-500 px-1.5 py-0.5 rounded border border-slate-300 font-mono">
                  /
                </kbd>
              )}
            </div>

            {/* Search Dropdown Results */}
            {isSearchOpen && searchQuery.trim() && (
              <div className="absolute left-0 right-0 mt-1.5 bg-white rounded-2xl shadow-xl border border-slate-200 py-2 z-50 max-h-96 overflow-y-auto animate-in fade-in duration-150">
                <div className="px-3 py-1.5 border-b border-slate-100 text-[11px] font-semibold text-slate-400 flex items-center justify-between">
                  <span>Students matching "{searchQuery}"</span>
                  <span>{matchingStudents.length} results</span>
                </div>

                {matchingStudents.length === 0 ? (
                  <div className="p-4 text-center text-xs text-slate-400">
                    No student found matching "<span className="font-semibold text-slate-600">{searchQuery}</span>"
                  </div>
                ) : (
                  <div className="divide-y divide-slate-100">
                    {matchingStudents.map((s) => {
                      const isDef = s.attendance_pct < threshold;
                      const isCrit = s.risk_level === 'Critical';

                      return (
                        <div
                          key={s.student_id}
                          onClick={() => handleSelect(s.student_id)}
                          className="px-3.5 py-2.5 hover:bg-slate-50 flex items-center justify-between cursor-pointer transition-colors group"
                        >
                          <div className="flex items-center space-x-3">
                            <div className="w-8 h-8 rounded-full bg-slate-100 text-slate-700 flex items-center justify-center text-xs font-bold font-mono">
                              {s.student_id}
                            </div>
                            <div>
                              <p className="text-xs font-bold text-slate-900 group-hover:text-sky-600 transition-colors">
                                {s.name}
                              </p>
                              <p className="text-[11px] text-slate-400">
                                {s.grade_class} {s.enrollment_no && `• EN: ${s.enrollment_no}`} {s.parent_contact && `• 📞 ${s.parent_contact}`}
                              </p>
                            </div>
                          </div>

                          <div className="flex items-center space-x-2">
                            <span className={`text-[11px] font-bold px-2 py-0.5 rounded-full ${
                              isCrit ? 'bg-rose-100 text-rose-800' : isDef ? 'bg-amber-100 text-amber-800' : 'bg-emerald-100 text-emerald-800'
                            }`}>
                              {s.attendance_pct}%
                            </span>
                            <Eye className="w-3.5 h-3.5 text-slate-400 group-hover:text-sky-600" />
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>
            )}
          </div>

          {/* Action Controls */}
          <div className="flex items-center space-x-2.5 flex-shrink-0">
            
            {/* Threshold Selector */}
            <div className="flex items-center space-x-1.5 bg-slate-100 px-2.5 py-1.5 rounded-lg text-xs font-medium text-slate-700">
              <Sliders className="w-3.5 h-3.5 text-slate-500" />
              <span className="hidden sm:inline">Defaulter Target:</span>
              <select 
                value={threshold} 
                onChange={(e) => onThresholdChange(Number(e.target.value))}
                className="bg-white border border-slate-300 rounded px-1.5 py-0.5 font-semibold text-slate-800 focus:outline-none focus:ring-1 focus:ring-sky-500"
              >
                <option value={70}>70%</option>
                <option value={75}>75% (Std)</option>
                <option value={80}>80%</option>
                <option value={85}>85%</option>
              </select>
            </div>

            {/* Load Sample Button */}
            <button
              onClick={onLoadSample}
              disabled={loading}
              title="Load demo attendance sheet"
              className="inline-flex items-center px-3 py-1.5 text-xs font-medium rounded-lg text-slate-700 bg-white hover:bg-slate-100 border border-slate-200 shadow-sm transition-all"
            >
              <Sparkles className="w-3.5 h-3.5 mr-1.5 text-amber-500" />
              <span className="hidden sm:inline">Load Sample</span>
            </button>

            {/* Upload Excel Button */}
            <button
              onClick={onOpenUpload}
              className="inline-flex items-center px-3.5 py-1.5 text-xs font-semibold rounded-lg text-white bg-sky-600 hover:bg-sky-700 shadow-sm shadow-sky-200 transition-all"
            >
              <Upload className="w-3.5 h-3.5 mr-1.5" />
              Upload Excel
            </button>

          </div>

        </div>
      </div>
    </header>
  );
}
