import java.sql.SQLException;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        HoursLogDAO dao = new HoursLogDAO();

        try (Scanner scanner = new Scanner(System.in)) {
            System.out.println("=== MVSU Athletic Academic Hours Log ===");
            System.out.print("Email: ");
            String email = scanner.nextLine().trim();
            System.out.print("Password: ");
            String password = scanner.nextLine();

            User user = dao.authenticate(email, password);
            if (user == null) {
                System.out.println("Invalid credentials or inactive account.");
                return;
            }

            System.out.printf("%nWelcome, %s (%s | %s)%n",
                    user.getFullName(), user.getMvsuId(), user.getRoleName());

            if (user.isAdmin()) {
                runAdminMenu(scanner, dao, user);
            } else {
                runAthleteMenu(scanner, dao, user);
            }
        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
        }
    }

    private static void runAthleteMenu(Scanner scanner, HoursLogDAO dao, User athlete) throws SQLException {
        while (true) {
            System.out.println("\n--- Athlete Menu ---");
            System.out.println("1. Punch In");
            System.out.println("2. Punch Out");
            System.out.println("3. View My Study Sessions");
            System.out.println("4. Exit");
            System.out.print("Select option: ");
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1" -> {
                    System.out.print("Study location/note (default 'MVSU Academic Lab'): ");
                    String note = scanner.nextLine();
                    int sessionId = dao.punchIn(athlete.getUserId(), note);
                    if (sessionId == -1) {
                        System.out.println("You already have an active IN_PROGRESS session.");
                    } else if (sessionId > 0) {
                        System.out.println("Punched in successfully. Session #" + sessionId);
                    } else {
                        System.out.println("Unable to start session.");
                    }
                }
                case "2" -> {
                    boolean punchedOut = dao.punchOut(athlete.getUserId());
                    if (punchedOut) {
                        System.out.println("Punched out. Total hours calculated automatically and submitted for review.");
                    } else {
                        System.out.println("No active IN_PROGRESS session found.");
                    }
                }
                case "3" -> {
                    List<String> sessions = dao.getAthleteSessions(athlete.getUserId());
                    if (sessions.isEmpty()) {
                        System.out.println("No study sessions recorded yet.");
                    } else {
                        sessions.forEach(System.out::println);
                    }
                }
                case "4" -> {
                    System.out.println("Goodbye.");
                    return;
                }
                default -> System.out.println("Invalid selection.");
            }
        }
    }

    private static void runAdminMenu(Scanner scanner, HoursLogDAO dao, User admin) throws SQLException {
        while (true) {
            System.out.println("\n--- Admin Menu ---");
            System.out.println("1. View Pending Study Sessions");
            System.out.println("2. Approve or Reject a Session");
            System.out.println("3. View Athlete Hours Summary");
            System.out.println("4. Exit");
            System.out.print("Select option: ");
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1" -> {
                    List<String> pending = dao.getPendingSessions();
                    if (pending.isEmpty()) {
                        System.out.println("No pending sessions.");
                    } else {
                        pending.forEach(System.out::println);
                    }
                }
                case "2" -> {
                    System.out.print("Enter Session ID: ");
                    int sessionId = Integer.parseInt(scanner.nextLine().trim());
                    System.out.print("Decision (APPROVED or REJECTED): ");
                    String decision = scanner.nextLine().trim();
                    System.out.print("Reviewer note (optional): ");
                    String note = scanner.nextLine();

                    boolean updated = dao.reviewSession(sessionId, admin.getUserId(), decision, note);
                    if (updated) {
                        System.out.println("Session updated and logged in approval_audit_log.");
                    } else {
                        System.out.println("Session ID not found.");
                    }
                }
                case "3" -> {
                    List<String> summary = dao.getAthleteHoursSummary();
                    if (summary.isEmpty()) {
                        System.out.println("No active athletes found.");
                    } else {
                        summary.forEach(System.out::println);
                    }
                }
                case "4" -> {
                    System.out.println("Goodbye.");
                    return;
                }
                default -> System.out.println("Invalid selection.");
            }
        }
    }
}
