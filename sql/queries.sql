USE mvsu_athletic_hours;

-- 1. All pending study sessions awaiting admin review
SELECT
    s.session_id,
    u.mvsu_id,
    u.full_name AS athlete_name,
    t.team_name,
    s.punch_in,
    s.punch_out,
    s.total_hours,
    s.location_note,
    s.status
FROM study_sessions s
JOIN users u ON s.athlete_id = u.user_id
LEFT JOIN teams t ON u.team_id = t.team_id
WHERE s.status = 'PENDING'
ORDER BY s.punch_in ASC;

-- 2. Approved & pending hours summary per athlete compared against weekly team goal
SELECT
    u.user_id,
    u.mvsu_id,
    u.full_name AS athlete_name,
    t.team_name,
    t.weekly_hour_goal,
    COALESCE(SUM(CASE WHEN s.status = 'APPROVED' THEN s.total_hours ELSE 0 END), 0.00) AS approved_hours,
    COALESCE(SUM(CASE WHEN s.status = 'PENDING' THEN s.total_hours ELSE 0 END), 0.00) AS pending_hours,
    ROUND(
        t.weekly_hour_goal - COALESCE(SUM(CASE WHEN s.status = 'APPROVED' THEN s.total_hours ELSE 0 END), 0.00),
        2
    ) AS remaining_approved_hours_to_goal
FROM users u
JOIN roles r ON u.role_id = r.role_id
LEFT JOIN teams t ON u.team_id = t.team_id
LEFT JOIN study_sessions s ON u.user_id = s.athlete_id
WHERE r.role_name = 'ATHLETE' AND u.is_active = TRUE
GROUP BY u.user_id, u.mvsu_id, u.full_name, t.team_name, t.weekly_hour_goal
ORDER BY athlete_name ASC;

-- 3. Admin approval audit trail
SELECT
    a.audit_id,
    a.reviewed_at,
    admin_u.full_name AS reviewer_name,
    ath_u.full_name AS athlete_name,
    s.session_id,
    s.total_hours,
    a.previous_status,
    a.new_status,
    a.reviewer_note
FROM approval_audit_log a
JOIN study_sessions s ON a.session_id = s.session_id
JOIN users ath_u ON s.athlete_id = ath_u.user_id
JOIN users admin_u ON a.reviewer_id = admin_u.user_id
ORDER BY a.reviewed_at DESC;
