import React, { useState } from 'react';
import { 
  Calendar, 
  Download, 
  TrendingUp, 
  CalendarRange, 
  Layers, 
  CheckCircle2, 
  FileText 
} from 'lucide-react';
import { 
  LineChart, 
  Line, 
  XAxis, 
  YAxis, 
  CartesianGrid, 
  Tooltip, 
  ResponsiveContainer 
} from 'recharts';

export default function WeeklyMonthlyTab({ analytics, threshold }) {
  if (!analytics) return null;

  const { weekly_reports, monthly_reports } = analytics;
  const [activeSubTab, setActiveSubTab] = useState('weekly');

  const exportWeeklyCsv = () => {
    const headers = ['Week', 'Start Date', 'End Date', 'Total Sessions', 'Attended', 'Missed', 'Attendance %'];
    const rows = weekly_reports.map(w => [
      `"${w.week_label}"`,
      w.start_date,
      w.end_date,
      w.total_sessions,
      w.attended_sessions,
      w.absent_sessions,
      `${w.attendance_pct}%`
    ]);

    const csvContent = 'data:text/csv;charset=utf-8,' + [headers.join(','), ...rows.map(e => e.join(','))].join('\n');
    const encodedUri = encodeURI(csvContent);
    const link = document.createElement('a');
    link.setAttribute('href', encodedUri);
    link.setAttribute('download', `Attendi_Weekly_Attendance_Report.csv`);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
  };

  return (
    <div className="space-y-6 animate-in fade-in duration-200">
      
      {/* Header & Sub-tab switcher */}
      <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h3 className="text-base font-bold text-slate-900">Periodic Class Reports</h3>
          <p className="text-xs text-slate-500 mt-0.5">
            Aggregated attendance trends over weekly cycles and monthly academic terms.
          </p>
        </div>

        <div className="flex items-center space-x-2">
          <div className="flex bg-slate-100 p-1 rounded-xl text-xs font-semibold">
            <button
              onClick={() => setActiveSubTab('weekly')}
              className={`px-3 py-1.5 rounded-lg transition-all ${
                activeSubTab === 'weekly' 
                  ? 'bg-white text-slate-900 shadow-sm' 
                  : 'text-slate-500 hover:text-slate-800'
              }`}
            >
              Weekly Reports
            </button>
            <button
              onClick={() => setActiveSubTab('monthly')}
              className={`px-3 py-1.5 rounded-lg transition-all ${
                activeSubTab === 'monthly' 
                  ? 'bg-white text-slate-900 shadow-sm' 
                  : 'text-slate-500 hover:text-slate-800'
              }`}
            >
              Monthly Reports
            </button>
          </div>

          <button
            onClick={exportWeeklyCsv}
            className="inline-flex items-center px-3 py-1.5 text-xs font-semibold rounded-xl text-slate-700 bg-white border border-slate-200 hover:bg-slate-50 shadow-sm transition-all"
          >
            <Download className="w-3.5 h-3.5 mr-1 text-slate-500" />
            Export CSV
          </button>
        </div>
      </div>

      {/* Weekly View */}
      {activeSubTab === 'weekly' && (
        <div className="space-y-6">
          
          {/* Trend Line Chart */}
          <div className="bg-white p-6 rounded-2xl border border-slate-200 shadow-sm">
            <div className="flex items-center justify-between mb-2">
              <h4 className="text-sm font-bold text-slate-800">Weekly Attendance % Trend</h4>
              <span className="text-xs text-slate-400">Chronological Progression</span>
            </div>
            <p className="text-xs text-slate-400 mb-6">
              Track class engagement over time and spot weeks impacted by exams, festivities, or mid-term slumps.
            </p>

            <div className="h-64">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={weekly_reports} margin={{ top: 10, right: 20, left: -10, bottom: 20 }}>
                  <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#f1f5f9" />
                  <XAxis dataKey="week_label" tick={{ fontSize: 11, fill: '#64748b' }} />
                  <YAxis domain={[50, 100]} unit="%" tick={{ fontSize: 11, fill: '#64748b' }} />
                  <Tooltip 
                    formatter={(val) => [`${val}% Attendance`, 'Rate']}
                    contentStyle={{ borderRadius: '8px', fontSize: '12px' }}
                  />
                  <Line 
                    type="monotone" 
                    dataKey="attendance_pct" 
                    stroke="#0284C7" 
                    strokeWidth={3} 
                    dot={{ r: 5, fill: '#0284C7', strokeWidth: 2, stroke: '#fff' }}
                    activeDot={{ r: 7 }} 
                  />
                </LineChart>
              </ResponsiveContainer>
            </div>
          </div>

          {/* Weekly Ledger Table */}
          <div className="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
            <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
              <h4 className="text-sm font-bold text-slate-800">Weekly Aggregate Ledger</h4>
              <span className="text-xs text-slate-400">{weekly_reports.length} Weeks Recorded</span>
            </div>

            <div className="overflow-x-auto">
              <table className="w-full text-left border-collapse">
                <thead>
                  <tr className="bg-slate-50 border-b border-slate-100 text-[11px] font-bold text-slate-500 uppercase tracking-wider">
                    <th className="py-3 px-6">Academic Week</th>
                    <th className="py-3 px-4">Date Range</th>
                    <th className="py-3 px-4">Total Sessions</th>
                    <th className="py-3 px-4">Attended</th>
                    <th className="py-3 px-4">Missed</th>
                    <th className="py-3 px-4">Attendance %</th>
                    <th className="py-3 px-6 text-right">Target Standing</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 text-xs text-slate-700 font-medium">
                  {weekly_reports.map((w) => {
                    const isBelow = w.attendance_pct < threshold;
                    return (
                      <tr key={w.week_label} className="hover:bg-slate-50 transition-colors">
                        <td className="py-3.5 px-6 font-bold text-slate-900">{w.week_label}</td>
                        <td className="py-3.5 px-4 text-slate-500">{w.start_date} to {w.end_date}</td>
                        <td className="py-3.5 px-4 text-slate-600">{w.total_sessions}</td>
                        <td className="py-3.5 px-4 text-emerald-600 font-semibold">{w.attended_sessions}</td>
                        <td className="py-3.5 px-4 text-rose-600 font-semibold">{w.absent_sessions}</td>
                        <td className="py-3.5 px-4 font-bold">
                          <span className={isBelow ? 'text-rose-600' : 'text-emerald-700'}>
                            {w.attendance_pct}%
                          </span>
                        </td>
                        <td className="py-3.5 px-6 text-right">
                          <span className={`inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-bold ${
                            isBelow ? 'bg-rose-100 text-rose-800' : 'bg-emerald-100 text-emerald-800'
                          }`}>
                            {isBelow ? `Below Target (<${threshold}%)` : 'Target Achieved'}
                          </span>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </div>

        </div>
      )}

      {/* Monthly View */}
      {activeSubTab === 'monthly' && (
        <div className="space-y-6">
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {monthly_reports.map(m => (
              <div key={m.month_label} className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-bold text-slate-900">{m.month_label}</span>
                  <span className={`text-xs font-bold px-2 py-0.5 rounded-full ${
                    m.attendance_pct >= threshold ? 'bg-emerald-100 text-emerald-800' : 'bg-rose-100 text-rose-800'
                  }`}>
                    {m.attendance_pct}% Overall
                  </span>
                </div>
                <div className="grid grid-cols-3 gap-2 mt-4 pt-3 border-t border-slate-100 text-xs">
                  <div>
                    <p className="text-slate-400">Total Student-Hours</p>
                    <p className="font-bold text-slate-800 mt-0.5">{m.total_sessions}</p>
                  </div>
                  <div>
                    <p className="text-slate-400">Attended</p>
                    <p className="font-bold text-emerald-600 mt-0.5">{m.attended_sessions}</p>
                  </div>
                  <div>
                    <p className="text-slate-400">Missed</p>
                    <p className="font-bold text-rose-600 mt-0.5">{m.absent_sessions}</p>
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

    </div>
  );
}
