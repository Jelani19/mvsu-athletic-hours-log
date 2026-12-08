USE mvsu_athletic_hours;

-- Roles
INSERT INTO roles (role_name) VALUES
    ('ATHLETE'),
    ('ADMIN');

-- MVSU Teams
INSERT INTO teams (team_name, sport_code, weekly_hour_goal) VALUES
    ('Cross Country & Track and Field', 'XCTF', 6.00),
    ('Football', 'FB', 8.00),
    ('Men''s Basketball', 'MBB', 6.00),
    ('Women''s Basketball', 'WBB', 6.00),
    ('Baseball', 'BSB', 5.00);

-- Users (plain passwords shown here for local testing; swap to salted hashes in production)
INSERT INTO users (mvsu_id, full_name, email, password_hash, role_id, team_id, is_active) VALUES
    ('MVSU-90001', 'Jordan Taylor', 'jtaylor@mvsu.edu', 'athlete123',
     (SELECT role_id FROM roles WHERE role_name = 'ATHLETE'),
     (SELECT team_id FROM teams WHERE sport_code = 'XCTF'), TRUE),
    ('MVSU-90002', 'Devon Brooks', 'dbrooks@mvsu.edu', 'athlete123',
     (SELECT role_id FROM roles WHERE role_name = 'ATHLETE'),
     (SELECT team_id FROM teams WHERE sport_code = 'FB'), TRUE),
    ('MVSU-90003', 'Maya Coleman', 'mcoleman@mvsu.edu', 'athlete123',
     (SELECT role_id FROM roles WHERE role_name = 'ATHLETE'),
     (SELECT team_id FROM teams WHERE sport_code = 'WBB'), TRUE),
    ('MVSU-10001', 'Dr. Patrice Morgan', 'pmorgan@mvsu.edu', 'admin123',
     (SELECT role_id FROM roles WHERE role_name = 'ADMIN'),
     NULL, TRUE);

-- Study Sessions (trigger auto-calculates total_hours whenever punch_out is non-null)
INSERT INTO study_sessions (athlete_id, punch_in, punch_out, location_note, status) VALUES
    ((SELECT user_id FROM users WHERE email = 'jtaylor@mvsu.edu'),
     '2026-12-01 09:00:00', '2026-12-01 11:30:00', 'Academic Success Center - Lab A', 'APPROVED'),
    ((SELECT user_id FROM users WHERE email = 'jtaylor@mvsu.edu'),
     '2026-12-03 14:00:00', '2026-12-03 16:15:00', 'Library Quiet Study Room 204', 'PENDING'),
    ((SELECT user_id FROM users WHERE email = 'dbrooks@mvsu.edu'),
     '2026-12-02 13:00:00', '2026-12-02 15:00:00', 'Athletic Academic Center', 'APPROVED'),
    ((SELECT user_id FROM users WHERE email = 'dbrooks@mvsu.edu'),
     '2026-12-04 10:00:00', NULL, 'Athletic Academic Center', 'IN_PROGRESS'),
    ((SELECT user_id FROM users WHERE email = 'mcoleman@mvsu.edu'),
     '2026-12-03 17:00:00', '2026-12-03 18:45:00', 'STEM Tutoring Lounge', 'PENDING');

-- Initial Audit Log Entry for the approved session
INSERT INTO approval_audit_log (session_id, reviewer_id, previous_status, new_status, reviewer_note)
SELECT
    s.session_id,
    u_admin.user_id,
    'PENDING',
    'APPROVED',
    'Verified sign-in sheet and tutor log'
FROM study_sessions s
JOIN users u_ath ON s.athlete_id = u_ath.user_id
CROSS JOIN users u_admin
WHERE u_ath.email = 'jtaylor@mvsu.edu'
  AND s.punch_in = '2026-12-01 09:00:00'
  AND u_admin.email = 'pmorgan@mvsu.edu'
LIMIT 1;
