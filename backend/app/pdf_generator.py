import io
import zipfile
from datetime import datetime
from typing import List, Optional
import pandas as pd

from reportlab.lib.pagesizes import letter, A4
from reportlab.lib import colors
from reportlab.lib.styles import getSampleStyleSheet, ParagraphStyle
from reportlab.lib.units import inch
from reportlab.platypus import SimpleDocTemplate, Paragraph, Spacer, Table, TableStyle, HRFlowable, KeepTogether

from app.analytics import get_student_detail
from app.models import StudentDetailResponse

def generate_student_pdf(detail: StudentDetailResponse, institution_name: str = "Engineering & Technology Attendance Cell") -> bytes:
    """Generate a clean, high-resolution official Parent Attendance Report PDF in memory"""
    buffer = io.BytesIO()
    doc = SimpleDocTemplate(
        buffer,
        pagesize=A4,
        rightMargin=36,
        leftMargin=36,
        topMargin=36,
        bottomMargin=36
    )

    styles = getSampleStyleSheet()
    
    # Custom styles
    primary_color = colors.HexColor("#1E3A8A")  # Deep Royal Blue
    danger_color = colors.HexColor("#DC2626")   # Strong Red
    warning_color = colors.HexColor("#D97706")  # Amber
    success_color = colors.HexColor("#059669")  # Emerald Green
    neutral_bg = colors.HexColor("#F8FAFC")     # Soft Gray
    border_color = colors.HexColor("#CBD5E1")

    title_style = ParagraphStyle(
        'DocTitle',
        parent=styles['Normal'],
        fontName='Helvetica-Bold',
        fontSize=17,
        leading=21,
        textColor=primary_color,
        alignment=1  # Centered
    )
    
    sub_title_style = ParagraphStyle(
        'DocSubTitle',
        parent=styles['Normal'],
        fontName='Helvetica',
        fontSize=10.5,
        leading=13,
        textColor=colors.HexColor("#475569"),
        alignment=1
    )

    section_header_style = ParagraphStyle(
        'SectionHeader',
        parent=styles['Normal'],
        fontName='Helvetica-Bold',
        fontSize=11,
        leading=15,
        textColor=primary_color,
        spaceAfter=4
    )

    body_style = ParagraphStyle(
        'BodyDark',
        parent=styles['Normal'],
        fontName='Helvetica',
        fontSize=9,
        leading=12,
        textColor=colors.HexColor("#1E293B")
    )

    body_bold_style = ParagraphStyle(
        'BodyDarkBold',
        parent=styles['Normal'],
        fontName='Helvetica-Bold',
        fontSize=9,
        leading=12,
        textColor=colors.HexColor("#1E293B")
    )

    elements = []

    # 1. Header & Institutional Banner
    elements.append(Paragraph(institution_name.upper(), title_style))
    elements.append(Spacer(1, 3))
    elements.append(Paragraph("OFFICIAL STUDENT ATTENDANCE & BEHAVIORAL ANALYSIS REPORT", sub_title_style))
    elements.append(Paragraph(f"Issued on: {datetime.now().strftime('%B %d, %Y')} | Division Attendance Record", ParagraphStyle(
        'DateNotice', parent=styles['Normal'], fontName='Helvetica-Oblique', fontSize=8, leading=10, textColor=colors.HexColor("#64748B"), alignment=1
    )))
    elements.append(Spacer(1, 8))
    elements.append(HRFlowable(width="100%", thickness=1.5, color=primary_color, spaceBefore=2, spaceAfter=10))

    # 2. Student Info & KPI Summary Box
    s = detail.student
    
    # Determine risk badge color
    if s.risk_level == "Critical":
        badge_bg = danger_color
        badge_text = "CRITICAL DEFICIT (<65%)"
    elif s.risk_level == "Warning":
        badge_bg = warning_color
        badge_text = "ATTENDANCE WARNING (<75%)"
    else:
        badge_bg = success_color
        badge_text = "SATISFACTORY (>=75%)"

    info_data = [
        [
            Paragraph(f"<b>Student Name:</b> {s.name}", body_style),
            Paragraph(f"<b>Roll No:</b> {s.student_id}", body_style),
            Paragraph(f"<b>ZPRN / Enrollment:</b> {s.enrollment_no or s.student_id}", body_style)
        ],
        [
            Paragraph(f"<b>Division / Class:</b> {s.grade_class}", body_style),
            Paragraph(f"<b>Total Lectures:</b> {s.total_sessions}", body_style),
            Paragraph(f"<b>Attended:</b> {s.attended_sessions} ({s.attendance_pct}%)", body_style)
        ],
        [
            Paragraph(f"<b>Total Absent:</b> {s.absent_sessions}", body_style),
            Paragraph(f"<b>Streak:</b> {s.consecutive_absent_streak} Day(s)", body_style),
            Paragraph(f"<b>Status:</b> {badge_text}", ParagraphStyle('StBadge', parent=body_bold_style, textColor=badge_bg))
        ]
    ]

    info_table = Table(info_data, colWidths=[185, 170, 170])
    info_table.setStyle(TableStyle([
        ('BACKGROUND', (0, 0), (-1, -1), neutral_bg),
        ('BOX', (0, 0), (-1, -1), 1, border_color),
        ('INNERGRID', (0, 0), (-1, -1), 0.5, border_color),
        ('TOPPADDING', (0, 0), (-1, -1), 5),
        ('BOTTOMPADDING', (0, 0), (-1, -1), 5),
        ('LEFTPADDING', (0, 0), (-1, -1), 7),
        ('RIGHTPADDING', (0, 0), (-1, -1), 7),
    ]))
    elements.append(info_table)
    elements.append(Spacer(1, 12))

    # 3. Subject-wise Breakdown Table
    elements.append(Paragraph("1. Subject-Wise Attendance Breakdown", section_header_style))
    subj_rows = [
        [
            Paragraph("<b>Subject / Lab</b>", body_bold_style),
            Paragraph("<b>Conducted</b>", body_bold_style),
            Paragraph("<b>Attended</b>", body_bold_style),
            Paragraph("<b>Missed</b>", body_bold_style),
            Paragraph("<b>Attendance %</b>", body_bold_style),
            Paragraph("<b>Compliance</b>", body_bold_style)
        ]
    ]

    for subj in detail.subject_breakdown:
        status_label = "Defaulter (<75%)" if subj.is_critical else "Compliant"
        status_color = danger_color if subj.is_critical else success_color
        subj_rows.append([
            Paragraph(subj.subject, body_style),
            Paragraph(str(subj.total_sessions), body_style),
            Paragraph(str(subj.attended_sessions), body_style),
            Paragraph(str(subj.absent_sessions), body_style),
            Paragraph(f"{subj.attendance_pct}%", body_bold_style),
            Paragraph(status_label, ParagraphStyle('SubjStatus', parent=body_bold_style, textColor=status_color))
        ])

    subj_table = Table(subj_rows, colWidths=[165, 70, 70, 70, 75, 75])
    subj_table.setStyle(TableStyle([
        ('BACKGROUND', (0, 0), (-1, 0), colors.HexColor("#E2E8F0")),
        ('BOTTOMPADDING', (0, 0), (-1, -1), 4),
        ('TOPPADDING', (0, 0), (-1, -1), 4),
        ('GRID', (0, 0), (-1, -1), 0.5, colors.HexColor("#CBD5E1")),
        ('ROWBACKGROUNDS', (0, 1), (-1, -1), [colors.white, colors.HexColor("#F8FAFC")])
    ]))
    elements.append(subj_table)
    elements.append(Spacer(1, 12))

    # 4. Behavioral & Pattern Analysis (Leaving Hours, Day Trends)
    elements.append(Paragraph("2. Behavioral Observations & Absence Patterns", section_header_style))
    obs_rows = []
    for obs in detail.behavioral_observations:
        obs_rows.append([
            Paragraph("•", body_bold_style),
            Paragraph(obs, body_style)
        ])

    obs_table = Table(obs_rows, colWidths=[15, 510])
    obs_table.setStyle(TableStyle([
        ('VALIGN', (0, 0), (-1, -1), 'TOP'),
        ('TOPPADDING', (0, 0), (-1, -1), 2),
        ('BOTTOMPADDING', (0, 0), (-1, -1), 2),
        ('LEFTPADDING', (0, 0), (-1, -1), 0),
    ]))
    elements.append(obs_table)
    elements.append(Spacer(1, 10))

    # 5. Recommended Actions & Next Steps
    elements.append(Paragraph("3. Institutional Actions & Requirements", section_header_style))
    act_rows = []
    for act in detail.recommended_actions:
        act_rows.append([
            Paragraph("✓", body_bold_style),
            Paragraph(act, body_style)
        ])

    act_table = Table(act_rows, colWidths=[15, 510])
    act_table.setStyle(TableStyle([
        ('VALIGN', (0, 0), (-1, -1), 'TOP'),
        ('TOPPADDING', (0, 0), (-1, -1), 2),
        ('BOTTOMPADDING', (0, 0), (-1, -1), 2),
        ('LEFTPADDING', (0, 0), (-1, -1), 0),
    ]))
    elements.append(act_table)
    elements.append(Spacer(1, 14))

    # 6. Parent Acknowledgement Slip (Tear-off slip at bottom)
    slip_elements = []
    slip_elements.append(HRFlowable(width="100%", thickness=1, color=colors.HexColor("#94A3B8"), spaceBefore=4, spaceAfter=6, hAlign='CENTER'))
    slip_elements.append(Paragraph("PARENT / GUARDIAN ACKNOWLEDGEMENT SLIP (Please sign & return to class counselor)", ParagraphStyle(
        'SlipHeader', parent=styles['Normal'], fontName='Helvetica-Bold', fontSize=8.5, leading=10, textColor=primary_color, alignment=1
    )))
    slip_elements.append(Spacer(1, 5))

    slip_text = f"I hereby acknowledge receipt of the Attendance Analysis Notice for my ward <b>{s.name}</b> (Roll No: <b>{s.student_id}</b>, Enrollment: <b>{s.enrollment_no or s.student_id}</b>, Division: <b>{s.grade_class}</b>) recording an attendance of <b>{s.attendance_pct}%</b>. I have noted the low attendance warnings and will ensure regular lecture attendance."
    slip_elements.append(Paragraph(slip_text, ParagraphStyle('SlipBody', parent=body_style, fontSize=8, leading=10)))
    slip_elements.append(Spacer(1, 14))

    sig_data = [
        [
            Paragraph("____________________________<br/><b>Parent/Guardian Signature</b>", body_style),
            Paragraph("____________________________<br/><b>Class Teacher Signature</b>", body_style),
            Paragraph("____________________________<br/><b>Date & Place</b>", body_style)
        ]
    ]
    sig_table = Table(sig_data, colWidths=[175, 175, 175])
    sig_table.setStyle(TableStyle([
        ('ALIGN', (0, 0), (-1, -1), 'CENTER'),
        ('TOPPADDING', (0, 0), (-1, -1), 0),
        ('BOTTOMPADDING', (0, 0), (-1, -1), 0),
    ]))
    slip_elements.append(sig_table)

    elements.append(KeepTogether(slip_elements))

    # Build document
    doc.build(elements)
    buffer.seek(0)
    return buffer.getvalue()

def generate_batch_defaulters_zip(df: pd.DataFrame, threshold_pct: float = 75.0, institution_name: str = "Engineering & Technology Attendance Cell") -> bytes:
    """Generate a ZIP archive containing individual PDFs for all defaulter students"""
    from app.analytics import compute_analytics
    
    analytics = compute_analytics(df, threshold_pct)
    zip_buffer = io.BytesIO()
    
    with zipfile.ZipFile(zip_buffer, "w", zipfile.ZIP_DEFLATED) as zf:
        for student in analytics.defaulters:
            detail = get_student_detail(df, student.student_id, threshold_pct)
            pdf_bytes = generate_student_pdf(detail, institution_name)
            
            safe_name = "".join(c for c in student.name if c.isalnum() or c in (' ', '_', '-')).rstrip()
            filename = f"Attendance_Notice_Roll_{student.student_id}_{safe_name}.pdf"
            zf.writestr(filename, pdf_bytes)
            
    zip_buffer.seek(0)
    return zip_buffer.getvalue()
