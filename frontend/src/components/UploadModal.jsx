import React, { useState, useRef } from 'react';
import { 
  X, 
  UploadCloud, 
  FileSpreadsheet, 
  Download, 
  CheckCircle, 
  AlertCircle,
  Building2,
  Percent,
  Layers,
  Sparkles
} from 'lucide-react';
import { 
  uploadAttendanceFile, 
  getCollegeTemplateUrl,
  getDetailedLogTemplateUrl, 
  getMatrixTemplateUrl 
} from '../services/api';

export default function UploadModal({ isOpen, onClose, onSuccess, initialThreshold = 75 }) {
  const [file, setFile] = useState(null);
  const [institutionName, setInstitutionName] = useState('Government Polytechnic & Engineering College');
  const [threshold, setThreshold] = useState(initialThreshold);
  const [sheetName, setSheetName] = useState('');
  const [isUploading, setIsUploading] = useState(false);
  const [errorMessage, setErrorMessage] = useState('');
  const [isDragOver, setIsDragOver] = useState(false);
  
  const fileInputRef = useRef(null);

  if (!isOpen) return null;

  const handleDragOver = (e) => {
    e.preventDefault();
    setIsDragOver(true);
  };

  const handleDragLeave = () => {
    setIsDragOver(false);
  };

  const handleDrop = (e) => {
    e.preventDefault();
    setIsDragOver(false);
    if (e.dataTransfer.files && e.dataTransfer.files.length > 0) {
      const droppedFile = e.dataTransfer.files[0];
      validateAndSetFile(droppedFile);
    }
  };

  const handleFileChange = (e) => {
    if (e.target.files && e.target.files.length > 0) {
      validateAndSetFile(e.target.files[0]);
    }
  };

  const validateAndSetFile = (selectedFile) => {
    setErrorMessage('');
    const ext = selectedFile.name.split('.').pop().toLowerCase();
    if (!['xlsx', 'xls', 'csv'].includes(ext)) {
      setErrorMessage('Please upload a valid Excel file (.xlsx, .xls) or CSV (.csv)');
      return;
    }
    setFile(selectedFile);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!file) {
      setErrorMessage('Please select a file first.');
      return;
    }

    setIsUploading(true);
    setErrorMessage('');

    try {
      const res = await uploadAttendanceFile(file, threshold, institutionName, sheetName.trim() || null);
      onSuccess(res.analytics, res.metadata, threshold);
      onClose();
    } catch (err) {
      setErrorMessage(err.message || 'Failed to upload and parse attendance file');
    } finally {
      setIsUploading(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 overflow-y-auto bg-slate-900/60 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl shadow-2xl max-w-xl w-full border border-slate-100 overflow-hidden animate-in fade-in zoom-in-95 duration-200">
        
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-4 border-b border-slate-100 bg-slate-50/50">
          <div className="flex items-center space-x-2">
            <div className="p-2 bg-sky-100 text-sky-700 rounded-lg">
              <FileSpreadsheet className="w-5 h-5" />
            </div>
            <div>
              <h3 className="text-lg font-bold text-slate-900">Upload Attendance Sheet</h3>
              <p className="text-xs text-slate-500">Supports College Timetable Matrix, Detailed Log & CSV</p>
            </div>
          </div>
          <button 
            onClick={onClose}
            className="text-slate-400 hover:text-slate-600 p-1.5 rounded-lg hover:bg-slate-100 transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Form Body */}
        <form onSubmit={handleSubmit} className="p-6 space-y-5">
          
          {/* Error Banner */}
          {errorMessage && (
            <div className="flex items-center space-x-2 p-3.5 bg-rose-50 border border-rose-200 rounded-xl text-rose-800 text-sm">
              <AlertCircle className="w-5 h-5 flex-shrink-0 text-rose-600" />
              <span>{errorMessage}</span>
            </div>
          )}

          {/* Drag & Drop Box */}
          <div
            onDragOver={handleDragOver}
            onDragLeave={handleDragLeave}
            onDrop={handleDrop}
            onClick={() => fileInputRef.current?.click()}
            className={`border-2 border-dashed rounded-xl p-6 text-center cursor-pointer transition-all ${
              isDragOver 
                ? 'border-sky-500 bg-sky-50/60' 
                : file 
                  ? 'border-emerald-400 bg-emerald-50/30' 
                  : 'border-slate-300 hover:border-sky-400 hover:bg-slate-50'
            }`}
          >
            <input
              type="file"
              ref={fileInputRef}
              onChange={handleFileChange}
              accept=".xlsx,.xls,.csv"
              className="hidden"
            />
            
            {file ? (
              <div className="flex flex-col items-center space-y-2 text-emerald-700">
                <CheckCircle className="w-10 h-10 text-emerald-600" />
                <span className="font-semibold text-sm text-slate-800">{file.name}</span>
                <span className="text-xs text-slate-500">{(file.size / 1024).toFixed(1)} KB • Click or drop to replace</span>
              </div>
            ) : (
              <div className="flex flex-col items-center space-y-2">
                <div className="p-3 bg-sky-50 text-sky-600 rounded-full">
                  <UploadCloud className="w-7 h-7" />
                </div>
                <div>
                  <p className="text-sm font-semibold text-slate-700">
                    Click to browse or drag & drop your Excel file
                  </p>
                  <p className="text-xs text-slate-400 mt-0.5">
                    Auto-detects College Timetables (Dates, Slots, Subjects & Contacts)
                  </p>
                </div>
              </div>
            )}
          </div>

          {/* Configuration Fields */}
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div className="sm:col-span-2">
              <label className="block text-xs font-semibold text-slate-700 mb-1 flex items-center space-x-1">
                <Building2 className="w-3.5 h-3.5 text-slate-400" />
                <span>Institution / College Name</span>
              </label>
              <input
                type="text"
                value={institutionName}
                onChange={(e) => setInstitutionName(e.target.value)}
                placeholder="e.g. Government Engineering College"
                className="w-full text-xs px-3 py-2 border border-slate-300 rounded-lg focus:ring-2 focus:ring-sky-500 focus:outline-none"
              />
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1 flex items-center space-x-1">
                <Percent className="w-3.5 h-3.5 text-slate-400" />
                <span>Target (%)</span>
              </label>
              <input
                type="number"
                min={50}
                max={95}
                value={threshold}
                onChange={(e) => setThreshold(Number(e.target.value))}
                className="w-full text-xs px-3 py-2 border border-slate-300 rounded-lg focus:ring-2 focus:ring-sky-500 focus:outline-none"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1 flex items-center space-x-1">
              <Layers className="w-3.5 h-3.5 text-slate-400" />
              <span>Division / Sheet Tab Name (Optional)</span>
            </label>
            <input
              type="text"
              value={sheetName}
              onChange={(e) => setSheetName(e.target.value)}
              placeholder="e.g. SY AIML-D (leave blank for first sheet)"
              className="w-full text-xs px-3 py-2 border border-slate-300 rounded-lg focus:ring-2 focus:ring-sky-500 focus:outline-none"
            />
            <span className="text-[11px] text-slate-400">If your Excel file contains tabs for multiple divisions (e.g. SY AIML A, B, C, D)</span>
          </div>

          {/* Template Download Section */}
          <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-200">
            <p className="text-xs font-semibold text-slate-700 mb-2 flex items-center space-x-1">
              <Sparkles className="w-3.5 h-3.5 text-amber-500" />
              <span>Download Ready Excel Templates:</span>
            </p>
            <div className="flex flex-wrap gap-2">
              <a
                href={getCollegeTemplateUrl()}
                download
                className="inline-flex items-center px-2.5 py-1.5 text-xs font-semibold text-emerald-800 bg-emerald-50 border border-emerald-200 rounded-lg hover:bg-emerald-100 transition-colors shadow-sm"
              >
                <Download className="w-3 h-3 mr-1 text-emerald-600" />
                College Multi-Row Format (.xlsx)
              </a>
              <a
                href={getDetailedLogTemplateUrl()}
                download
                className="inline-flex items-center px-2.5 py-1.5 text-xs font-medium text-slate-700 bg-white border border-slate-200 rounded-lg hover:bg-slate-100 transition-colors"
              >
                <Download className="w-3 h-3 mr-1 text-sky-600" />
                Detailed Log (.xlsx)
              </a>
              <a
                href={getMatrixTemplateUrl()}
                download
                className="inline-flex items-center px-2.5 py-1.5 text-xs font-medium text-slate-700 bg-white border border-slate-200 rounded-lg hover:bg-slate-100 transition-colors"
              >
                <Download className="w-3 h-3 mr-1 text-indigo-600" />
                Matrix Timetable (.xlsx)
              </a>
            </div>
          </div>

          {/* Footer Actions */}
          <div className="flex items-center justify-end space-x-3 pt-2 border-t border-slate-100">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 text-xs font-semibold text-slate-600 hover:text-slate-800 hover:bg-slate-100 rounded-lg transition-colors"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isUploading || !file}
              className="px-5 py-2 text-xs font-semibold text-white bg-sky-600 hover:bg-sky-700 disabled:opacity-50 disabled:cursor-not-allowed rounded-lg shadow-sm shadow-sky-200 transition-all flex items-center space-x-1.5"
            >
              {isUploading ? (
                <>
                  <div className="w-3.5 h-3.5 border-2 border-white border-t-transparent rounded-full animate-spin"></div>
                  <span>Parsing Sheet & Timetable...</span>
                </>
              ) : (
                <span>Analyze Attendance</span>
              )}
            </button>
          </div>

        </form>

      </div>
    </div>
  );
}
