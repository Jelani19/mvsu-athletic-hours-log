DROP DATABASE IF EXISTS mvsu_athletic_hours;
CREATE DATABASE mvsu_athletic_hours
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE mvsu_athletic_hours;

-- 1. Roles (1NF-3NF: normalized role definitions)
CREATE TABLE roles (
    role_id INT AUTO_INCREMENT PRIMARY KEY,
    role_name VARCHAR(30) NOT NULL UNIQUE
);

-- 2. Teams (1NF-3NF: normalized MVSU athletic teams)
CREATE TABLE teams (
    team_id INT AUTO_INCREMENT PRIMARY KEY,
    team_name VARCHAR(80) NOT NULL UNIQUE,
    sport_code VARCHAR(20) NOT NULL,
    weekly_hour_goal DECIMAL(5,2) NOT NULL DEFAULT 6.00,
    CONSTRAINT chk_team_goal_positive CHECK (weekly_hour_goal > 0)
);

-- 3. Users (1NF-3NF: athletes and academic/athletic administrators)
CREATE TABLE users (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    mvsu_id VARCHAR(20) NOT NULL UNIQUE,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(120) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role_id INT NOT NULL,
    team_id INT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_users_role FOREIGN KEY (role_id) REFERENCES roles(role_id),
    CONSTRAINT fk_users_team FOREIGN KEY (team_id) REFERENCES teams(team_id)
);

-- 4. Study Sessions (1NF-3NF: punch-in / punch-out study hall logs)
CREATE TABLE study_sessions (
    session_id INT AUTO_INCREMENT PRIMARY KEY,
    athlete_id INT NOT NULL,
    punch_in DATETIME NOT NULL,
    punch_out DATETIME NULL,
    total_hours DECIMAL(6,2) NULL,
    location_note VARCHAR(120) NOT NULL DEFAULT 'MVSU Academic Lab',
    status ENUM('IN_PROGRESS', 'PENDING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'IN_PROGRESS',
    submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sessions_athlete FOREIGN KEY (athlete_id) REFERENCES users(user_id),
    CONSTRAINT chk_punch_order CHECK (punch_out IS NULL OR punch_out >= punch_in),
    CONSTRAINT chk_total_hours_nonneg CHECK (total_hours IS NULL OR total_hours >= 0)
);

-- 5. Approval Audit Log (1NF-3NF: immutable record of admin review actions)
CREATE TABLE approval_audit_log (
    audit_id INT AUTO_INCREMENT PRIMARY KEY,
    session_id INT NOT NULL,
    reviewer_id INT NOT NULL,
    previous_status ENUM('IN_PROGRESS', 'PENDING', 'APPROVED', 'REJECTED') NOT NULL,
    new_status ENUM('APPROVED', 'REJECTED') NOT NULL,
    reviewer_note VARCHAR(255) NULL,
    reviewed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_audit_session FOREIGN KEY (session_id) REFERENCES study_sessions(session_id),
    CONSTRAINT fk_audit_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(user_id)
);

-- Trigger: Automatically compute total_hours on INSERT when punch_out is set
DELIMITER //
CREATE TRIGGER trg_study_sessions_before_insert
BEFORE INSERT ON study_sessions
FOR EACH ROW
BEGIN
    IF NEW.punch_out IS NOT NULL THEN
        IF NEW.punch_out < NEW.punch_in THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'punch_out cannot be earlier than punch_in';
        END IF;
        SET NEW.total_hours = ROUND(TIMESTAMPDIFF(MINUTE, NEW.punch_in, NEW.punch_out) / 60.0, 2);
        IF NEW.status = 'IN_PROGRESS' THEN
            SET NEW.status = 'PENDING';
        END IF;
    ELSE
        SET NEW.total_hours = NULL;
        SET NEW.status = 'IN_PROGRESS';
    END IF;
END//

-- Trigger: Automatically compute total_hours on UPDATE when punch_out is updated
CREATE TRIGGER trg_study_sessions_before_update
BEFORE UPDATE ON study_sessions
FOR EACH ROW
BEGIN
    IF NEW.punch_out IS NOT NULL THEN
        IF NEW.punch_out < NEW.punch_in THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'punch_out cannot be earlier than punch_in';
        END IF;
        SET NEW.total_hours = ROUND(TIMESTAMPDIFF(MINUTE, NEW.punch_in, NEW.punch_out) / 60.0, 2);
        IF OLD.punch_out IS NULL AND NEW.status = 'IN_PROGRESS' THEN
            SET NEW.status = 'PENDING';
        END IF;
    ELSE
        SET NEW.total_hours = NULL;
    END IF;
END//
DELIMITER ;
