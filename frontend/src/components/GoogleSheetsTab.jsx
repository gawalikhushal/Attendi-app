import React, { useState } from 'react';
import { 
  FileSpreadsheet, 
  Link, 
  CheckCircle2, 
  AlertCircle, 
  Sparkles, 
  ExternalLink,
  RefreshCw,
  HelpCircle
} from 'lucide-react';
import { importGoogleSheet } from '../services/api';

export default function GoogleSheetsTab({ onSuccess, threshold }) {
  const [sheetUrl, setSheetUrl] = useState('');
  const [loading, setLoading] = useState(false);
  const [statusMessage, setStatusMessage] = useState(null);
  const [errorMessage, setErrorMessage] = useState(null);

  const handleSync = async (e) => {
    e.preventDefault();
    if (!sheetUrl.trim()) {
      setErrorMessage('Please provide a valid Google Sheet URL.');
      return;
    }

    setLoading(true);
    setErrorMessage(null);
    setStatusMessage(null);

    try {
      const res = await importGoogleSheet(sheetUrl.trim(), threshold);
      setStatusMessage('Google Sheet synced and parsed successfully!');
      onSuccess(res.analytics, res.metadata, threshold);
    } catch (err) {
      setErrorMessage(err.message || 'Failed to sync Google Sheet. Check sharing permissions.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="space-y-6 max-w-4xl mx-auto animate-in fade-in duration-200">
      
      {/* Header */}
      <div className="bg-white p-6 rounded-2xl border border-slate-200 shadow-sm">
        <div className="flex items-center space-x-3">
          <div className="p-3 bg-emerald-100 text-emerald-700 rounded-xl">
            <FileSpreadsheet className="w-6 h-6" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-bold text-slate-900">Google Sheets Live Sync</h3>
              <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-emerald-100 text-emerald-800 uppercase">
                Active Feature
              </span>
            </div>
            <p className="text-xs text-slate-500 mt-0.5">
              Connect your Google Sheets attendance document directly to refresh analytics without downloading or re-uploading Excel files.
            </p>
          </div>
        </div>
      </div>

      {/* Sync Form */}
      <div className="bg-white p-6 rounded-2xl border border-slate-200 shadow-sm">
        <form onSubmit={handleSync} className="space-y-4">
          
          <div>
            <label className="block text-xs font-bold text-slate-700 mb-1 flex items-center space-x-1.5">
              <Link className="w-3.5 h-3.5 text-slate-400" />
              <span>Google Sheet Shareable Link</span>
            </label>
            <input
              type="url"
              value={sheetUrl}
              onChange={(e) => setSheetUrl(e.target.value)}
              placeholder="https://docs.google.com/spreadsheets/d/1BxiMVs0XRA5nFMdKvBdBZjgmUUqptlbs74OgvE2upms/edit?gid=0"
              className="w-full text-xs px-3.5 py-2.5 border border-slate-300 rounded-xl focus:ring-2 focus:ring-emerald-500 focus:outline-none"
            />
            <p className="text-[11px] text-slate-400 mt-1">
              Supports any standard Google Sheets URL. Ensure sharing is enabled.
            </p>
          </div>

          {errorMessage && (
            <div className="flex items-start space-x-2 p-3 bg-rose-50 border border-rose-200 rounded-xl text-rose-800 text-xs">
              <AlertCircle className="w-4 h-4 text-rose-600 flex-shrink-0 mt-0.5" />
              <span>{errorMessage}</span>
            </div>
          )}

          {statusMessage && (
            <div className="flex items-start space-x-2 p-3 bg-emerald-50 border border-emerald-200 rounded-xl text-emerald-800 text-xs">
              <CheckCircle2 className="w-4 h-4 text-emerald-600 flex-shrink-0 mt-0.5" />
              <span>{statusMessage}</span>
            </div>
          )}

          <button
            type="submit"
            disabled={loading}
            className="w-full sm:w-auto px-5 py-2.5 text-xs font-bold text-white bg-emerald-600 hover:bg-emerald-700 disabled:opacity-50 rounded-xl shadow-md shadow-emerald-200 transition-all flex items-center justify-center space-x-2"
          >
            {loading ? (
              <>
                <div className="w-3.5 h-3.5 border-2 border-white border-t-transparent rounded-full animate-spin"></div>
                <span>Fetching & Crunching Google Sheet...</span>
              </>
            ) : (
              <>
                <RefreshCw className="w-3.5 h-3.5 mr-1" />
                <span>Sync & Update Dashboard</span>
              </>
            )}
          </button>

        </form>
      </div>

      {/* Setup Guide */}
      <div className="bg-slate-50 border border-slate-200 rounded-2xl p-6">
        <h4 className="text-xs font-bold uppercase tracking-wider text-slate-700 mb-3 flex items-center space-x-1.5">
          <HelpCircle className="w-4 h-4 text-slate-400" />
          <span>How to enable Google Sheet Live Sync in 30 seconds</span>
        </h4>

        <div className="space-y-3 text-xs text-slate-600">
          <div className="flex items-start space-x-3">
            <span className="w-5 h-5 rounded-full bg-emerald-100 text-emerald-800 flex items-center justify-center font-bold text-[10px] flex-shrink-0">
              1
            </span>
            <p>
              Open your Google Sheet containing the student attendance (ensure columns match either Detailed Log or Timetable Matrix format).
            </p>
          </div>

          <div className="flex items-start space-x-3">
            <span className="w-5 h-5 rounded-full bg-emerald-100 text-emerald-800 flex items-center justify-center font-bold text-[10px] flex-shrink-0">
              2
            </span>
            <p>
              Click the green <b>Share</b> button in the top right corner of Google Sheets. Under <i>General access</i>, select <b>Anyone with the link can view</b>.
            </p>
          </div>

          <div className="flex items-start space-x-3">
            <span className="w-5 h-5 rounded-full bg-emerald-100 text-emerald-800 flex items-center justify-center font-bold text-[10px] flex-shrink-0">
              3
            </span>
            <p>
              Click <b>Copy link</b>, paste it in the box above, and click <b>Sync & Update Dashboard</b>. Whenever teachers update attendance in Google Sheets, simply click sync to get fresh analysis!
            </p>
          </div>
        </div>
      </div>

    </div>
  );
}
