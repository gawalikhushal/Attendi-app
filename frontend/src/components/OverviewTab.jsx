import React, { useState } from 'react';
import { 
  Users, 
  Percent, 
  AlertTriangle, 
  ShieldAlert, 
  Calendar, 
  Download, 
  TrendingUp, 
  TrendingDown, 
  Award, 
  ArrowRight,
  Sparkles,
  BookOpen,
  Search,
  X,
  Eye,
  Phone,
  UserCheck
} from 'lucide-react';
import { 
  BarChart, 
  Bar, 
  XAxis, 
  YAxis, 
  CartesianGrid, 
  Tooltip, 
  ResponsiveContainer, 
  Cell,
  PieChart,
  Pie,
  Legend
} from 'recharts';
import { getDefaultersZipUrl, getStudentPdfUrl } from '../services/api';

export default function OverviewTab({ 
  analytics, 
  threshold, 
  onSelectStudent, 
  onGoToTab 
}) {
  if (!analytics) return null;

  const { overview, students, defaulters, subjects } = analytics;
  const [quickSearch, setQuickSearch] = useState('');

  // Pie chart data for student distribution
  const riskData = [
    { name: 'Healthy (≥75%)', value: overview.good_standing_count, color: '#10B981' },
    { name: `Warning (65-${threshold}%)`, value: overview.warning_count, color: '#F59E0B' },
    { name: 'Critical (<65%)', value: students.filter(s => s.risk_level === 'Critical').length, color: '#EF4444' }
  ].filter(d => d.value > 0);

  // Top 5 and Bottom 5 students
  const topStudents = [...students].sort((a, b) => b.attendance_pct - a.attendance_pct).slice(0, 5);
  const bottomStudents = [...students].sort((a, b) => a.attendance_pct - b.attendance_pct).slice(0, 5);

  // Quick search results
  const searchedStudents = quickSearch.trim() ? students.filter(s => {
    const q = quickSearch.toLowerCase().trim();
    return s.name.toLowerCase().includes(q) || 
           s.student_id.toLowerCase().includes(q) ||
           (s.enrollment_no && s.enrollment_no.toLowerCase().includes(q));
  }) : [];

  return (
    <div className="space-y-6 animate-in fade-in duration-200">
      
      {/* KPI Cards Row */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        
        {/* Overall Attendance */}
        <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm relative overflow-hidden">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">Overall Attendance</span>
            <div className={`p-2 rounded-xl ${
              overview.overall_attendance_pct >= threshold ? 'bg-emerald-50 text-emerald-600' : 'bg-amber-50 text-amber-600'
            }`}>
              <Percent className="w-5 h-5" />
            </div>
          </div>
          <div className="mt-3 flex items-baseline space-x-2">
            <span className="text-3xl font-extrabold text-slate-900">{overview.overall_attendance_pct}%</span>
            <span className={`text-xs font-semibold px-2 py-0.5 rounded-full ${
              overview.overall_attendance_pct >= threshold 
                ? 'bg-emerald-100 text-emerald-800' 
                : 'bg-amber-100 text-amber-800'
            }`}>
              {overview.overall_attendance_pct >= threshold ? 'Target Met' : 'Below Target'}
            </span>
          </div>
          <div className="w-full bg-slate-100 h-2 rounded-full mt-3 overflow-hidden">
            <div 
              className={`h-full rounded-full transition-all duration-500 ${
                overview.overall_attendance_pct >= threshold ? 'bg-emerald-500' : 'bg-amber-500'
              }`}
              style={{ width: `${Math.min(100, overview.overall_attendance_pct)}%` }}
            />
          </div>
          <p className="text-[11px] text-slate-400 mt-2">
            Target threshold: <span className="font-semibold text-slate-600">{threshold}%</span>
          </p>
        </div>

        {/* Total Students */}
        <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">Total Enrolled</span>
            <div className="p-2 rounded-xl bg-sky-50 text-sky-600">
              <Users className="w-5 h-5" />
            </div>
          </div>
          <div className="mt-3 flex items-baseline space-x-2">
            <span className="text-3xl font-extrabold text-slate-900">{overview.total_students}</span>
            <span className="text-xs text-slate-500">students analyzed</span>
          </div>
          <p className="text-xs text-slate-500 mt-3 flex items-center space-x-1">
            <BookOpen className="w-3.5 h-3.5 text-slate-400" />
            <span>{overview.subjects_count} subjects • {overview.total_records} attendance entries</span>
          </p>
          <p className="text-[11px] text-slate-400 mt-1">
            Range: {overview.date_range_start} to {overview.date_range_end}
          </p>
        </div>

        {/* Defaulters (< Threshold) */}
        <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">Defaulters (&lt;{threshold}%)</span>
            <div className="p-2 rounded-xl bg-amber-50 text-amber-600">
              <AlertTriangle className="w-5 h-5" />
            </div>
          </div>
          <div className="mt-3 flex items-baseline space-x-2">
            <span className="text-3xl font-extrabold text-amber-600">{overview.defaulters_count}</span>
            <span className="text-xs text-slate-500">
              ({((overview.defaulters_count / overview.total_students) * 100).toFixed(0)}% of class)
            </span>
          </div>
          <button
            onClick={() => onGoToTab('students')}
            className="mt-3 text-xs font-semibold text-amber-700 hover:text-amber-800 inline-flex items-center space-x-1"
          >
            <span>Review Defaulters List</span>
            <ArrowRight className="w-3.5 h-3.5" />
          </button>
        </div>

        {/* Critical Risk (<65%) */}
        <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">Critical Risk (&lt;65%)</span>
            <div className="p-2 rounded-xl bg-rose-50 text-rose-600">
              <ShieldAlert className="w-5 h-5" />
            </div>
          </div>
          <div className="mt-3 flex items-baseline space-x-2">
            <span className="text-3xl font-extrabold text-rose-600">
              {students.filter(s => s.risk_level === 'Critical').length}
            </span>
            <span className="text-xs font-semibold px-2 py-0.5 rounded-full bg-rose-100 text-rose-800">
              Urgent Action
            </span>
          </div>
          <p className="text-xs text-slate-500 mt-3">
            Immediate parent notification and academic counseling required.
          </p>
        </div>

      </div>

      {/* Action Banner for Defaulters & Batch PDF Export */}
      {overview.defaulters_count > 0 && (
        <div className="bg-gradient-to-r from-amber-500/10 via-rose-500/10 to-amber-500/10 border border-amber-200 rounded-2xl p-5 flex flex-col md:flex-row items-start md:items-center justify-between gap-4 shadow-sm">
          <div className="flex items-start space-x-3">
            <div className="p-2.5 bg-amber-500 text-white rounded-xl shadow-sm">
              <AlertTriangle className="w-6 h-6" />
            </div>
            <div>
              <h4 className="text-base font-bold text-slate-900">
                Action Required: {overview.defaulters_count} Student{overview.defaulters_count > 1 ? 's' : ''} Below Required {threshold}% Attendance
              </h4>
              <p className="text-xs text-slate-600 mt-0.5">
                Generate and issue official institutional parent warning notices to prevent debarment and academic penalties.
              </p>
            </div>
          </div>

          <a
            href={getDefaultersZipUrl(threshold)}
            download
            className="inline-flex items-center px-4 py-2.5 text-xs font-bold text-white bg-rose-600 hover:bg-rose-700 rounded-xl shadow-md shadow-rose-200 transition-all flex-shrink-0"
          >
            <Download className="w-4 h-4 mr-2" />
            Download All Parent Notices (.ZIP)
          </a>
        </div>
      )}

      {/* Quick Search Student by Name Card on Dashboard */}
      <div className="bg-white rounded-2xl border border-slate-200 shadow-sm p-5">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 mb-3">
          <div className="flex items-center space-x-2">
            <Search className="w-5 h-5 text-sky-600" />
            <div>
              <h4 className="text-sm font-bold text-slate-800">Quick Student Lookup</h4>
              <p className="text-xs text-slate-400">Search any student by name to check current attendance & parent notices</p>
            </div>
          </div>

          <div className="relative w-full sm:w-80">
            <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
            <input
              type="text"
              placeholder="Type student name (e.g. Alhat, Arjun)..."
              value={quickSearch}
              onChange={(e) => setQuickSearch(e.target.value)}
              className="w-full pl-9 pr-8 py-1.5 text-xs border border-slate-300 rounded-xl focus:ring-2 focus:ring-sky-500 focus:outline-none"
            />
            {quickSearch && (
              <button
                onClick={() => setQuickSearch('')}
                className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            )}
          </div>
        </div>

        {quickSearch.trim() && (
          <div className="mt-3 pt-3 border-t border-slate-100">
            <p className="text-[11px] font-semibold text-slate-400 mb-2">
              Found {searchedStudents.length} student{searchedStudents.length !== 1 ? 's' : ''} matching "{quickSearch}":
            </p>

            {searchedStudents.length === 0 ? (
              <p className="text-xs text-slate-400 py-3 text-center">No student found with that name.</p>
            ) : (
              <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
                {searchedStudents.map(s => {
                  const isDef = s.attendance_pct < threshold;
                  const isCrit = s.risk_level === 'Critical';

                  return (
                    <div
                      key={s.student_id}
                      className="p-3 bg-slate-50 border border-slate-200 rounded-xl flex items-center justify-between hover:bg-sky-50/40 transition-colors"
                    >
                      <div>
                        <div className="flex items-center space-x-1.5">
                          <span className="text-xs font-bold text-slate-900">{s.name}</span>
                          <span className="text-[10px] text-slate-400 font-mono">#{s.student_id}</span>
                        </div>
                        <p className="text-[11px] text-slate-500 mt-0.5">
                          {s.grade_class} • {s.attended_sessions}/{s.total_sessions} classes
                        </p>
                        {s.parent_contact && (
                          <p className="text-[10px] text-slate-400 font-mono">📞 {s.parent_contact}</p>
                        )}
                      </div>

                      <div className="flex items-center space-x-1.5 flex-shrink-0">
                        <span className={`text-[11px] font-bold px-2 py-0.5 rounded-full ${
                          isCrit ? 'bg-rose-100 text-rose-800' : isDef ? 'bg-amber-100 text-amber-800' : 'bg-emerald-100 text-emerald-800'
                        }`}>
                          {s.attendance_pct}%
                        </span>
                        <button
                          onClick={() => onSelectStudent(s.student_id)}
                          className="p-1.5 bg-white border border-slate-200 hover:bg-slate-100 rounded-lg text-slate-600 transition-colors"
                          title="View Student Profile"
                        >
                          <Eye className="w-3.5 h-3.5" />
                        </button>
                        <a
                          href={getStudentPdfUrl(s.student_id, threshold)}
                          download
                          className="p-1.5 bg-white border border-rose-200 hover:bg-rose-50 text-rose-600 rounded-lg transition-colors"
                          title="Download Parent PDF"
                        >
                          <Download className="w-3.5 h-3.5" />
                        </a>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        )}
      </div>

      {/* Charts Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        
        {/* Attendance Distribution Donut */}
        <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm">
          <h4 className="text-sm font-bold text-slate-800 mb-1">Class Standing Distribution</h4>
          <p className="text-xs text-slate-400 mb-4">Breakdown by attendance health</p>
          
          <div className="h-56">
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie
                  data={riskData}
                  cx="50%"
                  cy="50%"
                  innerRadius={50}
                  outerRadius={75}
                  paddingAngle={4}
                  dataKey="value"
                >
                  {riskData.map((entry, index) => (
                    <Cell key={`cell-${index}`} fill={entry.color} />
                  ))}
                </Pie>
                <Tooltip 
                  formatter={(val, name) => [`${val} Students`, name]}
                  contentStyle={{ borderRadius: '8px', fontSize: '12px' }}
                />
                <Legend 
                  verticalAlign="bottom" 
                  height={36} 
                  iconType="circle"
                  wrapperStyle={{ fontSize: '11px', paddingTop: '10px' }}
                />
              </PieChart>
            </ResponsiveContainer>
          </div>
        </div>

        {/* Subject-Wise Attendance Bar Chart */}
        <div className="lg:col-span-2 bg-white p-5 rounded-2xl border border-slate-200 shadow-sm">
          <div className="flex items-center justify-between mb-1">
            <h4 className="text-sm font-bold text-slate-800">Subject-Wise Attendance Comparison</h4>
            <button 
              onClick={() => onGoToTab('subjects')}
              className="text-xs text-sky-600 hover:text-sky-700 font-semibold"
            >
              View Subject Insights →
            </button>
          </div>
          <p className="text-xs text-slate-400 mb-4">Identifies subjects experiencing absenteeism dips</p>

          <div className="h-56">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={subjects} margin={{ top: 10, right: 10, left: -20, bottom: 20 }}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#f1f5f9" />
                <XAxis 
                  dataKey="subject" 
                  tick={{ fontSize: 11, fill: '#64748b' }} 
                  interval={0}
                  angle={-15}
                  textAnchor="end"
                />
                <YAxis 
                  domain={[0, 100]} 
                  tick={{ fontSize: 11, fill: '#64748b' }}
                  unit="%" 
                />
                <Tooltip 
                  formatter={(val) => [`${val}% Attendance`, 'Rate']}
                  contentStyle={{ borderRadius: '8px', fontSize: '12px' }}
                />
                <Bar dataKey="attendance_pct" radius={[6, 6, 0, 0]}>
                  {subjects.map((entry, index) => (
                    <Cell 
                      key={`subj-cell-${index}`} 
                      fill={entry.attendance_pct < threshold ? '#F87171' : '#38BDF8'} 
                    />
                  ))}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>

      </div>

      {/* Top Performers vs Bottom Performers Row */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        
        {/* Bottom 5 Students (Defaulters) */}
        <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm">
          <div className="flex items-center justify-between mb-3">
            <div className="flex items-center space-x-2">
              <TrendingDown className="w-5 h-5 text-rose-500" />
              <h4 className="text-sm font-bold text-slate-800">Highest Absenteeism (Needs Attention)</h4>
            </div>
            <button 
              onClick={() => onGoToTab('students')}
              className="text-xs text-sky-600 font-semibold hover:underline"
            >
              See all
            </button>
          </div>

          <div className="divide-y divide-slate-100">
            {bottomStudents.map(s => (
              <div 
                key={s.student_id} 
                onClick={() => onSelectStudent(s.student_id)}
                className="py-2.5 flex items-center justify-between hover:bg-slate-50 px-2 rounded-lg cursor-pointer transition-colors"
              >
                <div className="flex items-center space-x-3">
                  <div className="w-8 h-8 rounded-full bg-rose-100 text-rose-700 flex items-center justify-center font-bold text-xs">
                    {s.student_id}
                  </div>
                  <div>
                    <p className="text-xs font-bold text-slate-900">{s.name}</p>
                    <p className="text-[11px] text-slate-400">
                      Missed {s.absent_sessions} sessions {s.consecutive_absent_streak > 0 && `• Streak: ${s.consecutive_absent_streak}d`}
                    </p>
                  </div>
                </div>
                
                <div className="text-right">
                  <span className={`text-xs font-bold px-2 py-0.5 rounded-full ${
                    s.risk_level === 'Critical' ? 'bg-rose-100 text-rose-800' : 'bg-amber-100 text-amber-800'
                  }`}>
                    {s.attendance_pct}%
                  </span>
                  <p className="text-[10px] text-slate-400 mt-0.5">
                    {s.primary_absent_period || 'Period skips'}
                  </p>
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* Top 5 Students (Stellar Attendance) */}
        <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm">
          <div className="flex items-center justify-between mb-3">
            <div className="flex items-center space-x-2">
              <Award className="w-5 h-5 text-emerald-500" />
              <h4 className="text-sm font-bold text-slate-800">Top Attendance (Star Students)</h4>
            </div>
            <button 
              onClick={() => onGoToTab('students')}
              className="text-xs text-sky-600 font-semibold hover:underline"
            >
              See all
            </button>
          </div>

          <div className="divide-y divide-slate-100">
            {topStudents.map(s => (
              <div 
                key={s.student_id} 
                onClick={() => onSelectStudent(s.student_id)}
                className="py-2.5 flex items-center justify-between hover:bg-slate-50 px-2 rounded-lg cursor-pointer transition-colors"
              >
                <div className="flex items-center space-x-3">
                  <div className="w-8 h-8 rounded-full bg-emerald-100 text-emerald-700 flex items-center justify-center font-bold text-xs">
                    {s.student_id}
                  </div>
                  <div>
                    <p className="text-xs font-bold text-slate-900">{s.name}</p>
                    <p className="text-[11px] text-slate-400">
                      Attended {s.attended_sessions} of {s.total_sessions} sessions
                    </p>
                  </div>
                </div>
                
                <div className="text-right">
                  <span className="text-xs font-bold px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-800">
                    {s.attendance_pct}%
                  </span>
                  <p className="text-[10px] text-slate-400 mt-0.5">Consistent</p>
                </div>
              </div>
            ))}
          </div>
        </div>

      </div>

    </div>
  );
}
