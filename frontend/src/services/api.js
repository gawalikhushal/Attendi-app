const API_BASE = '/api';

export async function fetchHealth() {
  const res = await fetch(`${API_BASE}/health`);
  if (!res.ok) throw new Error('Failed to fetch health status');
  return res.json();
}

export async function fetchAnalytics(thresholdPct = 75.0) {
  const res = await fetch(`${API_BASE}/analytics?threshold_pct=${thresholdPct}`);
  if (!res.ok) {
    const err = await res.json().catch(() => ({ detail: 'Failed to fetch analytics' }));
    throw new Error(err.detail || 'Failed to fetch analytics');
  }
  return res.json();
}

export async function loadSampleData(thresholdPct = 75.0) {
  const res = await fetch(`${API_BASE}/load-sample?threshold_pct=${thresholdPct}`, {
    method: 'POST'
  });
  if (!res.ok) {
    const err = await res.json().catch(() => ({ detail: 'Failed to load sample dataset' }));
    throw new Error(err.detail || 'Failed to load sample dataset');
  }
  return res.json();
}

export async function uploadAttendanceFile(file, thresholdPct = 75.0, institutionName = 'Government Polytechnic & Engineering College', sheetName = null) {
  const formData = new FormData();
  formData.append('file', file);
  formData.append('threshold_pct', thresholdPct);
  formData.append('institution_name', institutionName);
  if (sheetName) {
    formData.append('sheet_name', sheetName);
  }

  const res = await fetch(`${API_BASE}/upload`, {
    method: 'POST',
    body: formData
  });

  if (!res.ok) {
    const err = await res.json().catch(() => ({ detail: 'Failed to upload attendance file' }));
    throw new Error(err.detail || 'Failed to upload attendance file');
  }
  return res.json();
}

export async function fetchStudentDetail(studentId, thresholdPct = 75.0) {
  const res = await fetch(`${API_BASE}/student/${studentId}?threshold_pct=${thresholdPct}`);
  if (!res.ok) {
    const err = await res.json().catch(() => ({ detail: 'Failed to fetch student details' }));
    throw new Error(err.detail || 'Failed to fetch student details');
  }
  return res.json();
}

export function getStudentPdfUrl(studentId, thresholdPct = 75.0, institutionName = '') {
  return `${API_BASE}/student/${studentId}/pdf?threshold_pct=${thresholdPct}&institution_name=${encodeURIComponent(institutionName)}`;
}

export function getDefaultersZipUrl(thresholdPct = 75.0, institutionName = '') {
  return `${API_BASE}/defaulters/pdf-zip?threshold_pct=${thresholdPct}&institution_name=${encodeURIComponent(institutionName)}`;
}

export async function importGoogleSheet(sheetUrl, thresholdPct = 75.0) {
  const res = await fetch(`${API_BASE}/google-sheets/import?threshold_pct=${thresholdPct}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ sheet_url: sheetUrl })
  });

  if (!res.ok) {
    const err = await res.json().catch(() => ({ detail: 'Failed to sync Google Sheet' }));
    throw new Error(err.detail || 'Failed to sync Google Sheet');
  }
  return res.json();
}

export function getCollegeTemplateUrl() {
  return `${API_BASE}/templates/college-format`;
}

export function getDetailedLogTemplateUrl() {
  return `${API_BASE}/templates/detailed-log`;
}

export function getMatrixTemplateUrl() {
  return `${API_BASE}/templates/matrix`;
}
