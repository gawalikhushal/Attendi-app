/**
 * ATTENDI - Google Apps Script Webhook for College Attendance Spreadsheet
 * Matches the official polytechnic multi-tab register format (e.g. AIML Attendance Odd sem 2026-27)
 *
 * TABS: "SY AIML-A", "SY AIML-B", "SY AIML-C", "SY AIML-D", "SY AIML-E", "SY AIML-F", "TY AIML-A", etc.
 *
 * HOW TO DEPLOY:
 * 1. Open your Google Spreadsheet (e.g. "AIML Attendance Odd sem 2026-27").
 * 2. Click Extensions > Apps Script.
 * 3. Delete any code in Code.gs, paste this entire file, and click Save (Ctrl+S).
 * 4. Click Deploy > New deployment.
 * 5. Select type: "Web app".
 * 6. Description: "Attendi Multi-Tab Live Sync".
 * 7. Execute as: "Me (your email)".
 * 8. Who has access: "Anyone" (allows the Android app to post without OAuth prompt).
 * 9. Click Deploy > Authorize access.
 * 10. Copy the Web app URL and paste it into Attendi Admin Desk > "Master Sheets & Cloud" > Webhook URL!
 */

function doPost(e) {
  try {
    if (!e || !e.postData || !e.postData.contents) {
      return jsonResponse({ status: "error", message: "No data payload received" }, 400);
    }

    var payload = JSON.parse(e.postData.contents);
    var ss = SpreadsheetApp.getActiveSpreadsheet();

    // Handling Single Student Upsert
    if (payload.action === "upsert_student") {
      var tabName = payload.tab_name || (payload.year + " AIML-" + payload.division);
      var sheet = ss.getSheetByName(tabName) || ss.insertSheet(tabName);
      if (sheet.getLastRow() < 3) initializeSheetFormat(sheet, tabName);
      var roll = parseInt(payload.roll_number || payload.rollNumber, 10);
      var name = (payload.name || "").toUpperCase();
      var enroll = payload.enrollment_no || payload.enrollmentNo || "";
      var phone = payload.contact || payload.student_contact || "";
      var pContact = payload.parent_contact || payload.parentContact || "";
      var mContact = payload.mother_contact || payload.motherContact || "";

      var row = -1;
      if (sheet.getLastRow() >= 4) {
        var rolls = sheet.getRange(4, 1, sheet.getLastRow() - 3, 1).getValues();
        for (var r = 0; r < rolls.length; r++) {
          if (parseInt(rolls[r][0], 10) === roll) {
            row = r + 4;
            break;
          }
        }
      }
      if (row === -1) {
        row = Math.max(sheet.getLastRow() + 1, 4);
      }
      sheet.getRange(row, 1, 1, 6).setValues([[roll, enroll, name, phone, pContact, mContact]]);
      return jsonResponse({ status: "success", message: "Student saved to " + tabName + " row " + row });
    }

    // 1. Identify Target Tab (e.g. "SY AIML-D")
    var tabName = payload.tab_name || (payload.year + " AIML-" + payload.division);
    var sheet = ss.getSheetByName(tabName);

    // If tab doesn't exist, create and format it
    if (!sheet) {
      sheet = ss.insertSheet(tabName);
      initializeSheetFormat(sheet, tabName);
    }

    // 2. Ensure Student Roster is Populated in Columns A to F
    var rollToRowMap = getOrCreateStudentRows(sheet, payload.records);

    // 3. Find or Create Column for this Date + Time Slot
    var dateStr = payload.date || Utilities.formatDate(new Date(), "GMT+5:30", "dd/MM/yyyy");
    var timeSlotStr = cleanTimeSlot(payload.time_slot || payload.period || "Period");
    var subjectStr = payload.subject || "Subject";

    var targetCol = findOrCreateSlotColumn(sheet, dateStr, timeSlotStr, subjectStr);

    // 4. Fill Attendance (1 for Present / 0 for Absent) with Colors
    var lastRow = sheet.getLastRow();
    var records = payload.records || [];

    for (var i = 0; i < records.length; i++) {
      var rec = records[i];
      var roll = parseInt(rec.roll_number, 10);
      var rowIndex = rollToRowMap[roll];

      if (rowIndex && rowIndex >= 4) {
        var cell = sheet.getRange(rowIndex, targetCol);
        var isPresent = (rec.is_present === true || rec.is_present === "true" || rec.is_present === 1 || rec.is_present === "1");

        if (isPresent) {
          cell.setValue(1);
          cell.setBackground("#00FF00"); // Solid Green matching the manual sheet
          cell.setFontColor("#000000");
        } else {
          cell.setValue(0);
          cell.setBackground("#FF0000"); // Solid Red matching the manual sheet
          cell.setFontColor("#FFFFFF");
        }
        cell.setHorizontalAlignment("center");
        cell.setFontWeight("bold");
      }
    }

    return jsonResponse({
      status: "success",
      message: "Successfully updated " + tabName + " for " + dateStr + " (" + timeSlotStr + ") - " + subjectStr,
      tab: tabName,
      column: targetCol
    });

  } catch (err) {
    return jsonResponse({ status: "error", message: err.toString() }, 500);
  }
}

function doGet(e) {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var action = (e && e.parameter && e.parameter.action) ? e.parameter.action : "";

  // 1. Get All Students Across Division Tabs
  if (action === "get_students") {
    var allStudents = [];
    var sheets = ss.getSheets();
    for (var s = 0; s < sheets.length; s++) {
      var sh = sheets[s];
      var name = sh.getName();
      // Match tabs like "SY AIML A", "SY AIML-D", "TY AIML A"
      if (name.indexOf("AIML") !== -1 && sh.getLastRow() >= 4) {
        var parts = name.split(" ");
        var year = parts[0] || "SY";
        var divPart = parts[parts.length - 1].replace("AIML-", "").replace("AIML", "").trim();
        var div = divPart.length > 0 ? divPart : "A";

        var data = sh.getRange(4, 1, sh.getLastRow() - 3, 6).getValues();
        for (var r = 0; r < data.length; r++) {
          var roll = parseInt(data[r][0], 10);
          var stName = data[r][2] ? data[r][2].toString().trim() : "";
          if (!isNaN(roll) && stName.length > 0) {
            allStudents.push({
              id: (roll + (year === "SY" ? 2000 : 3000)),
              roll_number: roll,
              name: stName,
              enrollment_no: data[r][1] ? data[r][1].toString().trim() : "",
              year: year,
              division: div,
              student_contact: data[r][3] ? data[r][3].toString().trim() : "",
              parent_contact: data[r][4] ? data[r][4].toString().trim() : "",
              mother_contact: data[r][5] ? data[r][5].toString().trim() : ""
            });
          }
        }
      }
    }
    return jsonResponse({ status: "success", count: allStudents.length, students: allStudents });
  }

  // 2. Get All Faculty & Access Status
  if (action === "get_teachers") {
    var facultySheet = ss.getSheetByName("FACULTY_ROLES");
    var teachers = [];
    if (facultySheet && facultySheet.getLastRow() >= 2) {
      var tData = facultySheet.getRange(2, 1, facultySheet.getLastRow() - 1, 9).getValues();
      for (var t = 0; t < tData.length; t++) {
        teachers.push({
          id: t + 1,
          name: tData[t][0],
          email: tData[t][1],
          phone: tData[t][2],
          is_access_granted: (tData[t][3] === true || tData[t][3] === 1 || tData[t][3] === "TRUE"),
          is_class_teacher: (tData[t][4] === true || tData[t][4] === 1 || tData[t][4] === "TRUE"),
          assigned_class_year: tData[t][5],
          assigned_class_division: tData[t][6],
          assigned_subjects_raw: tData[t][7]
        });
      }
    }
    return jsonResponse({ status: "success", count: teachers.length, teachers: teachers });
  }

  return jsonResponse({
    status: "online",
    service: "Attendi Google Spreadsheet Multi-Tab & Real-Time Sync Service",
    timestamp: new Date().toISOString()
  });
}

/**
 * Initializes a new division sheet matching the exact college register format
 */
function initializeSheetFormat(sheet, tabName) {
  // Set tab color to blue
  sheet.setTabColor("#2563EB");

  // Row 1: Merged Title Info
  sheet.getRange("A1:F1").merge();
  sheet.getRange("A1").setValue(tabName + " ATTENDANCE REGISTER");
  sheet.getRange("A1").setFontWeight("bold").setFontSize(11).setHorizontalAlignment("center");
  sheet.getRange("A1:F1").setBackground("#E0F7FA"); // Light cyan

  // Row 2: Standard Register Headers (Columns A to F)
  var headersRow2 = [
    ["Roll No.", "ENROLLMENT NUMBER", "student name", "Student contact", "Parents contact", "Mother's Contact."]
  ];
  sheet.getRange("A2:F2").setValues(headersRow2);
  sheet.getRange("A2:F2").setFontWeight("bold").setFontSize(10).setHorizontalAlignment("center");
  sheet.getRange("A2:F2").setBackground("#FCE4D6"); // Peach header background matching manual sheet

  // Row 3: Type Row
  sheet.getRange("A3:F3").setValue("");
  sheet.getRange("C3").setValue("TH / PR / TUT");
  sheet.getRange("A3:F3").setBackground("#EDEDED").setFontWeight("bold").setHorizontalAlignment("center");

  // Freeze First 6 Columns & First 3 Rows
  sheet.setFrozenRows(3);
  sheet.setFrozenColumns(6);

  // Set default column widths
  sheet.setColumnWidth(1, 65);  // Roll No
  sheet.setColumnWidth(2, 130); // Enrollment Number
  sheet.setColumnWidth(3, 240); // Student Name
  sheet.setColumnWidth(4, 110); // Student contact
  sheet.setColumnWidth(5, 110); // Parents contact
  sheet.setColumnWidth(6, 110); // Mother's Contact
}

/**
 * Ensures student rows exist in Columns A to F.
 * Returns a map of Roll Number -> Row Index (1-based)
 */
function getOrCreateStudentRows(sheet, records) {
  var rollMap = {};
  var lastRow = sheet.getLastRow();

  // If rows 4+ already exist, read existing students
  if (lastRow >= 4) {
    var rollValues = sheet.getRange(4, 1, lastRow - 3, 1).getValues();
    for (var r = 0; r < rollValues.length; r++) {
      var rollVal = parseInt(rollValues[r][0], 10);
      if (!isNaN(rollVal)) {
        rollMap[rollVal] = r + 4;
      }
    }
  }

  // If no students found in sheet yet, insert from payload
  if (Object.keys(rollMap).length === 0 && records && records.length > 0) {
    var rowsToInsert = [];
    var sortedRecs = records.slice().sort(function(a, b) {
      return parseInt(a.roll_number, 10) - parseInt(b.roll_number, 10);
    });

    for (var i = 0; i < sortedRecs.length; i++) {
      var rec = sortedRecs[i];
      var roll = parseInt(rec.roll_number, 10);
      var rowIdx = i + 4;
      rollMap[roll] = rowIdx;

      rowsToInsert.push([
        roll,
        rec.enrollment_no || "",
        (rec.name || "").toUpperCase(),
        rec.student_contact || "",
        rec.parent_contact || "",
        rec.mother_contact || ""
      ]);
    }

    if (rowsToInsert.length > 0) {
      var targetRange = sheet.getRange(4, 1, rowsToInsert.length, 6);
      targetRange.setValues(rowsToInsert);
      sheet.getRange(4, 1, rowsToInsert.length, 1).setHorizontalAlignment("center");
      sheet.getRange(4, 2, rowsToInsert.length, 1).setNumberFormat("@").setHorizontalAlignment("center");
      sheet.getRange(4, 4, rowsToInsert.length, 3).setNumberFormat("@").setHorizontalAlignment("center");
    }
  }

  return rollMap;
}

/**
 * Finds if this date + time slot column already exists;
 * If yes, returns existing column index (prevents duplicates).
 * If no, appends column headers at next available column.
 */
function findOrCreateSlotColumn(sheet, dateStr, timeSlotStr, subjectStr) {
  var lastCol = sheet.getLastColumn();

  // Check columns starting at column 7 (G)
  if (lastCol >= 7) {
    var dateRow = sheet.getRange(1, 7, 1, lastCol - 6).getValues()[0];
    var slotRow = sheet.getRange(2, 7, 1, lastCol - 6).getValues()[0];

    for (var c = 0; c < slotRow.length; c++) {
      var colIdx = c + 7;
      var curDate = dateRow[c] ? dateRow[c].toString().trim() : "";
      var curSlot = slotRow[c] ? slotRow[c].toString().trim() : "";

      // Match time slot and date
      if (curSlot === timeSlotStr && (curDate === dateStr || curDate === "")) {
        // Update subject row in case it changed
        sheet.getRange(3, colIdx).setValue(subjectStr);
        return colIdx;
      }
    }
  }

  // Create new column at lastCol + 1
  var newCol = Math.max(lastCol + 1, 7);

  // Set Row 1 Date
  var dateCell = sheet.getRange(1, newCol);
  dateCell.setValue(dateStr);
  dateCell.setFontWeight("bold").setFontSize(10).setHorizontalAlignment("center");
  dateCell.setBackground("#00FFFF"); // Cyan date header

  // Set Row 2 Time Slot
  var slotCell = sheet.getRange(2, newCol);
  slotCell.setValue(timeSlotStr);
  slotCell.setFontWeight("bold").setFontSize(9).setHorizontalAlignment("center");
  slotCell.setBackground("#FCE4D6");

  // Set Row 3 Subject Code
  var subjCell = sheet.getRange(3, newCol);
  subjCell.setValue(subjectStr);
  subjCell.setFontWeight("bold").setFontSize(9).setHorizontalAlignment("center");
  subjCell.setBackground("#EDEDED");

  sheet.setColumnWidth(newCol, 75);

  return newCol;
}

function cleanTimeSlot(slot) {
  return slot
    .replace(" - ", " TO ")
    .replace("AM", "")
    .replace("PM", "")
    .trim();
}

function jsonResponse(obj, statusCode) {
  return ContentService.createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
