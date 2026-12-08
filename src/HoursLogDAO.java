import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class HoursLogDAO {

    public User authenticate(String email, String password) throws SQLException {
        String sql = """
                SELECT u.user_id, u.mvsu_id, u.full_name, u.email, r.role_name, u.team_id
                FROM users u
                JOIN roles r ON u.role_id = r.role_id
                WHERE u.email = ? AND u.password_hash = ? AND u.is_active = TRUE
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email.trim());
            stmt.setString(2, password);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    int teamVal = rs.getInt("team_id");
                    Integer teamId = rs.wasNull() ? null : teamVal;
                    return new User(
                            rs.getInt("user_id"),
                            rs.getString("mvsu_id"),
                            rs.getString("full_name"),
                            rs.getString("email"),
                            rs.getString("role_name"),
                            teamId
                    );
                }
            }
        }
        return null;
    }

    public int punchIn(int athleteId, String locationNote) throws SQLException {
        String checkActiveSql = """
                SELECT session_id FROM study_sessions
                WHERE athlete_id = ? AND status = 'IN_PROGRESS' AND punch_out IS NULL
                LIMIT 1
                """;

        String insertSql = """
                INSERT INTO study_sessions (athlete_id, punch_in, punch_out, location_note, status)
                VALUES (?, NOW(), NULL, ?, 'IN_PROGRESS')
                """;

        try (Connection conn = DatabaseConnection.getConnection()) {
            try (PreparedStatement checkStmt = conn.prepareStatement(checkActiveSql)) {
                checkStmt.setInt(1, athleteId);
                try (ResultSet rs = checkStmt.executeQuery()) {
                    if (rs.next()) {
                        return -1; // Already punched in
                    }
                }
            }

            String note = (locationNote == null || locationNote.isBlank())
                    ? "MVSU Academic Lab"
                    : locationNote.trim();

            try (PreparedStatement insertStmt = conn.prepareStatement(insertSql, PreparedStatement.RETURN_GENERATED_KEYS)) {
                insertStmt.setInt(1, athleteId);
                insertStmt.setString(2, note);
                insertStmt.executeUpdate();

                try (ResultSet keys = insertStmt.getGeneratedKeys()) {
                    if (keys.next()) {
                        return keys.getInt(1);
                    }
                }
            }
        }
        return 0;
    }

    public boolean punchOut(int athleteId) throws SQLException {
        String sql = """
                UPDATE study_sessions
                SET punch_out = NOW(), status = 'PENDING'
                WHERE athlete_id = ? AND status = 'IN_PROGRESS' AND punch_out IS NULL
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, athleteId);
            return stmt.executeUpdate() > 0;
        }
    }

    public List<String> getAthleteSessions(int athleteId) throws SQLException {
        String sql = """
                SELECT session_id, punch_in, punch_out, total_hours, location_note, status
                FROM study_sessions
                WHERE athlete_id = ?
                ORDER BY punch_in DESC
                """;

        List<String> rows = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, athleteId);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    String hoursStr = rs.getObject("total_hours") == null
                            ? "N/A"
                            : String.format("%.2f hrs", rs.getDouble("total_hours"));
                    String punchOutStr = rs.getTimestamp("punch_out") == null
                            ? "Active"
                            : rs.getTimestamp("punch_out").toString();

                    rows.add(String.format(
                            "#%d | In: %s | Out: %s | %s | %s | Status: %s",
                            rs.getInt("session_id"),
                            rs.getTimestamp("punch_in"),
                            punchOutStr,
                            hoursStr,
                            rs.getString("location_note"),
                            rs.getString("status")
                    ));
                }
            }
        }
        return rows;
    }

    public List<String> getPendingSessions() throws SQLException {
        String sql = """
                SELECT s.session_id, u.mvsu_id, u.full_name, COALESCE(t.sport_code, 'NONE') AS sport_code,
                       s.punch_in, s.punch_out, s.total_hours, s.location_note
                FROM study_sessions s
                JOIN users u ON s.athlete_id = u.user_id
                LEFT JOIN teams t ON u.team_id = t.team_id
                WHERE s.status = 'PENDING'
                ORDER BY s.punch_in ASC
                """;

        List<String> rows = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                rows.add(String.format(
                        "Session #%d | %s (%s - %s) | %s -> %s | %.2f hrs | %s",
                        rs.getInt("session_id"),
                        rs.getString("full_name"),
                        rs.getString("mvsu_id"),
                        rs.getString("sport_code"),
                        rs.getTimestamp("punch_in"),
                        rs.getTimestamp("punch_out"),
                        rs.getDouble("total_hours"),
                        rs.getString("location_note")
                ));
            }
        }
        return rows;
    }

    public List<String> getAthleteHoursSummary() throws SQLException {
        String sql = """
                SELECT u.mvsu_id, u.full_name, COALESCE(t.sport_code, 'NONE') AS sport_code,
                       COALESCE(t.weekly_hour_goal, 0.00) AS weekly_hour_goal,
                       COALESCE(SUM(CASE WHEN s.status = 'APPROVED' THEN s.total_hours ELSE 0 END), 0.00) AS approved_hours,
                       COALESCE(SUM(CASE WHEN s.status = 'PENDING' THEN s.total_hours ELSE 0 END), 0.00) AS pending_hours
                FROM users u
                JOIN roles r ON u.role_id = r.role_id
                LEFT JOIN teams t ON u.team_id = t.team_id
                LEFT JOIN study_sessions s ON u.user_id = s.athlete_id
                WHERE r.role_name = 'ATHLETE' AND u.is_active = TRUE
                GROUP BY u.user_id, u.mvsu_id, u.full_name, t.sport_code, t.weekly_hour_goal
                ORDER BY u.full_name ASC
                """;

        List<String> rows = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                double goal = rs.getDouble("weekly_hour_goal");
                double approved = rs.getDouble("approved_hours");
                double pending = rs.getDouble("pending_hours");
                double remaining = Math.max(0.0, goal - approved);

                rows.add(String.format(
                        "%s (%s) [%s] | Approved: %.2f / %.2f hrs | Pending: %.2f hrs | Remaining: %.2f hrs",
                        rs.getString("full_name"),
                        rs.getString("mvsu_id"),
                        rs.getString("sport_code"),
                        approved,
                        goal,
                        pending,
                        remaining
                ));
            }
        }
        return rows;
    }

    public boolean reviewSession(int sessionId, int reviewerId, String decision, String note) throws SQLException {
        String normalizedDecision = decision.trim().toUpperCase();
        if (!"APPROVED".equals(normalizedDecision) && !"REJECTED".equals(normalizedDecision)) {
            throw new IllegalArgumentException("Decision must be APPROVED or REJECTED.");
        }

        String selectSql = "SELECT status FROM study_sessions WHERE session_id = ? FOR UPDATE";
        String updateSql = "UPDATE study_sessions SET status = ? WHERE session_id = ?";
        String auditSql = """
                INSERT INTO approval_audit_log
                    (session_id, reviewer_id, previous_status, new_status, reviewer_note)
                VALUES (?, ?, ?, ?, ?)
                """;

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String previousStatus;
                try (PreparedStatement selectStmt = conn.prepareStatement(selectSql)) {
                    selectStmt.setInt(1, sessionId);
                    try (ResultSet rs = selectStmt.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                        previousStatus = rs.getString("status");
                    }
                }

                try (PreparedStatement updateStmt = conn.prepareStatement(updateSql)) {
                    updateStmt.setString(1, normalizedDecision);
                    updateStmt.setInt(2, sessionId);
                    updateStmt.executeUpdate();
                }

                try (PreparedStatement auditStmt = conn.prepareStatement(auditSql)) {
                    auditStmt.setInt(1, sessionId);
                    auditStmt.setInt(2, reviewerId);
                    auditStmt.setString(3, previousStatus);
                    auditStmt.setString(4, normalizedDecision);
                    auditStmt.setString(5, (note == null || note.isBlank()) ? null : note.trim());
                    auditStmt.executeUpdate();
                }

                conn.commit();
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }
}
