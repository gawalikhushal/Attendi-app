import React, { useState } from 'react';
import { 
  Clock, 
  CalendarDays, 
  UserX, 
  Flame, 
  AlertCircle, 
  Compass, 
  ArrowRight,
  TrendingDown,
  Eye
} from 'lucide-react';
import { 
  BarChart, 
  Bar, 
  XAxis, 
  YAxis, 
  CartesianGrid, 
  Tooltip, 
  ResponsiveContainer, 
  Cell 
} from 'recharts';

export default function PatternDetectiveTab({ analytics, threshold, onSelectStudent }) {
  if (!analytics) return null;

  const { period_patterns, day_patterns, partial_day_bunks, students } = analytics;
  const [bunkSearch, setBunkSearch] = useState('');

  // Find students with active streaks (≥ 2 days)
  const streakStudents = students
    .filter(s => s.consecutive_absent_streak >= 2)
    .sort((a, b) => b.consecutive_absent_streak - a.consecutive_absent_streak);

  // Filter partial bunks
  const filteredBunks = partial_day_bunks.filter(b => 
    b.name.toLowerCase().includes(bunkSearch.toLowerCase()) ||
    b.student_id.includes(bunkSearch) ||
    b.date.includes(bunkSearch)
  );

  return (
    <div className="space-y-6 animate-in fade-in duration-200">
      
      {/* Tab Header */}
      <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 bg-gradient-to-tr from-indigo-600 to-sky-600 text-white rounded-xl shadow-sm">
            <Compass className="w-6 h-6" />
          </div>
          <div>
            <h3 className="text-base font-bold text-slate-900">Absence Pattern & Bunking Detective</h3>
            <p className="text-xs text-slate-500 mt-0.5">
              Uncover behavioral trends: at which hours students leave, which days have absence spikes, and who leaves classes mid-day.
            </p>
          </div>
        </div>
      </div>

      {/* Row 1: Hourly/Period Absence & Day-of-Week Distribution */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        
        {/* Hourly / Period Leaving Analysis */}
        <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm">
          <div className="flex items-center justify-between mb-2">
            <div className="flex items-center space-x-2">
              <Clock className="w-5 h-5 text-sky-600" />
              <h4 className="text-sm font-bold text-slate-800">Period / Hour Absenteeism Rate</h4>
            </div>
            <span className="text-[11px] font-semibold text-slate-500">By Schedule Slot</span>
          </div>
          <p className="text-xs text-slate-400 mb-5">
            Higher percentages reveal periods where students tend to arrive late or leave early.
          </p>

          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={period_patterns} margin={{ top: 10, right: 10, left: -20, bottom: 10 }}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#f1f5f9" />
                <XAxis dataKey="period" tick={{ fontSize: 11, fill: '#334155' }} />
                <YAxis domain={[0, 50]} unit="%" tick={{ fontSize: 11, fill: '#64748b' }} />
                <Tooltip 
                  formatter={(val, name, props) => [
                    `${val}% Missed (${props.payload.absent_sessions} absents)`,
                    'Absence Rate'
                  ]}
                  contentStyle={{ borderRadius: '8px', fontSize: '12px' }}
                />
                <Bar dataKey="absent_rate_pct" radius={[6, 6, 0, 0]}>
                  {period_patterns.map((entry, index) => (
                    <Cell 
                      key={`period-cell-${index}`} 
                      fill={entry.is_peak_bunk_hour ? '#F43F5E' : '#38BDF8'} 
                    />
                  ))}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          </div>

          <div className="mt-3 pt-3 border-t border-slate-100 flex flex-wrap gap-2 text-xs">
            {period_patterns.map(p => (
              <div 
                key={p.period} 
                className={`px-2.5 py-1 rounded-lg border text-[11px] font-medium ${
                  p.is_peak_bunk_hour 
                    ? 'bg-rose-50 border-rose-200 text-rose-800 font-bold' 
                    : 'bg-slate-50 border-slate-200 text-slate-700'
                }`}
              >
                <span>{p.period}: {p.absent_rate_pct}%</span>
                {p.is_peak_bunk_hour && <span className="ml-1 text-[10px] uppercase text-rose-600">★ Peak Bunk</span>}
              </div>
            ))}
          </div>
        </div>

        {/* Day of the Week Trend */}
        <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm">
          <div className="flex items-center justify-between mb-2">
            <div className="flex items-center space-x-2">
              <CalendarDays className="w-5 h-5 text-indigo-600" />
              <h4 className="text-sm font-bold text-slate-800">Day-of-Week Absence Pattern</h4>
            </div>
            <span className="text-[11px] font-semibold text-slate-500">Weekly Cycle</span>
          </div>
          <p className="text-xs text-slate-400 mb-5">
            Detects recurring weekly drop-offs (e.g. Monday absenteeism vs. Friday early weekend departures).
          </p>

          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={day_patterns} margin={{ top: 10, right: 10, left: -20, bottom: 10 }}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#f1f5f9" />
                <XAxis dataKey="day_name" tick={{ fontSize: 11, fill: '#334155' }} />
                <YAxis domain={[0, 40]} unit="%" tick={{ fontSize: 11, fill: '#64748b' }} />
                <Tooltip 
                  formatter={(val, name, props) => [
                    `${val}% Missed (${props.payload.absent_sessions} total absences)`,
                    'Absence Rate'
                  ]}
                  contentStyle={{ borderRadius: '8px', fontSize: '12px' }}
                />
                <Bar dataKey="absent_rate_pct" radius={[6, 6, 0, 0]} fill="#6366F1" />
              </BarChart>
            </ResponsiveContainer>
          </div>

          <div className="mt-3 pt-3 border-t border-slate-100 flex flex-wrap gap-2 text-xs">
            {day_patterns.map(d => (
              <div 
                key={d.day_name} 
                className="px-2.5 py-1 rounded-lg border border-slate-200 bg-slate-50 text-slate-700 text-[11px] font-medium"
              >
                <span className="font-semibold">{d.day_name}:</span> {d.absent_rate_pct}%
              </div>
            ))}
          </div>
        </div>

      </div>

      {/* Row 2: Consecutive Absence Streaks (Alert Tracker) */}
      <div className="bg-white rounded-2xl border border-slate-200 shadow-sm p-5">
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center space-x-2">
            <Flame className="w-5 h-5 text-amber-500" />
            <div>
              <h4 className="text-sm font-bold text-slate-800">Active Consecutive Absence Streaks</h4>
              <p className="text-xs text-slate-400">Students who missed consecutive class days in the recent period</p>
            </div>
          </div>
          <span className="text-xs font-semibold px-2.5 py-1 rounded-full bg-amber-100 text-amber-800">
            {streakStudents.length} Students Flagged
          </span>
        </div>

        {streakStudents.length === 0 ? (
          <p className="text-xs text-slate-500 py-4 text-center">No active consecutive absence streaks detected!</p>
        ) : (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
            {streakStudents.map(s => (
              <div 
                key={s.student_id} 
                className="p-3.5 rounded-xl border border-amber-200 bg-amber-50/40 hover:bg-amber-50 transition-all flex items-center justify-between"
              >
                <div>
                  <div className="flex items-center space-x-2">
                    <span className="text-xs font-bold text-slate-900">{s.name}</span>
                    <span className="text-[10px] text-slate-500">Roll #{s.student_id}</span>
                  </div>
                  <div className="flex items-center space-x-1.5 mt-1">
                    <span className="text-xs font-bold text-amber-700">
                      🔥 {s.consecutive_absent_streak} Days Streak
                    </span>
                    <span className="text-[11px] text-slate-400">• Total {s.attendance_pct}%</span>
                  </div>
                </div>

                <button
                  onClick={() => onSelectStudent(s.student_id)}
                  className="p-1.5 bg-white border border-amber-200 hover:bg-amber-100 rounded-lg text-amber-800 text-xs transition-colors"
                  title="View Student Profile"
                >
                  <Eye className="w-4 h-4" />
                </button>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Row 3: Partial Day Bunking Ledger */}
      <div className="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
        <div className="p-5 border-b border-slate-100 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h4 className="text-sm font-bold text-slate-800">Partial Day Bunking Log (Leaving Early / Arriving Late)</h4>
            <p className="text-xs text-slate-400">
              Students who attended roll-call or morning lectures but went missing in later periods
            </p>
          </div>

          <div className="w-full sm:w-64">
            <input
              type="text"
              placeholder="Search by student or date..."
              value={bunkSearch}
              onChange={(e) => setBunkSearch(e.target.value)}
              className="w-full text-xs px-3 py-1.5 border border-slate-300 rounded-lg focus:ring-1 focus:ring-sky-500 focus:outline-none"
            />
          </div>
        </div>

        <div className="overflow-x-auto max-h-96">
          <table className="w-full text-left border-collapse">
            <thead className="sticky top-0 bg-slate-50 border-b border-slate-200 text-[11px] font-bold text-slate-500 uppercase tracking-wider">
              <tr>
                <th className="py-2.5 px-6">Date</th>
                <th className="py-2.5 px-4">Student</th>
                <th className="py-2.5 px-4">Periods Attended</th>
                <th className="py-2.5 px-4">Periods Bunked</th>
                <th className="py-2.5 px-6">Behavior Pattern</th>
                <th className="py-2.5 px-4 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-xs text-slate-700 font-medium">
              {filteredBunks.length === 0 ? (
                <tr>
                  <td colSpan={6} className="py-6 text-center text-slate-400">
                    No partial day bunks matching your search.
                  </td>
                </tr>
              ) : (
                filteredBunks.map((b, idx) => (
                  <tr key={`${b.date}-${b.student_id}-${idx}`} className="hover:bg-slate-50 transition-colors">
                    <td className="py-3 px-6 font-semibold text-slate-900">{b.date}</td>
                    <td className="py-3 px-4">
                      <div>
                        <span className="font-bold text-slate-900">{b.name}</span>
                        <span className="text-[10px] text-slate-400 ml-1.5">#{b.student_id}</span>
                      </div>
                    </td>
                    <td className="py-3 px-4">
                      <div className="flex flex-wrap gap-1">
                        {b.attended_periods.map(p => (
                          <span key={p} className="px-1.5 py-0.5 bg-emerald-50 text-emerald-700 rounded text-[10px] font-semibold border border-emerald-200">
                            {p}
                          </span>
                        ))}
                      </div>
                    </td>
                    <td className="py-3 px-4">
                      <div className="flex flex-wrap gap-1">
                        {b.bunked_periods.map(p => (
                          <span key={p} className="px-1.5 py-0.5 bg-rose-50 text-rose-700 rounded text-[10px] font-semibold border border-rose-200">
                            {p}
                          </span>
                        ))}
                      </div>
                    </td>
                    <td className="py-3 px-6 text-slate-600 text-[11px]">
                      {b.description}
                    </td>
                    <td className="py-3 px-4 text-right">
                      <button
                        onClick={() => onSelectStudent(b.student_id)}
                        className="text-xs text-sky-600 hover:text-sky-800 font-bold hover:underline"
                      >
                        Inspect
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

    </div>
  );
}
