import React, { useState } from 'react';
import { 
  Search, 
  Filter, 
  Download, 
  Eye, 
  Flame, 
  AlertTriangle, 
  CheckCircle, 
  FileText,
  User,
  Phone,
  MessageSquare,
  X
} from 'lucide-react';
import { getStudentPdfUrl, getDefaultersZipUrl } from '../services/api';

// Helper to highlight matching query text in student name
function highlightMatch(text, query) {
  if (!query || !text) return text;
  const parts = text.split(new RegExp(`(${query.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')})`, 'gi'));
  return parts.map((part, index) => 
    part.toLowerCase() === query.toLowerCase() ? (
      <mark key={index} className="bg-amber-200 text-slate-900 font-extrabold rounded-xs px-0.5">
        {part}
      </mark>
    ) : (
      part
    )
  );
}

export default function StudentDirectoryTab({ 
  analytics, 
  threshold, 
  onSelectStudent 
}) {
  if (!analytics) return null;

  const { students, defaulters } = analytics;
  const [search, setSearch] = useState('');
  const [filterMode, setFilterMode] = useState('all');

  const filteredStudents = students.filter(s => {
    const term = search.toLowerCase().trim();
    const matchesSearch = !term || 
                          s.name.toLowerCase().includes(term) || 
                          s.student_id.toLowerCase().includes(term) ||
                          (s.enrollment_no && s.enrollment_no.toLowerCase().includes(term)) ||
                          (s.parent_contact && s.parent_contact.includes(term));
    if (!matchesSearch) return false;

    if (filterMode === 'defaulters') return s.attendance_pct < threshold;
    if (filterMode === 'critical') return s.risk_level === 'Critical';
    if (filterMode === 'healthy') return s.attendance_pct >= threshold;
    if (filterMode === 'streak') return s.consecutive_absent_streak >= 2;
    return true;
  });

  return (
    <div className="space-y-6 animate-in fade-in duration-200">
      
      {/* Action & Filter Bar */}
      <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        
        {/* Search Student by Name Input */}
        <div className="relative flex-1 max-w-md">
          <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            placeholder="Search student by name (e.g. Alhat, Arjun, Sneha)..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            className="w-full pl-10 pr-9 py-2 text-xs border border-slate-300 rounded-xl focus:ring-2 focus:ring-sky-500 focus:outline-none"
          />
          {search && (
            <button
              onClick={() => setSearch('')}
              className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 p-0.5"
            >
              <X className="w-3.5 h-3.5" />
            </button>
          )}
        </div>

        {/* Filter Chips */}
        <div className="flex flex-wrap items-center gap-1.5">
          <button
            onClick={() => setFilterMode('all')}
            className={`px-3 py-1.5 text-xs font-semibold rounded-lg transition-all ${
              filterMode === 'all' 
                ? 'bg-slate-900 text-white shadow-sm' 
                : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
            }`}
          >
            All ({students.length})
          </button>
          
          <button
            onClick={() => setFilterMode('defaulters')}
            className={`px-3 py-1.5 text-xs font-semibold rounded-lg transition-all flex items-center space-x-1 ${
              filterMode === 'defaulters' 
                ? 'bg-amber-600 text-white shadow-sm' 
                : 'bg-amber-50 text-amber-800 hover:bg-amber-100'
            }`}
          >
            <AlertTriangle className="w-3 h-3 mr-1" />
            <span>Defaulters &lt;{threshold}% ({defaulters.length})</span>
          </button>

          <button
            onClick={() => setFilterMode('critical')}
            className={`px-3 py-1.5 text-xs font-semibold rounded-lg transition-all ${
              filterMode === 'critical' 
                ? 'bg-rose-600 text-white shadow-sm' 
                : 'bg-rose-50 text-rose-800 hover:bg-rose-100'
            }`}
          >
            Critical &lt;65% ({students.filter(s => s.risk_level === 'Critical').length})
          </button>

          <button
            onClick={() => setFilterMode('streak')}
            className={`px-3 py-1.5 text-xs font-semibold rounded-lg transition-all ${
              filterMode === 'streak' 
                ? 'bg-orange-600 text-white shadow-sm' 
                : 'bg-orange-50 text-orange-800 hover:bg-orange-100'
            }`}
          >
            🔥 Streaks ({students.filter(s => s.consecutive_absent_streak >= 2).length})
          </button>
        </div>

        {/* Batch ZIP Export Button */}
        {defaulters.length > 0 && (
          <a
            href={getDefaultersZipUrl(threshold)}
            download
            className="inline-flex items-center px-3.5 py-2 text-xs font-bold text-white bg-rose-600 hover:bg-rose-700 rounded-xl shadow-sm shadow-rose-200 transition-all flex-shrink-0"
          >
            <Download className="w-3.5 h-3.5 mr-1.5" />
            Download Defaulters ZIP ({defaulters.length})
          </a>
        )}

      </div>

      {/* Active Search Filter Banner */}
      {search.trim() && (
        <div className="flex items-center justify-between px-4 py-2 bg-sky-50 border border-sky-200 rounded-xl text-xs text-sky-900">
          <span>
            Found <b>{filteredStudents.length}</b> student{filteredStudents.length !== 1 ? 's' : ''} matching "<b>{search}</b>"
          </span>
          <button
            onClick={() => setSearch('')}
            className="font-semibold text-sky-700 hover:text-sky-900 hover:underline"
          >
            Clear search
          </button>
        </div>
      )}

      {/* Students Directory Table */}
      <div className="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="bg-slate-50 border-b border-slate-200 text-[11px] font-bold text-slate-500 uppercase tracking-wider">
                <th className="py-3 px-5">Roll</th>
                <th className="py-3 px-5">Student & Enrollment</th>
                <th className="py-3 px-4">Division</th>
                <th className="py-3 px-4">Parents Contact</th>
                <th className="py-3 px-4">Attendance Rate</th>
                <th className="py-3 px-4">Attended / Total</th>
                <th className="py-3 px-4">Absence Hotspot</th>
                <th className="py-3 px-5 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-xs text-slate-700 font-medium">
              {filteredStudents.length === 0 ? (
                <tr>
                  <td colSpan={8} className="py-10 text-center text-slate-400">
                    <User className="w-8 h-8 text-slate-300 mx-auto mb-2" />
                    <p className="font-semibold text-slate-600">No students found matching your search.</p>
                    <p className="text-[11px] text-slate-400 mt-0.5">Try searching with a different first name or last name.</p>
                  </td>
                </tr>
              ) : (
                filteredStudents.map((s) => {
                  const isDef = s.attendance_pct < threshold;
                  const isCrit = s.risk_level === 'Critical';

                  return (
                    <tr key={s.student_id} className="hover:bg-slate-50 transition-colors">
                      <td className="py-3.5 px-5 font-bold text-slate-900">
                        <span className="font-mono bg-slate-100 px-2 py-1 rounded text-slate-700">
                          {s.student_id}
                        </span>
                      </td>

                      <td className="py-3.5 px-5 font-bold text-slate-900">
                        <div>
                          <button
                            onClick={() => onSelectStudent(s.student_id)}
                            className="hover:text-sky-600 text-left font-bold"
                          >
                            {highlightMatch(s.name, search.trim())}
                          </button>
                          {s.enrollment_no && s.enrollment_no !== s.student_id && (
                            <p className="text-[10px] text-slate-400 font-mono font-normal">
                              EN: {highlightMatch(s.enrollment_no, search.trim())}
                            </p>
                          )}
                        </div>
                      </td>

                      <td className="py-3.5 px-4 text-slate-600">{s.grade_class}</td>

                      <td className="py-3.5 px-4">
                        {s.parent_contact ? (
                          <div className="flex items-center space-x-1.5">
                            <a
                              href={`tel:${s.parent_contact}`}
                              title={`Call ${s.parent_contact}`}
                              className="text-slate-700 hover:text-sky-600 font-mono text-[11px] flex items-center space-x-1"
                            >
                              <Phone className="w-3 h-3 text-slate-400" />
                              <span>{s.parent_contact}</span>
                            </a>
                            <a
                              href={`https://wa.me/91${s.parent_contact.replace(/\D/g, '')}?text=Dear%20Parent,%20this%20is%20regarding%20the%20attendance%20of%20${encodeURIComponent(s.name)}%20(Current:%20${s.attendance_pct}%25).`}
                              target="_blank"
                              rel="noreferrer"
                              title="Send WhatsApp notice"
                              className="p-1 rounded bg-emerald-50 text-emerald-600 hover:bg-emerald-100 transition-colors"
                            >
                              <MessageSquare className="w-3 h-3" />
                            </a>
                          </div>
                        ) : (
                          <span className="text-slate-400 text-[11px]">-</span>
                        )}
                      </td>

                      <td className="py-3.5 px-4">
                        <div className="flex items-center space-x-2">
                          <div className="w-16 bg-slate-100 h-2 rounded-full overflow-hidden">
                            <div 
                              className={`h-full rounded-full ${
                                isCrit ? 'bg-rose-500' : isDef ? 'bg-amber-500' : 'bg-emerald-500'
                              }`}
                              style={{ width: `${s.attendance_pct}%` }}
                            />
                          </div>
                          <span className={`font-bold ${
                            isCrit ? 'text-rose-600' : isDef ? 'text-amber-700' : 'text-emerald-700'
                          }`}>
                            {s.attendance_pct}%
                          </span>
                        </div>
                      </td>

                      <td className="py-3.5 px-4 text-slate-600">
                        <span className="text-emerald-600 font-semibold">{s.attended_sessions}</span>
                        <span className="text-slate-400"> / {s.total_sessions}</span>
                      </td>

                      <td className="py-3.5 px-4 text-slate-500 text-[11px]">
                        {s.primary_absent_subject ? (
                          <div>
                            <span className="font-semibold text-slate-800">{s.primary_absent_subject}</span>
                            {s.consecutive_absent_streak >= 2 && (
                              <span className="ml-1 text-[10px] font-bold text-amber-600">
                                🔥 {s.consecutive_absent_streak}d
                              </span>
                            )}
                          </div>
                        ) : (
                          <span className="text-emerald-600">Consistent</span>
                        )}
                      </td>

                      <td className="py-3.5 px-5 text-right">
                        <div className="flex items-center justify-end space-x-1.5">
                          <button
                            onClick={() => onSelectStudent(s.student_id)}
                            className="inline-flex items-center px-2.5 py-1 text-xs font-semibold text-slate-700 bg-white border border-slate-200 rounded-lg hover:bg-slate-100 transition-colors"
                            title="View Full Student Analysis"
                          >
                            <Eye className="w-3 h-3 mr-1 text-slate-500" />
                            Analyze
                          </button>

                          <a
                            href={getStudentPdfUrl(s.student_id, threshold)}
                            download
                            className="inline-flex items-center px-2.5 py-1 text-xs font-semibold text-rose-700 bg-rose-50 border border-rose-200 rounded-lg hover:bg-rose-100 transition-colors"
                            title="Download Official Parent Notice PDF"
                          >
                            <Download className="w-3 h-3 mr-1 text-rose-600" />
                            Parent PDF
                          </a>
                        </div>
                      </td>

                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
      </div>

    </div>
  );
}
