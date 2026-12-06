# How to Connect Attendi App to Google Sheets (2 Minutes Setup)

Follow these simple steps to have the Attendi Android app automatically sync attendance rows directly into your personal Google Sheet in the cloud:

---

## Step 1: Open Google Sheets
1. Open [Google Sheets](https://sheets.new) and create a new blank spreadsheet.
2. Name it (e.g. `Student Attendance 2026`).

---

## Step 2: Add the Apps Script Webhook
1. In Google Sheets, click on **Extensions** -> **Apps Script**.
2. Delete any existing code in the editor and paste the following script:

```javascript
function doPost(e) {
  try {
    var sheet = SpreadsheetApp.getActiveSpreadsheet().getActiveSheet();
    var data = JSON.parse(e.postData.contents);
    var records = data.records;
    
    // Add header row if sheet is empty
    if (sheet.getLastRow() === 0) {
      sheet.appendRow(["Date", "Year", "Division", "Subject", "Roll Number", "Student Name", "Status"]);
      sheet.getRange(1, 1, 1, 7).setFontWeight("bold").setBackground("#EEF2FF");
    }
    
    // Append attendance records
    for (var i = 0; i < records.length; i++) {
      var r = records[i];
      sheet.appendRow([
        data.date,
        data.year,
        data.division,
        data.subject,
        r.roll_number,
        r.name,
        r.is_present ? "Present" : "Absent"
      ]);
    }
    
    return ContentService.createTextOutput(JSON.stringify({
      status: "success",
      rows_added: records.length
    })).setMimeType(ContentService.MimeType.JSON);
    
  } catch (error) {
    return ContentService.createTextOutput(JSON.stringify({
      status: "error",
      message: error.toString()
    })).setMimeType(ContentService.MimeType.JSON);
  }
}
```

---

## Step 3: Deploy as Web App
1. Click the blue **Deploy** button (top right) -> **New deployment**.
2. Click the gear icon next to "Select type" and choose **Web app**.
3. Fill in:
   - **Description**: `Attendi Sync`
   - **Execute as**: `Me`
   - **Who has access**: `Anyone` *(Crucial so the mobile app can post data)*
4. Click **Deploy**, grant permissions with your Google account.
5. Copy the generated **Web app URL** (e.g. `https://script.google.com/macros/s/AKfycb.../exec`).

---

## Step 4: Paste into Attendi Android App
1. In the Attendi app, tap the **☁️ (Cloud)** icon in the top header.
2. Paste your URL into the **Google Sheet Webhook (Optional)** field.
3. Tap **Save Settings**.
4. That's it! Every time you take attendance and tap **Save & Sync**, all student attendance rows are automatically appended into your live Google Sheet in real time!
