import React from 'react';
import { 
  BookOpen, 
  AlertTriangle, 
  CheckCircle, 
  TrendingDown, 
  Clock, 
  Info,
  HelpCircle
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

export default function SubjectTab({ analytics, threshold }) {
  if (!analytics) return null;

  const { subjects, lowest_subjects } = analytics;

  return (
    <div className="space-y-6 animate-in fade-in duration-200">
      
      {/* Header Info */}
      <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h3 className="text-base font-bold text-slate-900">Subject-Wise Attendance Analytics</h3>
          <p className="text-xs text-slate-500 mt-0.5">
            Identify which courses have high absentee rates and evaluate curriculum timetable engagement.
          </p>
        </div>
        <div className="flex items-center space-x-2 text-xs">
          <span className="flex items-center space-x-1 font-medium text-slate-600">
            <span className="w-2.5 h-2.5 rounded-full bg-emerald-500 inline-block"></span>
            <span>Compliant (≥{threshold}%)</span>
          </span>
          <span className="flex items-center space-x-1 font-medium text-slate-600">
            <span className="w-2.5 h-2.5 rounded-full bg-rose-500 inline-block"></span>
            <span>Needs Attention (&lt;{threshold}%)</span>
          </span>
        </div>
      </div>

      {/* Critical Subject Alert (if any subject < threshold) */}
      {lowest_subjects.length > 0 && (
        <div className="bg-rose-50 border border-rose-200 rounded-2xl p-4 flex items-start space-x-3">
          <AlertTriangle className="w-5 h-5 text-rose-600 flex-shrink-0 mt-0.5" />
          <div className="text-xs text-rose-900">
            <p className="font-bold">
              Low Attendance Warning for {lowest_subjects.length} Subject{lowest_subjects.length > 1 ? 's' : ''}:
            </p>
            <p className="mt-1">
              {lowest_subjects.map(s => `${s.subject} (${s.attendance_pct}%)`).join(', ')} recorded attendance below the institutional {threshold}% target. 
              Review the timetable schedule (e.g. afternoon lab slots) or consult the respective subject instructors.
            </p>
          </div>
        </div>
      )}

      {/* Subject Comparison Chart */}
      <div className="bg-white p-6 rounded-2xl border border-slate-200 shadow-sm">
        <h4 className="text-sm font-bold text-slate-800 mb-1">Comparative Attendance Performance by Subject</h4>
        <p className="text-xs text-slate-400 mb-6">Lower bars indicate high student disengagement or timetable friction</p>

        <div className="h-72">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={subjects} margin={{ top: 10, right: 20, left: -10, bottom: 20 }}>
              <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#f1f5f9" />
              <XAxis 
                dataKey="subject" 
                tick={{ fontSize: 12, fill: '#334155' }} 
              />
              <YAxis 
                domain={[0, 100]} 
                tick={{ fontSize: 12, fill: '#64748b' }}
                unit="%"
              />
              <Tooltip 
                formatter={(val, name, props) => [
                  `${val}% Attendance (${props.payload.attended_sessions}/${props.payload.total_sessions} classes attended)`, 
                  'Attendance'
                ]}
                contentStyle={{ borderRadius: '8px', fontSize: '12px' }}
              />
              <Bar dataKey="attendance_pct" radius={[8, 8, 0, 0]}>
                {subjects.map((entry, index) => (
                  <Cell 
                    key={`subj-cell-${index}`} 
                    fill={entry.attendance_pct < threshold ? '#EF4444' : '#0EA5E9'} 
                  />
                ))}
              </Bar>
            </BarChart>
          </ResponsiveContainer>
        </div>
      </div>

      {/* Subject Breakdown Table */}
      <div className="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <h4 className="text-sm font-bold text-slate-800">Detailed Subject Ledger</h4>
          <span className="text-xs text-slate-400">{subjects.length} Subjects Monitored</span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="bg-slate-50 border-b border-slate-100 text-[11px] font-bold text-slate-500 uppercase tracking-wider">
                <th className="py-3 px-6">Subject</th>
                <th className="py-3 px-4">Total Sessions</th>
                <th className="py-3 px-4">Attended</th>
                <th className="py-3 px-4">Missed</th>
                <th className="py-3 px-4">Attendance Rate</th>
                <th className="py-3 px-6 text-right">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-xs text-slate-700 font-medium">
              {subjects.map((s, idx) => {
                const isDef = s.attendance_pct < threshold;
                return (
                  <tr key={s.subject} className="hover:bg-slate-50 transition-colors">
                    <td className="py-3.5 px-6 font-bold text-slate-900 flex items-center space-x-2">
                      <BookOpen className="w-4 h-4 text-slate-400" />
                      <span>{s.subject}</span>
                    </td>
                    <td className="py-3.5 px-4 text-slate-600">{s.total_sessions}</td>
                    <td className="py-3.5 px-4 text-emerald-600 font-semibold">{s.attended_sessions}</td>
                    <td className="py-3.5 px-4 text-rose-600 font-semibold">{s.absent_sessions}</td>
                    <td className="py-3.5 px-4">
                      <div className="flex items-center space-x-2">
                        <div className="w-24 bg-slate-100 h-2 rounded-full overflow-hidden">
                          <div 
                            className={`h-full rounded-full ${isDef ? 'bg-rose-500' : 'bg-emerald-500'}`}
                            style={{ width: `${s.attendance_pct}%` }}
                          />
                        </div>
                        <span className={`font-bold ${isDef ? 'text-rose-600' : 'text-slate-800'}`}>
                          {s.attendance_pct}%
                        </span>
                      </div>
                    </td>
                    <td className="py-3.5 px-6 text-right">
                      {isDef ? (
                        <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-bold bg-rose-100 text-rose-800">
                          <AlertTriangle className="w-3 h-3 mr-1" />
                          Deficit (&lt;{threshold}%)
                        </span>
                      ) : (
                        <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-bold bg-emerald-100 text-emerald-800">
                          <CheckCircle className="w-3 h-3 mr-1" />
                          Satisfactory
                        </span>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>

    </div>
  );
}
