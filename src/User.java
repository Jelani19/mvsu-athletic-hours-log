public class User {
    private final int userId;
    private final String mvsuId;
    private final String fullName;
    private final String email;
    private final String roleName;
    private final Integer teamId;

    public User(int userId, String mvsuId, String fullName, String email, String roleName, Integer teamId) {
        this.userId = userId;
        this.mvsuId = mvsuId;
        this.fullName = fullName;
        this.email = email;
        this.roleName = roleName;
        this.teamId = teamId;
    }

    public int getUserId() {
        return userId;
    }

    public String getMvsuId() {
        return mvsuId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getRoleName() {
        return roleName;
    }

    public Integer getTeamId() {
        return teamId;
    }

    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(roleName);
    }
}
