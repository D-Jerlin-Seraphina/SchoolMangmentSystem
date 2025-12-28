import java.sql.*;
import java.time.LocalDate;

// PostgreSQL-specific database helper
public class DatabaseHelper {
    private Connection conn;

    public DatabaseHelper() {
        try {
            connect();
            createTables();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // Connect to PostgreSQL
    private void connect() throws SQLException {
        String url = "jdbc:postgresql://localhost:5432/school_management";
        String user = "postgres";  // Replace with your PostgreSQL username
        String password = "root";  // Replace with your PostgreSQL password
        conn = DriverManager.getConnection(url, user, password);
    }

    // Create necessary tables if they don't exist
    private void createTables() throws SQLException {
        Statement stmt = conn.createStatement();

        // Student Table
        stmt.execute("CREATE TABLE IF NOT EXISTS students (" +
                "id SERIAL PRIMARY KEY, " +
                "name VARCHAR(100), " +
                "class_id INTEGER" +
                ");");

        // Attendance Table
        stmt.execute("CREATE TABLE IF NOT EXISTS attendance (" +
                "id SERIAL PRIMARY KEY, " +
                "student_id INTEGER REFERENCES students(id), " +
                "date DATE, " +
                "status VARCHAR(10)" +
                ");");
    }

    // Add Student to the database and return the result message
    public String addStudent(String name, int classId) {
        try {
            String sql = "INSERT INTO students (name, class_id) VALUES (?, ?)";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, name);
            pstmt.setInt(2, classId);
            pstmt.executeUpdate();
            return "Student added successfully!";
        } catch (SQLException e) {
            return "Error adding student: " + e.getMessage();
        }
    }

    // Fetch all students and return them as a String
    public String fetchStudents() {
        StringBuilder result = new StringBuilder();
        try {
            String sql = "SELECT * FROM students";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();

            result.append("ID\tName\tClass ID\n");
            while (rs.next()) {
                result.append(rs.getInt("id")).append("\t")
                        .append(rs.getString("name")).append("\t")
                        .append(rs.getInt("class_id")).append("\n");
            }
        } catch (SQLException e) {
            return "Error fetching students: " + e.getMessage();
        }
        return result.toString();
    }

    // Mark attendance for a student and return the result message
    public String markAttendance(int studentId, LocalDate date, String status) {
        try {
            String sql = "INSERT INTO attendance (student_id, date, status) VALUES (?, ?, ?)";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, studentId);
            pstmt.setDate(2, Date.valueOf(date));
            pstmt.setString(3, status);
            pstmt.executeUpdate();
            return "Attendance marked successfully!";
        } catch (SQLException e) {
            return "Error marking attendance: " + e.getMessage();
        }
    }

    // View attendance for a specific student and return as a String
    public String viewAttendance(int studentId) {
        StringBuilder result = new StringBuilder();
        try {
            // SQL query to join students and attendance tables
            String sql = "SELECT students.name, attendance.date, attendance.status " +
                    "FROM attendance " +
                    "JOIN students ON attendance.student_id = students.id " +
                    "WHERE students.id = ? " +
                    "ORDER BY attendance.date";

            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, studentId);
            ResultSet rs = pstmt.executeQuery();

            result.append("Name\t\tDate\t\tStatus\n");
            boolean hasRecords = false; // Flag to check if there are any records
            while (rs.next()) {
                hasRecords = true; // Set flag to true if records exist
                result.append(rs.getString("name")).append("\t")
                        .append(rs.getDate("date")).append("\t")
                        .append(rs.getString("status")).append("\n");
            }

            if (!hasRecords) {
                return "No attendance records found for this student.";
            }
        } catch (SQLException e) {
            return "Error fetching attendance: " + e.getMessage();
        }
        return result.toString();
    }
}