import React, { useState, useEffect } from 'react';
import { 
  LayoutDashboard, 
  BookOpen, 
  Compass, 
  CalendarDays, 
  Users, 
  FileSpreadsheet,
  AlertCircle,
  Sparkles
} from 'lucide-react';
import Navbar from './components/Navbar';
import OverviewTab from './components/OverviewTab';
import SubjectTab from './components/SubjectTab';
import PatternDetectiveTab from './components/PatternDetectiveTab';
import WeeklyMonthlyTab from './components/WeeklyMonthlyTab';
import StudentDirectoryTab from './components/StudentDirectoryTab';
import GoogleSheetsTab from './components/GoogleSheetsTab';
import UploadModal from './components/UploadModal';
import StudentDetailModal from './components/StudentDetailModal';
import { fetchAnalytics, loadSampleData } from './services/api';

export default function App() {
  const [threshold, setThreshold] = useState(75);
  const [analytics, setAnalytics] = useState(null);
  const [metadata, setMetadata] = useState(null);
  const [activeTab, setActiveTab] = useState('overview');
  const [selectedStudentId, setSelectedStudentId] = useState(null);
  const [isUploadOpen, setIsUploadOpen] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Initial load
  useEffect(() => {
    loadInitialData(threshold);
  }, []);

  const loadInitialData = async (targetThreshold) => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchAnalytics(targetThreshold);
      setAnalytics(data);
      setMetadata(data.metadata || { source: 'Demo Dataset' });
    } catch (err) {
      // If no data loaded yet, load realistic sample data
      try {
        const sampleRes = await loadSampleData(targetThreshold);
        setAnalytics(sampleRes.analytics);
        setMetadata(sampleRes.metadata);
      } catch (innerErr) {
        setError(innerErr.message);
      }
    } finally {
      setLoading(false);
    }
  };

  const handleThresholdChange = async (newThreshold) => {
    setThreshold(newThreshold);
    setLoading(true);
    try {
      const data = await fetchAnalytics(newThreshold);
      setAnalytics(data);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const handleLoadSample = async () => {
    setLoading(true);
    try {
      const sampleRes = await loadSampleData(threshold);
      setAnalytics(sampleRes.analytics);
      setMetadata(sampleRes.metadata);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const handleUploadSuccess = (newAnalytics, newMeta, newThreshold) => {
    setAnalytics(newAnalytics);
    setMetadata(newMeta);
    if (newThreshold) setThreshold(newThreshold);
    setActiveTab('overview');
  };

  const tabs = [
    { id: 'overview', label: 'Class Overview', icon: LayoutDashboard },
    { id: 'subjects', label: 'Subject Insights', icon: BookOpen },
    { id: 'patterns', label: 'Pattern Detective', icon: Compass },
    { id: 'reports', label: 'Weekly & Monthly', icon: CalendarDays },
    { 
      id: 'students', 
      label: 'Student Directory', 
      icon: Users,
      badge: analytics?.defaulters?.length ? `${analytics.defaulters.length} Defaulters` : null,
      badgeColor: 'bg-amber-100 text-amber-800'
    },
    { id: 'google-sheets', label: 'Google Sheets Sync', icon: FileSpreadsheet }
  ];

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col selection:bg-sky-100 selection:text-sky-900">
      
      {/* Top Navigation */}
      <Navbar
        metadata={metadata}
        threshold={threshold}
        onThresholdChange={handleThresholdChange}
        onOpenUpload={() => setIsUploadOpen(true)}
        onLoadSample={handleLoadSample}
        loading={loading}
        students={analytics?.students || []}
        onSelectStudent={setSelectedStudentId}
      />

      {/* Main Container */}
      <main className="max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-6 flex-1 flex flex-col">
        
        {/* Navigation Tabs */}
        <div className="flex overflow-x-auto scrollbar-none space-x-2 border-b border-slate-200 pb-2 mb-6">
          {tabs.map((t) => {
            const Icon = t.icon;
            const isActive = activeTab === t.id;
            return (
              <button
                key={t.id}
                onClick={() => setActiveTab(t.id)}
                className={`flex items-center space-x-2 px-3.5 py-2 text-xs font-bold rounded-xl transition-all whitespace-nowrap ${
                  isActive
                    ? 'bg-slate-900 text-white shadow-sm'
                    : 'text-slate-600 hover:text-slate-900 hover:bg-slate-200/60'
                }`}
              >
                <Icon className={`w-4 h-4 ${isActive ? 'text-sky-400' : 'text-slate-400'}`} />
                <span>{t.label}</span>
                {t.badge && (
                  <span className={`text-[10px] px-1.5 py-0.5 rounded-full font-extrabold ${t.badgeColor}`}>
                    {t.badge}
                  </span>
                )}
              </button>
            );
          })}
        </div>

        {/* Global Loading Spinner */}
        {loading && !analytics && (
          <div className="py-20 flex flex-col items-center justify-center space-y-4">
            <div className="w-10 h-10 border-4 border-sky-600 border-t-transparent rounded-full animate-spin"></div>
            <p className="text-sm font-semibold text-slate-600">Analyzing Student Attendance System...</p>
          </div>
        )}

        {/* Global Error Notice */}
        {error && (
          <div className="p-4 bg-rose-50 border border-rose-200 rounded-2xl text-rose-800 text-xs flex items-center space-x-2 mb-6">
            <AlertCircle className="w-5 h-5 flex-shrink-0 text-rose-600" />
            <span>{error}</span>
          </div>
        )}

        {/* Tab Contents */}
        {analytics && !loading && (
          <div className="flex-1">
            {activeTab === 'overview' && (
              <OverviewTab
                analytics={analytics}
                threshold={threshold}
                onSelectStudent={setSelectedStudentId}
                onGoToTab={setActiveTab}
              />
            )}

            {activeTab === 'subjects' && (
              <SubjectTab
                analytics={analytics}
                threshold={threshold}
              />
            )}

            {activeTab === 'patterns' && (
              <PatternDetectiveTab
                analytics={analytics}
                threshold={threshold}
                onSelectStudent={setSelectedStudentId}
              />
            )}

            {activeTab === 'reports' && (
              <WeeklyMonthlyTab
                analytics={analytics}
                threshold={threshold}
              />
            )}

            {activeTab === 'students' && (
              <StudentDirectoryTab
                analytics={analytics}
                threshold={threshold}
                onSelectStudent={setSelectedStudentId}
              />
            )}

            {activeTab === 'google-sheets' && (
              <GoogleSheetsTab
                onSuccess={handleUploadSuccess}
                threshold={threshold}
              />
            )}
          </div>
        )}

      </main>

      {/* Upload Modal */}
      <UploadModal
        isOpen={isUploadOpen}
        onClose={() => setIsUploadOpen(false)}
        onSuccess={handleUploadSuccess}
        initialThreshold={threshold}
      />

      {/* Individual Student Drilldown Modal */}
      <StudentDetailModal
        studentId={selectedStudentId}
        threshold={threshold}
        onClose={() => setSelectedStudentId(null)}
      />

      {/* Footer */}
      <footer className="border-t border-slate-200 bg-white py-4 mt-auto">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 text-center text-xs text-slate-400">
          Attendi • Student Attendance Analysis & Decision Support System • Ready for Teacher Evaluation & Parent Reporting
        </div>
      </footer>

    </div>
  );
}
