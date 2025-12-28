import java.awt.*;
import java.awt.event.*;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

public class SchoolManagementSystem {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                new LoginScreen();
            }
        });
    }
}

class User {
    private int id;
    private String username;
    private String role;
    private int associatedId;

    public User(int id, String username, String role, int associatedId) {
        this.id = id;
        this.username = username;
        this.role = role;
        this.associatedId = associatedId;
    }

    public int getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getRole() {
        return role;
    }

    public int getAssociatedId() {
        return associatedId;
    }
}

class InvalidInputException extends Exception {
    public InvalidInputException(String message) {
        super(message);
    }
}

class DatabaseConnectionException extends Exception {
    public DatabaseConnectionException(String message) {
        super(message);
    }
}

class DatabaseHelper {
    private Connection conn;

    public DatabaseHelper() throws DatabaseConnectionException {
        try {
            connect();
            createTables();
        } catch (SQLException e) {
            throw new DatabaseConnectionException("Failed to connect to the database: " + e.getMessage());
        }
    }

    private void connect() throws SQLException {
        String url = "jdbc:postgresql://localhost:5432/school_management";
        String user = "postgres";
        String password = "root";
        conn = DriverManager.getConnection(url, user, password);
    }

    private void createTables() throws SQLException {
        Statement stmt = conn.createStatement();

        stmt.execute("CREATE TABLE IF NOT EXISTS users (" +
                "id SERIAL PRIMARY KEY, " +
                "username VARCHAR(50) UNIQUE NOT NULL, " +
                "password VARCHAR(50) NOT NULL, " +
                "role VARCHAR(10) NOT NULL, " +
                "associated_id INTEGER" +
                ");");

        stmt.execute("CREATE TABLE IF NOT EXISTS parents (" +
                "id SERIAL PRIMARY KEY, " +
                "name VARCHAR(100) NOT NULL" +
                ");");

        stmt.execute("CREATE TABLE IF NOT EXISTS classes (" +
                "id SERIAL PRIMARY KEY, " +
                "name VARCHAR(100) UNIQUE NOT NULL" +
                ");");

        stmt.execute("CREATE TABLE IF NOT EXISTS students (" +
                "id SERIAL PRIMARY KEY, " +
                "name VARCHAR(100) NOT NULL, " +
                "class_id INTEGER REFERENCES classes(id), " +
                "parent_id INTEGER REFERENCES parents(id)" +
                ");");

        stmt.execute("CREATE TABLE IF NOT EXISTS teachers (" +
                "id SERIAL PRIMARY KEY, " +
                "name VARCHAR(100) NOT NULL, " +
                "subject VARCHAR(100) NOT NULL" +
                ");");

        stmt.execute("CREATE TABLE IF NOT EXISTS attendance (" +
                "id SERIAL PRIMARY KEY, " +
                "student_id INTEGER REFERENCES students(id), " +
                "date DATE NOT NULL, " +
                "status VARCHAR(10) NOT NULL" +
                ");");
        stmt.execute("CREATE TABLE IF NOT EXISTS marks (" +
                "id SERIAL PRIMARY KEY, " +
                "student_id INTEGER REFERENCES students(id), " +
                "subject VARCHAR(100) NOT NULL, " +
                "mark INTEGER NOT NULL, " +
                "date DATE NOT NULL" +
                ");");

    }
    // Add this method to the DatabaseHelper class

    public String getStudentName(int studentId) {
        try {
            String sql = "SELECT name FROM students WHERE id = ?";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, studentId);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                return rs.getString("name");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return "Unknown";
    }

    public String addMark(int studentId, String subject, int mark, LocalDate date) throws InvalidInputException {
        try {
            String sql = "INSERT INTO marks (student_id, subject, mark, date) VALUES (?, ?, ?, ?)";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, studentId);
            pstmt.setString(2, subject);
            pstmt.setInt(3, mark);
            pstmt.setDate(4, Date.valueOf(date));
            pstmt.executeUpdate();
            return "Mark added successfully!";
        } catch (SQLException e) {
            throw new InvalidInputException("Error adding mark: " + e.getMessage());
        }
    }

    public DefaultTableModel fetchMarks(int studentId) {
        DefaultTableModel model = new DefaultTableModel(new String[] { "Subject", "Mark", "Date" }, 0);
        try {
            String sql = "SELECT subject, mark, date FROM marks WHERE student_id = ? ORDER BY date DESC";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, studentId);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                model.addRow(new Object[] {
                        rs.getString("subject"),
                        rs.getInt("mark"),
                        rs.getDate("date")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return model;
    }

    public DefaultTableModel fetchAllMarks() {
        DefaultTableModel model = new DefaultTableModel(
                new String[] { "Student ID", "Student Name", "Subject", "Mark", "Date" }, 0);
        try {
            String sql = "SELECT m.student_id, s.name, m.subject, m.mark, m.date " +
                    "FROM marks m JOIN students s ON m.student_id = s.id " +
                    "ORDER BY m.date DESC";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                model.addRow(new Object[] {
                        rs.getInt("student_id"),
                        rs.getString("name"),
                        rs.getString("subject"),
                        rs.getInt("mark"),
                        rs.getDate("date")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return model;
    }

    public String registerUser(String username, String password, String role) throws InvalidInputException {
        if (role.equalsIgnoreCase("teacher")) {
            throw new InvalidInputException("Cannot register as teacher. Please contact an administrator.");
        }

        try {
            String sql = "INSERT INTO users (username, password, role) VALUES (?, ?, ?)";
            PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            pstmt.setString(1, username);
            pstmt.setString(2, password);
            pstmt.setString(3, role);
            pstmt.executeUpdate();

            ResultSet rs = pstmt.getGeneratedKeys();
            if (rs.next()) {
                int userId = rs.getInt(1);
                if (role.equalsIgnoreCase("parent")) {
                    String parentSql = "INSERT INTO parents (name) VALUES (?)";
                    PreparedStatement parentPstmt = conn.prepareStatement(parentSql, Statement.RETURN_GENERATED_KEYS);
                    parentPstmt.setString(1, username);
                    parentPstmt.executeUpdate();
                    ResultSet parentRs = parentPstmt.getGeneratedKeys();
                    if (parentRs.next()) {
                        int parentId = parentRs.getInt(1);
                        String updateUserSql = "UPDATE users SET associated_id = ? WHERE id = ?";
                        PreparedStatement updateUserPstmt = conn.prepareStatement(updateUserSql);
                        updateUserPstmt.setInt(1, parentId);
                        updateUserPstmt.setInt(2, userId);
                        updateUserPstmt.executeUpdate();
                    }
                }
            }
            return "User registered successfully!";
        } catch (SQLException e) {
            throw new InvalidInputException("Error registering user: " + e.getMessage());
        }
    }

    public User authenticateUser(String username, String password) throws InvalidInputException {
        try {
            String sql = "SELECT * FROM users WHERE username = ? AND password = ?";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, username);
            pstmt.setString(2, password);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                int id = rs.getInt("id");
                String role = rs.getString("role");
                int associatedId = rs.getInt("associated_id");
                return new User(id, username, role, associatedId);
            } else {
                throw new InvalidInputException("Invalid username or password.");
            }
        } catch (SQLException e) {
            throw new InvalidInputException("Error authenticating user: " + e.getMessage());
        }
    }

    public String addStudent(String name, int classId, int parentId) throws InvalidInputException {
        try {
            String sql = "INSERT INTO students (name, class_id, parent_id) VALUES (?, ?, ?)";
            PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            pstmt.setString(1, name);
            pstmt.setInt(2, classId);
            pstmt.setInt(3, parentId);
            pstmt.executeUpdate();
            ResultSet rs = pstmt.getGeneratedKeys();
            if (rs.next()) {
                int studentId = rs.getInt(1);
                String username = name.toLowerCase().replace(" ", "") + studentId;
                String password = "password"; // Default password, should be changed on first login
                String userSql = "INSERT INTO users (username, password, role, associated_id) VALUES (?, ?, 'student', ?)";
                PreparedStatement userPstmt = conn.prepareStatement(userSql);
                userPstmt.setString(1, username);
                userPstmt.setString(2, password);
                userPstmt.setInt(3, studentId);
                userPstmt.executeUpdate();
                return "Student added successfully! Username: " + username + ", Password: " + password;
            }
            return "Student added successfully!";
        } catch (SQLException e) {
            throw new InvalidInputException("Error adding student: " + e.getMessage());
        }
    }

    public String addTeacher(String name, String subject, String password) throws InvalidInputException {
        if (password.length() < 6) {
            throw new InvalidInputException("Password must be at least 6 characters long.");
        }

        try {
            String sql = "INSERT INTO teachers (name, subject) VALUES (?, ?)";
            PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            pstmt.setString(1, name);
            pstmt.setString(2, subject);
            pstmt.executeUpdate();
            ResultSet rs = pstmt.getGeneratedKeys();
            if (rs.next()) {
                int teacherId = rs.getInt(1);
                String username = name.toLowerCase().replace(" ", "") + teacherId;
                String userSql = "INSERT INTO users (username, password, role, associated_id) VALUES (?, ?, 'teacher', ?)";
                PreparedStatement userPstmt = conn.prepareStatement(userSql);
                userPstmt.setString(1, username);
                userPstmt.setString(2, password);
                userPstmt.setInt(3, teacherId);
                userPstmt.executeUpdate();
                return "Teacher added successfully! Username: " + username + ", Password: " + password;
            }
            return "Teacher added successfully!";
        } catch (SQLException e) {
            throw new InvalidInputException("Error adding teacher: " + e.getMessage());
        }
    }

    public Vector<String> getParentNames() {
        Vector<String> parents = new Vector<>();
        try {
            String sql = "SELECT id, name FROM parents";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                parents.add(rs.getInt("id") + " - " + rs.getString("name"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return parents;
    }

    public DefaultTableModel fetchStudents() {
        DefaultTableModel model = new DefaultTableModel(new String[] { "ID", "Name", "Class", "Parent" }, 0);
        try {
            String sql = "SELECT s.id, s.name, c.name AS class_name, p.name AS parent_name FROM students s " +
                    "JOIN classes c ON s.class_id = c.id " +
                    "JOIN parents p ON s.parent_id = p.id";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                model.addRow(new Object[] {
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("class_name"),
                        rs.getString("parent_name")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return model;
    }

    public DefaultTableModel fetchTeachers() {
        DefaultTableModel model = new DefaultTableModel(new String[] { "ID", "Name", "Subject" }, 0);
        try {
            String sql = "SELECT * FROM teachers";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                model.addRow(new Object[] {
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("subject")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return model;
    }

    public DefaultTableModel fetchParents() {
        DefaultTableModel model = new DefaultTableModel(new String[] { "ID", "Name" }, 0);
        try {
            String sql = "SELECT p.id, p.name FROM parents p";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                model.addRow(new Object[] {
                        rs.getInt("id"),
                        rs.getString("name")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return model;
    }

    public DefaultTableModel fetchClasses() {
        DefaultTableModel model = new DefaultTableModel(new String[] { "ID", "Name" }, 0);
        try {
            String sql = "SELECT * FROM classes";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                model.addRow(new Object[] {
                        rs.getInt("id"),
                        rs.getString("name")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return model;
    }

    public String addClass(String className) throws InvalidInputException {
        try {
            String sql = "INSERT INTO classes (name) VALUES (?)";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, className);
            pstmt.executeUpdate();
            return "Class added successfully!";
        } catch (SQLException e) {
            throw new InvalidInputException("Error adding class: " + e.getMessage());
        }
    }

    public DefaultTableModel fetchAllAttendance() {
        DefaultTableModel model = new DefaultTableModel(
                new String[] { "ID", "Student ID", "Student Name", "Date", "Status" }, 0);
        try {
            String sql = "SELECT a.id, s.id AS student_id, s.name AS student_name, a.date, a.status " +
                    "FROM attendance a " +
                    "JOIN students s ON a.student_id = s.id";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                model.addRow(new Object[] {
                        rs.getInt("id"),
                        rs.getInt("student_id"),
                        rs.getString("student_name"),
                        rs.getDate("date"),
                        rs.getString("status")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return model;
    }

    public String markAttendance(int studentId, LocalDate date, String status) throws InvalidInputException {
        try {
            String checkSql = "SELECT * FROM attendance WHERE student_id = ? AND date = ?";
            PreparedStatement checkPstmt = conn.prepareStatement(checkSql);
            checkPstmt.setInt(1, studentId);
            checkPstmt.setDate(2, Date.valueOf(date));
            ResultSet rs = checkPstmt.executeQuery();
            if (rs.next()) {
                String updateSql = "UPDATE attendance SET status = ? WHERE student_id = ? AND date = ?";
                PreparedStatement updatePstmt = conn.prepareStatement(updateSql);
                updatePstmt.setString(1, status);
                updatePstmt.setInt(2, studentId);
                updatePstmt.setDate(3, Date.valueOf(date));
                updatePstmt.executeUpdate();
                return "Attendance updated successfully!";
            } else {
                String sql = "INSERT INTO attendance (student_id, date, status) VALUES (?, ?, ?)";
                PreparedStatement pstmt = conn.prepareStatement(sql);
                pstmt.setInt(1, studentId);
                pstmt.setDate(2, Date.valueOf(date));
                pstmt.setString(3, status);
                pstmt.executeUpdate();
                return "Attendance marked successfully!";
            }
        } catch (SQLException e) {
            throw new InvalidInputException("Error marking attendance: " + e.getMessage());
        }
    }

    public DefaultTableModel viewAttendance(int studentId) {
        DefaultTableModel model = new DefaultTableModel(new String[] { "Date", "Status" }, 0);
        try {
            String sql = "SELECT date, status FROM attendance WHERE student_id = ? ORDER BY date";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, studentId);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                model.addRow(new Object[] {
                        rs.getDate("date"),
                        rs.getString("status")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return model;
    }

    public DefaultTableModel viewAttendanceByClass(int classId, LocalDate date) {
        DefaultTableModel model = new DefaultTableModel(new String[] { "Student ID", "Name", "Status" }, 0);
        try {
            String sql = "SELECT s.id, s.name, a.status FROM students s " +
                    "LEFT JOIN attendance a ON s.id = a.student_id AND a.date = ? " +
                    "WHERE s.class_id = ?";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setDate(1, Date.valueOf(date));
            pstmt.setInt(2, classId);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                model.addRow(new Object[] {
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("status") != null ? rs.getString("status") : "Not Marked"
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return model;
    }

    public List<Integer> getChildrenIdsByParentId(int parentId) {
        List<Integer> studentIds = new ArrayList<>();
        try {
            String sql = "SELECT id FROM students WHERE parent_id = ?";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, parentId);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                studentIds.add(rs.getInt("id"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return studentIds;
    }

    public DefaultTableModel viewAttendanceForStudents(List<Integer> studentIds) {
        DefaultTableModel model = new DefaultTableModel(new String[] { "Student ID", "Name", "Date", "Status" }, 0);
        try {
            if (studentIds.isEmpty()) {
                return model;
            }
            StringBuilder idPlaceholders = new StringBuilder();
            for (int i = 0; i < studentIds.size(); i++) {
                idPlaceholders.append("?");
                if (i < studentIds.size() - 1) {
                    idPlaceholders.append(",");
                }
            }
            String sql = "SELECT s.id, s.name, a.date, a.status FROM students s " +
                    "JOIN attendance a ON s.id = a.student_id " +
                    "WHERE s.id IN (" + idPlaceholders.toString() + ") ORDER BY s.id, a.date";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            for (int i = 0; i < studentIds.size(); i++) {
                pstmt.setInt(i + 1, studentIds.get(i));
            }
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                model.addRow(new Object[] {
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getDate("date"),
                        rs.getString("status")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return model;
    }

    public List<ClassInfo> getAllClasses() {
        List<ClassInfo> classes = new ArrayList<>();
        try {
            String sql = "SELECT * FROM classes ORDER BY id";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                classes.add(new ClassInfo(rs.getInt("id"), rs.getString("name")));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return classes;
    }

    public Vector<String> getStudentsByClassId(int classId) {
        Vector<String> students = new Vector<>();
        try {
            String sql = "SELECT id, name FROM students WHERE class_id = ?";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, classId);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                students.add(rs.getInt("id") + " - " + rs.getString("name"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return students;
    }

    public boolean changePassword(int userId, String newPassword) throws InvalidInputException {
        try {
            String sql = "UPDATE users SET password = ? WHERE id = ?";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, newPassword);
            pstmt.setInt(2, userId);
            int affectedRows = pstmt.executeUpdate();
            return affectedRows > 0;
        } catch (SQLException e) {
            throw new InvalidInputException("Error changing password: " + e.getMessage());
        }
    }
}

class ClassInfo {
    private int id;
    private String name;

    public ClassInfo(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    @Override
    public String toString() {
        return name;
    }
}

class LoginScreen extends JFrame {
    private JTextField usernameField;
    private JPasswordField passwordField;
    private DatabaseHelper dbHelper;

    public LoginScreen() {
        try {
            dbHelper = new DatabaseHelper();
            initializeUI();
        } catch (DatabaseConnectionException e) {
            JOptionPane.showMessageDialog(null, e.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }

    private void initializeUI() {
        setTitle("School Management System - Login");
        setSize(400, 250);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JPanel panel = new JPanel(new GridLayout(4, 2, 10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        panel.add(new JLabel("Username:"));
        usernameField = new JTextField();
        panel.add(usernameField);

        panel.add(new JLabel("Password:"));
        passwordField = new JPasswordField();
        panel.add(passwordField);

        JButton loginButton = new JButton("Login");
        JButton registerButton = new JButton("Register");
        JButton exitButton = new JButton("Exit");

        panel.add(loginButton);
        panel.add(registerButton);
        panel.add(new JLabel());
        panel.add(exitButton);

        add(panel);

        loginButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String username = usernameField.getText().trim();
                String password = new String(passwordField.getPassword()).trim();

                try {
                    if (username.isEmpty() || password.isEmpty()) {
                        throw new InvalidInputException("Please enter both username and password.");
                    }

                    User user = dbHelper.authenticateUser(username, password);
                    JOptionPane.showMessageDialog(null, "Login successful!", "Success",
                            JOptionPane.INFORMATION_MESSAGE);
                    new MainApplicationWindow(user, dbHelper).setVisible(true);
                    dispose();
                } catch (InvalidInputException ex) {
                    JOptionPane.showMessageDialog(null, ex.getMessage(), "Input Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        registerButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                new RegisterScreen(dbHelper).setVisible(true);
            }
        });

        exitButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });

        setVisible(true);
    }
}

class RegisterScreen extends JFrame {
    private JTextField usernameField;
    private JPasswordField passwordField;
    private JComboBox<String> roleComboBox;
    private DatabaseHelper dbHelper;

    public RegisterScreen(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
        initializeUI();
    }

    private void initializeUI() {
        setTitle("School Management System - Register");
        setSize(400, 250);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLocationRelativeTo(null);

        JPanel panel = new JPanel(new GridLayout(4, 2, 10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        panel.add(new JLabel("Username:"));
        usernameField = new JTextField();
        panel.add(usernameField);

        panel.add(new JLabel("Password:"));
        passwordField = new JPasswordField();
        panel.add(passwordField);

        panel.add(new JLabel("Role:"));
        String[] roles = { "admin", "parent" };
        roleComboBox = new JComboBox<>(roles);
        panel.add(roleComboBox);

        JButton registerButton = new JButton("Register");
        JButton cancelButton = new JButton("Cancel");

        panel.add(registerButton);
        panel.add(cancelButton);

        add(panel);

        registerButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String username = usernameField.getText().trim();
                String password = new String(passwordField.getPassword()).trim();
                String role = (String) roleComboBox.getSelectedItem();

                try {
                    if (username.isEmpty() || password.isEmpty()) {
                        throw new InvalidInputException("Please enter both username and password.");
                    }

                    String result = dbHelper.registerUser(username, password, role);
                    JOptionPane.showMessageDialog(null, result, "Registration", JOptionPane.INFORMATION_MESSAGE);
                    if (result.startsWith("User registered")) {
                        dispose();
                    }
                } catch (InvalidInputException ex) {
                    JOptionPane.showMessageDialog(null, ex.getMessage(), "Input Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        cancelButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });

        setVisible(true);
    }
}

class MainApplicationWindow extends JFrame {
    private DatabaseHelper dbHelper;
    private User user;
    private JTable resultTable;
    private JPanel mainPanel;
    private TableRowSorter<DefaultTableModel> sorter;

    public MainApplicationWindow(User user, DatabaseHelper dbHelper) {
        this.user = user;
        this.dbHelper = dbHelper;
        initializeUI();
    }

    private void initializeUI() {
        setTitle("School Management System - " + capitalize(user.getRole()));
        setSize(1000, 700);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        if (user.getRole().equalsIgnoreCase("admin")) {
            initializeAdminUI();
        } else if (user.getRole().equalsIgnoreCase("teacher")) {
            initializeTeacherUI();
        } else if (user.getRole().equalsIgnoreCase("student")) {
            initializeStudentUI();
        } else if (user.getRole().equalsIgnoreCase("parent")) {
            initializeParentUI();
        }

        JButton changePasswordButton = new JButton("Change Password");
        changePasswordButton.addActionListener(e -> showChangePasswordDialog());

        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottomPanel.add(changePasswordButton);
        mainPanel.add(bottomPanel, BorderLayout.SOUTH);

        add(mainPanel);
        setVisible(true);
    }

    private void initializeAdminUI() {
        JPanel controlPanel = new JPanel(new GridLayout(4, 2, 10, 10));
        controlPanel.setBorder(BorderFactory.createTitledBorder("Admin Controls"));

        JButton addTeacherButton = new JButton("Add Teacher");
        JButton addStudentButton = new JButton("Add Student");
        JButton viewStudentsButton = new JButton("View Students");
        JButton viewTeachersButton = new JButton("View Teachers");
        JButton viewParentsButton = new JButton("View Parents");
        JButton viewClassesButton = new JButton("View Classes");
        JButton addClassButton = new JButton("Add Class");
        JButton viewAttendanceButton = new JButton("View Attendance");
        JButton viewMarksButton = new JButton("View All Marks");

        controlPanel.add(addTeacherButton);
        controlPanel.add(addStudentButton);
        controlPanel.add(addClassButton);
        controlPanel.add(viewStudentsButton);
        controlPanel.add(viewTeachersButton);
        controlPanel.add(viewParentsButton);
        controlPanel.add(viewClassesButton);
        controlPanel.add(viewAttendanceButton);
        controlPanel.add(viewMarksButton);
        controlPanel.add(new JLabel());

        mainPanel.add(controlPanel, BorderLayout.NORTH);

        resultTable = new JTable();
        JScrollPane scrollPane = new JScrollPane(resultTable);
        mainPanel.add(scrollPane, BorderLayout.CENTER);

        JTextField searchField = new JTextField(20);
        JButton searchButton = new JButton("Search");
        JPanel searchPanel = new JPanel();
        searchPanel.add(new JLabel("Search:"));
        searchPanel.add(searchField);
        searchPanel.add(searchButton);
        mainPanel.add(searchPanel, BorderLayout.SOUTH);

        searchButton.addActionListener(e -> {
            String text = searchField.getText();
            if (text.trim().length() == 0) {
                sorter.setRowFilter(null);
            } else {
                sorter.setRowFilter(RowFilter.regexFilter("(?i)" + text));
            }
        });

        addTeacherButton.addActionListener(e -> showAddTeacherDialog());
        addStudentButton.addActionListener(e -> showAddStudentDialog());
        viewStudentsButton.addActionListener(e -> updateTable(dbHelper.fetchStudents()));
        viewTeachersButton.addActionListener(e -> updateTable(dbHelper.fetchTeachers()));
        viewParentsButton.addActionListener(e -> updateTable(dbHelper.fetchParents()));
        viewClassesButton.addActionListener(e -> updateTable(dbHelper.fetchClasses()));
        addClassButton.addActionListener(e -> showAddClassDialog());
        viewAttendanceButton.addActionListener(e -> updateTable(dbHelper.fetchAllAttendance()));
        viewMarksButton.addActionListener(e -> updateTable(dbHelper.fetchAllMarks()));
    }

    private void showAddStudentDialog() {
        JDialog dialog = new JDialog(this, "Add Student", true);
        dialog.setSize(300, 250);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel(new GridLayout(5, 2, 5, 5));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        panel.add(new JLabel("Name:"));
        JTextField nameField = new JTextField();
        panel.add(nameField);

        panel.add(new JLabel("Class:"));
        JComboBox<ClassInfo> classComboBox = new JComboBox<>(new Vector<>(dbHelper.getAllClasses()));
        panel.add(classComboBox);

        panel.add(new JLabel("Parent:"));
        JComboBox<String> parentComboBox = new JComboBox<>(new Vector<>(dbHelper.getParentNames()));
        panel.add(parentComboBox);

        JButton addButton = new JButton("Add");
        JButton cancelButton = new JButton("Cancel");

        panel.add(addButton);
        panel.add(cancelButton);

        addButton.addActionListener(e -> {
            String name = nameField.getText().trim();
            ClassInfo selectedClass = (ClassInfo) classComboBox.getSelectedItem();
            String selectedParent = (String) parentComboBox.getSelectedItem();

            if (name.isEmpty() || selectedClass == null || selectedParent == null) {
                JOptionPane.showMessageDialog(dialog, "Please fill in all fields", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            int classId = selectedClass.getId();
            int parentId = Integer.parseInt(selectedParent.split(" - ")[0]);

            try {
                String result = dbHelper.addStudent(name, classId, parentId);
                JOptionPane.showMessageDialog(dialog, result);
                dialog.dispose();
            } catch (InvalidInputException ex) {
                JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        cancelButton.addActionListener(e -> dialog.dispose());

        dialog.add(panel);
        dialog.setVisible(true);
    }

    private void initializeTeacherUI() {
        JPanel controlPanel = new JPanel(new GridLayout(2, 2, 10, 10));
        controlPanel.setBorder(BorderFactory.createTitledBorder("Teacher Controls"));

        JButton markAttendanceButton = new JButton("Mark Attendance");
        JButton viewAttendanceButton = new JButton("View Attendance");
        JButton addMarkButton = new JButton("Add Mark");
        JButton viewMarksButton = new JButton("View Marks");

        controlPanel.add(markAttendanceButton);
        controlPanel.add(viewAttendanceButton);
        controlPanel.add(addMarkButton);
        controlPanel.add(viewMarksButton);

        mainPanel.add(controlPanel, BorderLayout.NORTH);

        resultTable = new JTable();
        JScrollPane scrollPane = new JScrollPane(resultTable);
        mainPanel.add(scrollPane, BorderLayout.CENTER);

        markAttendanceButton.addActionListener(e -> showMarkAttendanceDialog());
        viewAttendanceButton.addActionListener(e -> showViewAttendanceDialog());
        addMarkButton.addActionListener(e -> showAddMarkDialog());
        viewMarksButton.addActionListener(e -> showViewMarksDialog());
    }

    private void initializeStudentUI() {
        JPanel controlPanel = new JPanel(new GridLayout(1, 1, 10, 10));
        controlPanel.setBorder(BorderFactory.createTitledBorder("Student Controls"));

        JButton viewAttendanceButton = new JButton("View My Attendance");
        JButton viewMarksButton = new JButton("View My Marks");

        controlPanel.add(viewAttendanceButton);
        controlPanel.add(viewMarksButton);

        mainPanel.add(controlPanel, BorderLayout.NORTH);

        resultTable = new JTable();
        JScrollPane scrollPane = new JScrollPane(resultTable);
        mainPanel.add(scrollPane, BorderLayout.CENTER);

        viewAttendanceButton.addActionListener(e -> updateTable(dbHelper.viewAttendance(user.getAssociatedId())));
        viewMarksButton.addActionListener(e -> updateTable(dbHelper.fetchMarks(user.getAssociatedId())));

    }

    private void showAddMarkDialog() {
        JDialog dialog = new JDialog(this, "Add Mark", true);
        dialog.setSize(400, 300);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel(new GridLayout(6, 2, 5, 5));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        panel.add(new JLabel("Class:"));
        JComboBox<ClassInfo> classComboBox = new JComboBox<>(new Vector<>(dbHelper.getAllClasses()));
        panel.add(classComboBox);

        panel.add(new JLabel("Student:"));
        JComboBox<String> studentComboBox = new JComboBox<>();
        panel.add(studentComboBox);

        panel.add(new JLabel("Subject:"));
        JTextField subjectField = new JTextField();
        panel.add(subjectField);

        panel.add(new JLabel("Mark:"));
        JTextField markField = new JTextField();
        panel.add(markField);

        panel.add(new JLabel("Date:"));
        JTextField dateField = new JTextField(LocalDate.now().toString());
        panel.add(dateField);

        JButton addButton = new JButton("Add");
        JButton cancelButton = new JButton("Cancel");

        panel.add(addButton);
        panel.add(cancelButton);

        classComboBox.addActionListener(e -> {
            ClassInfo selectedClass = (ClassInfo) classComboBox.getSelectedItem();
            if (selectedClass != null) {
                studentComboBox
                        .setModel(new DefaultComboBoxModel<>(dbHelper.getStudentsByClassId(selectedClass.getId())));
            }
        });

        classComboBox.setSelectedIndex(0);

        addButton.addActionListener(e -> {
            String selectedStudent = (String) studentComboBox.getSelectedItem();
            if (selectedStudent != null) {
                int studentId = Integer.parseInt(selectedStudent.split(" - ")[0]);
                String subject = subjectField.getText().trim();
                int mark = Integer.parseInt(markField.getText().trim());
                LocalDate date = LocalDate.parse(dateField.getText());

                try {
                    String result = dbHelper.addMark(studentId, subject, mark, date);
                    JOptionPane.showMessageDialog(dialog, result);
                    dialog.dispose();
                } catch (InvalidInputException ex) {
                    JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        cancelButton.addActionListener(e -> dialog.dispose());

        dialog.add(panel);
        dialog.setVisible(true);
    }

    private void showViewMarksDialog() {
        JDialog dialog = new JDialog(this, "View Marks", true);
        dialog.setSize(400, 200);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel(new GridLayout(3, 2, 5, 5));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        panel.add(new JLabel("Class:"));
        JComboBox<ClassInfo> classComboBox = new JComboBox<>(new Vector<>(dbHelper.getAllClasses()));
        panel.add(classComboBox);

        panel.add(new JLabel("Student:"));
        JComboBox<String> studentComboBox = new JComboBox<>();
        panel.add(studentComboBox);

        JButton viewButton = new JButton("View");
        JButton cancelButton = new JButton("Cancel");

        panel.add(viewButton);
        panel.add(cancelButton);

        classComboBox.addActionListener(e -> {
            ClassInfo selectedClass = (ClassInfo) classComboBox.getSelectedItem();
            if (selectedClass != null) {
                studentComboBox
                        .setModel(new DefaultComboBoxModel<>(dbHelper.getStudentsByClassId(selectedClass.getId())));
            }
        });
        classComboBox.setSelectedIndex(0);
        viewButton.addActionListener(e -> {
            String selectedStudent = (String) studentComboBox.getSelectedItem();
            if (selectedStudent != null) {
                int studentId = Integer.parseInt(selectedStudent.split(" - ")[0]);
                updateTable(dbHelper.fetchMarks(studentId));
                dialog.dispose();
            }
        });

        cancelButton.addActionListener(e -> dialog.dispose());

        dialog.add(panel);
        dialog.setVisible(true);
    }

    private void initializeParentUI() {
        JPanel controlPanel = new JPanel(new GridLayout(1, 1, 10, 10));
        controlPanel.setBorder(BorderFactory.createTitledBorder("Parent Controls"));
        JButton viewChildrenAttendanceButton = new JButton("View Children's Attendance");
        JButton viewChildrenMarksButton = new JButton("View Children's Marks");

        controlPanel.add(viewChildrenAttendanceButton);
        controlPanel.add(viewChildrenMarksButton);

        mainPanel.add(controlPanel, BorderLayout.NORTH);

        resultTable = new JTable();
        JScrollPane scrollPane = new JScrollPane(resultTable);
        mainPanel.add(scrollPane, BorderLayout.CENTER);

        viewChildrenAttendanceButton.addActionListener(e -> {
            List<Integer> childrenIds = dbHelper.getChildrenIdsByParentId(user.getAssociatedId());
            updateTable(dbHelper.viewAttendanceForStudents(childrenIds));
        });
        viewChildrenMarksButton.addActionListener(e -> {
            List<Integer> childrenIds = dbHelper.getChildrenIdsByParentId(user.getAssociatedId());
            DefaultTableModel combinedModel = new DefaultTableModel(
                    new String[] { "Student ID", "Student Name", "Subject", "Mark", "Date" }, 0);
            for (int childId : childrenIds) {
                DefaultTableModel childMarks = dbHelper.fetchMarks(childId);
                String childName = dbHelper.getStudentName(childId);
                for (int i = 0; i < childMarks.getRowCount(); i++) {
                    Vector<Object> row = new Vector<>();
                    row.add(childId);
                    row.add(childName);
                    row.addAll(childMarks.getDataVector().get(i));
                    combinedModel.addRow(row);
                }
            }
            updateTable(combinedModel);
        });

    }

    private void updateTable(DefaultTableModel model) {
        resultTable.setModel(model);
        sorter = new TableRowSorter<>(model);
        resultTable.setRowSorter(sorter);
    }

    private void showAddTeacherDialog() {
        JDialog dialog = new JDialog(this, "Add Teacher", true);
        dialog.setSize(300, 200);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel(new GridLayout(4, 2, 5, 5));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        panel.add(new JLabel("Name:"));
        JTextField nameField = new JTextField();
        panel.add(nameField);

        panel.add(new JLabel("Subject:"));
        JTextField subjectField = new JTextField();
        panel.add(subjectField);

        panel.add(new JLabel("Password:"));
        JPasswordField passwordField = new JPasswordField();
        panel.add(passwordField);

        JButton addButton = new JButton("Add");
        JButton cancelButton = new JButton("Cancel");

        panel.add(addButton);
        panel.add(cancelButton);

        addButton.addActionListener(e -> {
            String name = nameField.getText().trim();
            String subject = subjectField.getText().trim();
            String password = new String(passwordField.getPassword()).trim();

            try {
                String result = dbHelper.addTeacher(name, subject, password);
                JOptionPane.showMessageDialog(dialog, result);
                dialog.dispose();
            } catch (InvalidInputException ex) {
                JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        cancelButton.addActionListener(e -> dialog.dispose());

        dialog.add(panel);
        dialog.setVisible(true);
    }

    private void showAddClassDialog() {
        String className = JOptionPane.showInputDialog(this, "Enter class name:");
        if (className != null && !className.trim().isEmpty()) {
            try {
                String result = dbHelper.addClass(className.trim());
                JOptionPane.showMessageDialog(this, result);
            } catch (InvalidInputException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void showMarkAttendanceDialog() {
        JDialog dialog = new JDialog(this, "Mark Attendance", true);
        dialog.setSize(400, 300);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel(new GridLayout(5, 2, 5, 5));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        panel.add(new JLabel("Class:"));
        JComboBox<ClassInfo> classComboBox = new JComboBox<>(new Vector<>(dbHelper.getAllClasses()));
        panel.add(classComboBox);

        panel.add(new JLabel("Student:"));
        JComboBox<String> studentComboBox = new JComboBox<>();
        panel.add(studentComboBox);

        panel.add(new JLabel("Date:"));
        JTextField dateField = new JTextField(LocalDate.now().toString());
        panel.add(dateField);

        panel.add(new JLabel("Status:"));
        String[] statuses = { "Present", "Absent", "Late" };
        JComboBox<String> statusComboBox = new JComboBox<>(statuses);
        panel.add(statusComboBox);

        JButton markButton = new JButton("Mark");
        JButton cancelButton = new JButton("Cancel");

        panel.add(markButton);
        panel.add(cancelButton);

        classComboBox.addActionListener(e -> {
            ClassInfo selectedClass = (ClassInfo) classComboBox.getSelectedItem();
            if (selectedClass != null) {
                studentComboBox
                        .setModel(new DefaultComboBoxModel<>(dbHelper.getStudentsByClassId(selectedClass.getId())));
            }
        });

        classComboBox.setSelectedIndex(0);

        markButton.addActionListener(e -> {
            String selectedStudent = (String) studentComboBox.getSelectedItem();
            if (selectedStudent != null) {
                int studentId = Integer.parseInt(selectedStudent.split(" - ")[0]);
                LocalDate date = LocalDate.parse(dateField.getText());
                String status = (String) statusComboBox.getSelectedItem();

                try {
                    String result = dbHelper.markAttendance(studentId, date, status);
                    JOptionPane.showMessageDialog(dialog, result);
                    dialog.dispose();
                } catch (InvalidInputException ex) {
                    JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        cancelButton.addActionListener(e -> dialog.dispose());

        dialog.add(panel);
        dialog.setVisible(true);
    }

    private void showViewAttendanceDialog() {
        JDialog dialog = new JDialog(this, "View Attendance", true);
        dialog.setSize(400, 200);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel(new GridLayout(3, 2, 5, 5));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        panel.add(new JLabel("Class:"));
        JComboBox<ClassInfo> classComboBox = new JComboBox<>(new Vector<>(dbHelper.getAllClasses()));
        panel.add(classComboBox);

        panel.add(new JLabel("Date:"));
        JTextField dateField = new JTextField(LocalDate.now().toString());
        panel.add(dateField);

        JButton viewButton = new JButton("View");
        JButton cancelButton = new JButton("Cancel");

        panel.add(viewButton);
        panel.add(cancelButton);

        viewButton.addActionListener(e -> {
            ClassInfo selectedClass = (ClassInfo) classComboBox.getSelectedItem();
            LocalDate date = LocalDate.parse(dateField.getText());

            if (selectedClass != null) {
                updateTable(dbHelper.viewAttendanceByClass(selectedClass.getId(), date));
                dialog.dispose();
            }
        });

        cancelButton.addActionListener(e -> dialog.dispose());

        dialog.add(panel);
        dialog.setVisible(true);
    }

    private void showChangePasswordDialog() {
        JDialog dialog = new JDialog(this, "Change Password", true);
        dialog.setSize(300, 200);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel(new GridLayout(3, 2, 5, 5));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        panel.add(new JLabel("New Password:"));
        JPasswordField newPasswordField = new JPasswordField();
        panel.add(newPasswordField);

        panel.add(new JLabel("Confirm Password:"));
        JPasswordField confirmPasswordField = new JPasswordField();
        panel.add(confirmPasswordField);

        JButton changeButton = new JButton("Change");
        JButton cancelButton = new JButton("Cancel");

        panel.add(changeButton);
        panel.add(cancelButton);

        changeButton.addActionListener(e -> {
            String newPassword = new String(newPasswordField.getPassword()).trim();
            String confirmPassword = new String(confirmPasswordField.getPassword()).trim();

            if (!newPassword.equals(confirmPassword)) {
                JOptionPane.showMessageDialog(dialog, "Passwords do not match", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            try {
                boolean success = dbHelper.changePassword(user.getId(), newPassword);
                if (success) {
                    JOptionPane.showMessageDialog(dialog, "Password changed successfully");
                    dialog.dispose();
                } else {
                    JOptionPane.showMessageDialog(dialog, "Failed to change password", "Error",
                            JOptionPane.ERROR_MESSAGE);
                }
            } catch (InvalidInputException ex) {
                JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        cancelButton.addActionListener(e -> dialog.dispose());

        dialog.add(panel);
        dialog.setVisible(true);
    }

    private String capitalize(String str) {
        if (str == null || str.isEmpty()) {
            return str;
        }
        return str.substring(0, 1).toUpperCase() + str.substring(1).toLowerCase();
    }
}