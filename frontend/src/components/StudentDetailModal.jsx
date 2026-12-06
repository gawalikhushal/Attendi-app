import React, { useEffect, useState } from 'react';
import { 
  X, 
  Download, 
  User, 
  AlertTriangle, 
  CheckCircle, 
  Clock, 
  Calendar, 
  Flame, 
  FileText, 
  BookOpen,
  Phone,
  MessageSquare
} from 'lucide-react';
import { 
  fetchStudentDetail, 
  getStudentPdfUrl 
} from '../services/api';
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

export default function StudentDetailModal({ studentId, threshold, onClose }) {
  const [detail, setDetail] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!studentId) return;
    setLoading(true);
    fetchStudentDetail(studentId, threshold)
      .then(res => setDetail(res))
      .catch(err => setError(err.message))
      .finally(() => setLoading(false));
  }, [studentId, threshold]);

  if (!studentId) return null;

  return (
    <div className="fixed inset-0 z-50 overflow-y-auto bg-slate-900/60 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl shadow-2xl max-w-3xl w-full border border-slate-100 overflow-hidden animate-in fade-in zoom-in-95 duration-200 flex flex-col max-h-[90vh]">
        
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-4 border-b border-slate-100 bg-slate-50/70 flex-shrink-0">
          <div className="flex items-center space-x-3">
            <div className="w-10 h-10 rounded-full bg-sky-100 text-sky-700 flex items-center justify-center font-bold text-sm">
              {detail ? detail.student.student_id : '...'}
            </div>
            <div>
              <div className="flex items-center space-x-2">
                <h3 className="text-base font-bold text-slate-900">
                  {detail ? detail.student.name : 'Loading Student...'}
                </h3>
                {detail && (
                  <span className={`text-[11px] font-bold px-2 py-0.5 rounded-full ${
                    detail.student.risk_level === 'Critical'
                      ? 'bg-rose-100 text-rose-800'
                      : detail.student.risk_level === 'Warning'
                        ? 'bg-amber-100 text-amber-800'
                        : 'bg-emerald-100 text-emerald-800'
                  }`}>
                    {detail.student.attendance_pct}% Overall
                  </span>
                )}
              </div>
              <p className="text-xs text-slate-500">
                {detail ? `${detail.student.grade_class} • Roll #${detail.student.student_id} ${detail.student.enrollment_no ? `• EN: ${detail.student.enrollment_no}` : ''}` : ''}
              </p>
            </div>
          </div>

          <div className="flex items-center space-x-2">
            {detail && (
              <a
                href={getStudentPdfUrl(studentId, threshold)}
                download
                className="inline-flex items-center px-3 py-1.5 text-xs font-bold text-white bg-rose-600 hover:bg-rose-700 rounded-lg shadow-sm shadow-rose-200 transition-all"
              >
                <Download className="w-3.5 h-3.5 mr-1.5" />
                Download Parent PDF
              </a>
            )}
            <button 
              onClick={onClose}
              className="p-1.5 rounded-lg text-slate-400 hover:text-slate-600 hover:bg-slate-100 transition-colors"
            >
              <X className="w-5 h-5" />
            </button>
          </div>
        </div>

        {/* Modal Body */}
        <div className="p-6 overflow-y-auto space-y-6 flex-1">
          {loading ? (
            <div className="py-12 flex flex-col items-center justify-center space-y-3">
              <div className="w-8 h-8 border-3 border-sky-600 border-t-transparent rounded-full animate-spin"></div>
              <p className="text-xs text-slate-500">Analyzing student behavioral trends...</p>
            </div>
          ) : error ? (
            <div className="p-4 bg-rose-50 text-rose-800 rounded-xl text-xs">
              {error}
            </div>
          ) : detail ? (
            <>
              {/* Stat Cards Grid */}
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                <div className="p-3 bg-slate-50 rounded-xl border border-slate-200">
                  <p className="text-[11px] font-semibold text-slate-400">Total Lectures</p>
                  <p className="text-lg font-bold text-slate-900 mt-0.5">{detail.student.total_sessions}</p>
                </div>
                <div className="p-3 bg-emerald-50/50 rounded-xl border border-emerald-200">
                  <p className="text-[11px] font-semibold text-emerald-700">Attended Sessions</p>
                  <p className="text-lg font-bold text-emerald-800 mt-0.5">{detail.student.attended_sessions}</p>
                </div>
                <div className="p-3 bg-rose-50/50 rounded-xl border border-rose-200">
                  <p className="text-[11px] font-semibold text-rose-700">Missed Sessions</p>
                  <p className="text-lg font-bold text-rose-800 mt-0.5">{detail.student.absent_sessions}</p>
                </div>
                <div className="p-3 bg-amber-50/50 rounded-xl border border-amber-200">
                  <p className="text-[11px] font-semibold text-amber-700">Absent Streak</p>
                  <p className="text-lg font-bold text-amber-800 mt-0.5">{detail.student.consecutive_absent_streak} Days</p>
                </div>
              </div>

              {/* Contact Information Bar */}
              {(detail.student.parent_contact || detail.student.student_contact) && (
                <div className="p-3.5 bg-slate-50 border border-slate-200 rounded-xl flex flex-wrap items-center justify-between gap-3 text-xs">
                  <div className="flex items-center space-x-4">
                    {detail.student.parent_contact && (
                      <div className="flex items-center space-x-1.5">
                        <span className="text-slate-400 font-semibold">Parents Contact:</span>
                        <a href={`tel:${detail.student.parent_contact}`} className="font-mono font-bold text-slate-800 hover:text-sky-600">
                          {detail.student.parent_contact}
                        </a>
                      </div>
                    )}
                    {detail.student.student_contact && (
                      <div className="flex items-center space-x-1.5">
                        <span className="text-slate-400 font-semibold">Student Contact:</span>
                        <span className="font-mono text-slate-700">{detail.student.student_contact}</span>
                      </div>
                    )}
                  </div>

                  {detail.student.parent_contact && (
                    <div className="flex items-center space-x-2">
                      <a
                        href={`tel:${detail.student.parent_contact}`}
                        className="inline-flex items-center px-2.5 py-1 text-xs font-semibold rounded-lg bg-sky-50 text-sky-700 hover:bg-sky-100 transition-colors"
                      >
                        <Phone className="w-3 h-3 mr-1" />
                        Call Parent
                      </a>
                      <a
                        href={`https://wa.me/91${detail.student.parent_contact.replace(/\D/g, '')}?text=Dear%20Parent,%20this%20is%20regarding%20the%20attendance%20of%20${encodeURIComponent(detail.student.name)}%20(Current:%20${detail.student.attendance_pct}%25).`}
                        target="_blank"
                        rel="noreferrer"
                        className="inline-flex items-center px-2.5 py-1 text-xs font-semibold rounded-lg bg-emerald-50 text-emerald-700 hover:bg-emerald-100 transition-colors"
                      >
                        <MessageSquare className="w-3 h-3 mr-1" />
                        WhatsApp
                      </a>
                    </div>
                  )}
                </div>
              )}

              {/* Behavioral Observations & Recommended Actions */}
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                
                {/* Observations */}
                <div className="p-4 rounded-xl border border-slate-200 bg-slate-50/60">
                  <h4 className="text-xs font-bold uppercase tracking-wider text-slate-700 mb-2 flex items-center space-x-1.5">
                    <AlertTriangle className="w-4 h-4 text-amber-500" />
                    <span>Behavioral Observations</span>
                  </h4>
                  <ul className="space-y-1.5 text-xs text-slate-600">
                    {detail.behavioral_observations.map((obs, i) => (
                      <li key={i} className="flex items-start space-x-1.5">
                        <span className="text-amber-500 font-bold">•</span>
                        <span>{obs}</span>
                      </li>
                    ))}
                  </ul>
                </div>

                {/* Recommended Actions */}
                <div className="p-4 rounded-xl border border-slate-200 bg-slate-50/60">
                  <h4 className="text-xs font-bold uppercase tracking-wider text-slate-700 mb-2 flex items-center space-x-1.5">
                    <CheckCircle className="w-4 h-4 text-sky-600" />
                    <span>Recommended Teacher Actions</span>
                  </h4>
                  <ul className="space-y-1.5 text-xs text-slate-600">
                    {detail.recommended_actions.map((act, i) => (
                      <li key={i} className="flex items-start space-x-1.5">
                        <span className="text-sky-600 font-bold">✓</span>
                        <span>{act}</span>
                      </li>
                    ))}
                  </ul>
                </div>

              </div>

              {/* Subject Breakdown Chart */}
              <div className="border border-slate-200 rounded-xl p-4">
                <h4 className="text-xs font-bold uppercase tracking-wider text-slate-700 mb-2 flex items-center space-x-1.5">
                  <BookOpen className="w-4 h-4 text-slate-400" />
                  <span>Subject-Wise Attendance Breakdown</span>
                </h4>
                
                <div className="h-44">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={detail.subject_breakdown} margin={{ top: 5, right: 10, left: -20, bottom: 5 }}>
                      <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#f1f5f9" />
                      <XAxis dataKey="subject" tick={{ fontSize: 10, fill: '#475569' }} />
                      <YAxis domain={[0, 100]} unit="%" tick={{ fontSize: 10, fill: '#64748b' }} />
                      <Tooltip 
                        formatter={(val) => [`${val}% Attendance`, 'Rate']}
                        contentStyle={{ borderRadius: '6px', fontSize: '11px' }}
                      />
                      <Bar dataKey="attendance_pct" radius={[4, 4, 0, 0]}>
                        {detail.subject_breakdown.map((entry, index) => (
                          <Cell 
                            key={`cell-${index}`} 
                            fill={entry.attendance_pct < threshold ? '#EF4444' : '#0EA5E9'} 
                          />
                        ))}
                      </Bar>
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </div>

              {/* Absence History Log */}
              <div className="border border-slate-200 rounded-xl overflow-hidden">
                <div className="px-4 py-2.5 bg-slate-50 border-b border-slate-200 flex items-center justify-between">
                  <h4 className="text-xs font-bold uppercase tracking-wider text-slate-700">Recent Absence History</h4>
                  <span className="text-[11px] text-slate-400">{detail.absence_dates.length} Missed Slots</span>
                </div>

                <div className="max-h-48 overflow-y-auto">
                  <table className="w-full text-left text-xs">
                    <thead className="bg-slate-50/50 text-[10px] font-bold text-slate-400 uppercase">
                      <tr>
                        <th className="py-2 px-4">Date</th>
                        <th className="py-2 px-4">Day</th>
                        <th className="py-2 px-4">Subject</th>
                        <th className="py-2 px-4">Period</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100 text-slate-600">
                      {detail.absence_dates.length === 0 ? (
                        <tr>
                          <td colSpan={4} className="py-4 text-center text-slate-400">
                            Zero absences recorded!
                          </td>
                        </tr>
                      ) : (
                        detail.absence_dates.slice(0, 30).map((ab, i) => (
                          <tr key={i} className="hover:bg-slate-50">
                            <td className="py-2 px-4 font-semibold text-slate-900">{ab.date}</td>
                            <td className="py-2 px-4">{ab.day}</td>
                            <td className="py-2 px-4 text-sky-700 font-medium">{ab.subject}</td>
                            <td className="py-2 px-4 font-medium text-rose-600">{ab.period}</td>
                          </tr>
                        ))
                      )}
                    </tbody>
                  </table>
                </div>
              </div>
            </>
          ) : null}
        </div>

      </div>
    </div>
  );
}
