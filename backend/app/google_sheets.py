import re
import io
import requests
import pandas as pd
from typing import Tuple, Dict, Any
from app.parser import parse_attendance_file

def extract_sheet_id_and_gid(url: str) -> Tuple[str, str]:
    """Extract spreadsheet ID and gid from various Google Sheets URL formats"""
    # Spreadsheet ID is between /d/ and /
    match_id = re.search(r"/d/([a-zA-Z0-9-_]+)", url)
    if not match_id:
        raise ValueError("Invalid Google Sheets URL: Could not find Spreadsheet ID.")
    
    sheet_id = match_id.group(1)
    
    # GID (sheet tab id)
    match_gid = re.search(r"[#&?]gid=([0-9]+)", url)
    gid = match_gid.group(1) if match_gid else "0"
    
    return sheet_id, gid

def fetch_google_sheet(sheet_url: str) -> Tuple[pd.DataFrame, Dict[str, Any]]:
    """
    Fetch attendance data directly from a Google Sheet via public CSV export link.
    Works for any sheet shared with 'Anyone with the link can view' or public sheets.
    """
    sheet_id, gid = extract_sheet_id_and_gid(sheet_url)
    export_url = f"https://docs.google.com/spreadsheets/d/{sheet_id}/export?format=csv&gid={gid}"
    
    try:
        response = requests.get(export_url, timeout=15)
        response.raise_for_status()
    except Exception as e:
        raise ValueError(
            f"Failed to access Google Sheet: {str(e)}. "
            "Please verify that the sheet sharing setting is set to 'Anyone with the link can view'."
        )

    file_bytes = response.content
    df, meta = parse_attendance_file(file_bytes, f"GoogleSheet_{sheet_id[:8]}.csv")
    meta["google_sheet_id"] = sheet_id
    meta["google_sheet_gid"] = gid
    meta["source"] = f"Google Sheet ({sheet_id[:8]}...)"
    return df, meta
