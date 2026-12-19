package server;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Quản lý kết nối và thao tác với Cơ sở dữ liệu MySQL (XAMPP / MariaDB)
 * Mặc định: Host localhost:3306, Database ltm_db, User root, Password rỗng
 */
public class MySqlManager {
    private static final String DB_HOST = "localhost";
    private static final int DB_PORT = 3306;
    private static final String DB_NAME = "ltm_db";
    private static final String DB_USER = "root";
    private static final String DB_PASS = "";

    private static volatile MySqlManager instance;
    private boolean isConnected = false;

    private MySqlManager() {
        initDatabase();
    }

    public static MySqlManager getInstance() {
        if (instance == null) {
            synchronized (MySqlManager.class) {
                if (instance == null) {
                    instance = new MySqlManager();
                }
            }
        }
        return instance;
    }

    public boolean isConnected() {
        return isConnected;
    }

    /**
     * Khởi tạo kết nối tới MySQL XAMPP và tự động tạo Database / Table nếu chưa có
     */
    public synchronized boolean initDatabase() {
        try {
            // Nạp Driver MySQL JDBC
            try {
                Class.forName("com.mysql.cj.jdbc.Driver");
            } catch (ClassNotFoundException e) {
                System.out.println("[MySqlManager] Chưa tìm thấy Driver com.mysql.cj.jdbc.Driver trong Classpath.");
                isConnected = false;
                return false;
            }

            // 1. Kết nối thử tới MySQL Server (cổng 3306) để tạo CSDL ltm_db nếu chưa tồn tại
            String serverUrl = "jdbc:mysql://" + DB_HOST + ":" + DB_PORT + "/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8";
            try (Connection conn = DriverManager.getConnection(serverUrl, DB_USER, DB_PASS);
                 Statement stmt = conn.createStatement()) {
                stmt.executeUpdate("CREATE DATABASE IF NOT EXISTS `" + DB_NAME + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;");
            }

            // 2. Kết nối trực tiếp vào Database ltm_db và tạo các bảng nếu chưa có
            String dbUrl = "jdbc:mysql://" + DB_HOST + ":" + DB_PORT + "/" + DB_NAME + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8";
            try (Connection conn = DriverManager.getConnection(dbUrl, DB_USER, DB_PASS);
                 Statement stmt = conn.createStatement()) {
                
                // Tạo bảng users
                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS `users` (" +
                    "  `id` INT AUTO_INCREMENT PRIMARY KEY," +
                    "  `username` VARCHAR(50) NOT NULL UNIQUE," +
                    "  `password` VARCHAR(100) NOT NULL," +
                    "  `full_name` VARCHAR(100) NOT NULL," +
                    "  `role` VARCHAR(20) NOT NULL DEFAULT 'Member'," +
                    "  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;"
                );

                // Tạo bảng contacts
                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS `contacts` (" +
                    "  `id` INT AUTO_INCREMENT PRIMARY KEY," +
                    "  `name` VARCHAR(100) NOT NULL," +
                    "  `email` VARCHAR(100) NOT NULL," +
                    "  `phone` VARCHAR(20) NOT NULL," +
                    "  `subject` VARCHAR(255) NOT NULL," +
                    "  `message` TEXT NOT NULL," +
                    "  `status` VARCHAR(20) NOT NULL DEFAULT 'Pending'," +
                    "  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;"
                );
                try {
                    stmt.executeUpdate("ALTER TABLE `contacts` ADD COLUMN `status` VARCHAR(20) NOT NULL DEFAULT 'Pending'");
                } catch (Exception ignored) {}

                // Tạo bảng chat_messages
                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS `chat_messages` (" +
                    "  `id` INT AUTO_INCREMENT PRIMARY KEY," +
                    "  `sender` VARCHAR(50) NOT NULL," +
                    "  `receiver` VARCHAR(50) NOT NULL DEFAULT 'Mọi người'," +
                    "  `content` TEXT NOT NULL," +
                    "  `ip_address` VARCHAR(50) NOT NULL DEFAULT '127.0.0.1'," +
                    "  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;"
                );

                // Tạo bảng access_logs
                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS `access_logs` (" +
                    "  `id` INT AUTO_INCREMENT PRIMARY KEY," +
                    "  `client_address` VARCHAR(100) NOT NULL," +
                    "  `method` VARCHAR(10) NOT NULL," +
                    "  `path` VARCHAR(255) NOT NULL," +
                    "  `status_code` INT NOT NULL," +
                    "  `duration_ms` INT NOT NULL DEFAULT 0," +
                    "  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;"
                );

                // Chèn tài khoản mặc định nếu bảng users còn rỗng
                try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM `users`")) {
                    if (rs.next() && rs.getInt(1) == 0) {
                        stmt.executeUpdate("INSERT INTO `users` (`username`, `password`, `full_name`, `role`, `created_at`) VALUES " +
                            "('admin', '123456', 'Quản Trị Viên (Admin)', 'Admin', '2026-09-01 08:00:00')," +
                            "('user1', '123', 'Sinh Viên Kiểm Thử (user1)', 'Member', '2026-09-01 08:00:00')," +
                            "('laptop1', '123456', 'Người dùng Laptop 1', 'Member', '2026-09-01 08:00:00')," +
                            "('laptop2', '123456', 'Người dùng Laptop 2', 'Member', '2026-09-01 08:00:00')," +
                            "('user', '123456', 'Khách thử nghiệm', 'Guest', '2026-09-01 08:00:00');"
                        );
                    }
                }
            }

            isConnected = true;
            System.out.println("[MySqlManager] ✅ Đã kết nối thành công tới CSDL MySQL trong XAMPP (Database: " + DB_NAME + ")!");
            return true;
        } catch (SQLException e) {
            isConnected = false;
            System.out.println("[MySqlManager] ⚠️ Không thể kết nối tới MySQL XAMPP (" + e.getMessage() + "). Server sẽ tự động dùng chế độ CSDL JSON File.");
            return false;
        }
    }

    private Connection getConnection() throws SQLException {
        String dbUrl = "jdbc:mysql://" + DB_HOST + ":" + DB_PORT + "/" + DB_NAME + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8";
        return DriverManager.getConnection(dbUrl, DB_USER, DB_PASS);
    }

    // ==========================================
    // CÁC THAO TÁC BẢNG USERS
    // ==========================================
    public List<DatabaseManager.UserEntry> loadAllUsers() {
        List<DatabaseManager.UserEntry> list = new ArrayList<>();
        if (!isConnected) return list;
        String sql = "SELECT `id`, `username`, `password`, `full_name`, `role`, `created_at` FROM `users` ORDER BY `id` ASC";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new DatabaseManager.UserEntry(
                    rs.getInt("id"),
                    rs.getString("username"),
                    rs.getString("password"),
                    rs.getString("full_name"),
                    rs.getString("role"),
                    rs.getString("created_at")
                ));
            }
        } catch (SQLException e) {
            System.err.println("[MySqlManager] Lỗi nạp users: " + e.getMessage());
        }
        return list;
    }

    public void insertUser(DatabaseManager.UserEntry u) {
        if (!isConnected) return;
        String sql = "INSERT INTO `users` (`id`, `username`, `password`, `full_name`, `role`, `created_at`) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, u.id);
            ps.setString(2, u.username);
            ps.setString(3, u.password);
            ps.setString(4, u.fullName);
            ps.setString(5, u.role);
            ps.setString(6, u.createdAt);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[MySqlManager] Lỗi insert user: " + e.getMessage());
        }
    }

    public void updateUserPassword(String username, String newPassword) {
        if (!isConnected) return;
        String sql = "UPDATE `users` SET `password` = ? WHERE `username` = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newPassword);
            ps.setString(2, username);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[MySqlManager] Lỗi update user password: " + e.getMessage());
        }
    }

    // ==========================================
    // CÁC THAO TÁC BẢNG CONTACTS
    // ==========================================
    public List<DatabaseManager.ContactEntry> loadAllContacts() {
        List<DatabaseManager.ContactEntry> list = new ArrayList<>();
        if (!isConnected) return list;
        String sql = "SELECT `id`, `name`, `email`, `phone`, `subject`, `message`, `status`, `created_at` FROM `contacts` ORDER BY `id` ASC";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String st = "Pending";
                try { st = rs.getString("status"); } catch (Exception ignored) {}
                if (st == null || st.isEmpty()) st = "Pending";
                list.add(new DatabaseManager.ContactEntry(
                    rs.getInt("id"),
                    rs.getString("name"),
                    rs.getString("email"),
                    rs.getString("phone"),
                    rs.getString("subject"),
                    rs.getString("message"),
                    st,
                    rs.getString("created_at")
                ));
            }
        } catch (SQLException e) {
            System.err.println("[MySqlManager] Lỗi nạp contacts: " + e.getMessage());
        }
        return list;
    }

    public void insertContact(DatabaseManager.ContactEntry c) {
        if (!isConnected) return;
        String sql = "INSERT INTO `contacts` (`id`, `name`, `email`, `phone`, `subject`, `message`, `status`, `created_at`) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, c.id);
            ps.setString(2, c.name);
            ps.setString(3, c.email);
            ps.setString(4, c.phone);
            ps.setString(5, c.subject);
            ps.setString(6, c.message);
            ps.setString(7, c.status != null ? c.status : "Pending");
            ps.setString(8, c.createdAt);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[MySqlManager] Lỗi insert contact: " + e.getMessage());
        }
    }

    public void updateContact(DatabaseManager.ContactEntry c) {
        if (!isConnected) return;
        String sql = "UPDATE `contacts` SET `name` = ?, `email` = ?, `phone` = ?, `subject` = ?, `message` = ?, `status` = ? WHERE `id` = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.name);
            ps.setString(2, c.email);
            ps.setString(3, c.phone);
            ps.setString(4, c.subject);
            ps.setString(5, c.message);
            ps.setString(6, c.status != null ? c.status : "Pending");
            ps.setInt(7, c.id);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[MySqlManager] Lỗi update contact: " + e.getMessage());
        }
    }

    public void deleteContact(int id) {
        if (!isConnected) return;
        String sql = "DELETE FROM `contacts` WHERE `id` = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[MySqlManager] Lỗi delete contact: " + e.getMessage());
        }
    }

    // ==========================================
    // CÁC THAO TÁC BẢNG CHAT_MESSAGES
    // ==========================================
    public List<DatabaseManager.ChatMessage> loadAllMessages() {
        List<DatabaseManager.ChatMessage> list = new ArrayList<>();
        if (!isConnected) return list;
        String sql = "SELECT `id`, `sender`, `receiver`, `content`, `ip_address`, `created_at` FROM `chat_messages` ORDER BY `id` ASC";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new DatabaseManager.ChatMessage(
                    rs.getInt("id"),
                    rs.getString("sender"),
                    rs.getString("receiver"),
                    rs.getString("content"),
                    rs.getString("ip_address"),
                    rs.getString("created_at")
                ));
            }
        } catch (SQLException e) {
            System.err.println("[MySqlManager] Lỗi nạp chat: " + e.getMessage());
        }
        return list;
    }

    public void insertMessage(DatabaseManager.ChatMessage m) {
        if (!isConnected) return;
        String sql = "INSERT INTO `chat_messages` (`id`, `sender`, `receiver`, `content`, `ip_address`, `created_at`) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, m.id);
            ps.setString(2, m.sender);
            ps.setString(3, m.receiver);
            ps.setString(4, m.content);
            ps.setString(5, m.ipAddress);
            ps.setString(6, m.timestamp);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[MySqlManager] Lỗi insert chat: " + e.getMessage());
        }
    }

    // ==========================================
    // CÁC THAO TÁC BẢNG ACCESS_LOGS
    // ==========================================
    public List<DatabaseManager.AccessLogEntry> loadRecentLogs(int limit) {
        List<DatabaseManager.AccessLogEntry> list = new ArrayList<>();
        if (!isConnected) return list;
        String sql = "SELECT `id`, `client_address`, `method`, `path`, `status_code`, `duration_ms`, `created_at` FROM `access_logs` ORDER BY `id` DESC LIMIT ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new DatabaseManager.AccessLogEntry(
                        rs.getInt("id"),
                        rs.getString("client_address"),
                        rs.getString("method"),
                        rs.getString("path"),
                        rs.getInt("status_code"),
                        rs.getLong("duration_ms"),
                        rs.getString("created_at")
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("[MySqlManager] Lỗi nạp logs: " + e.getMessage());
        }
        return list;
    }

    public void insertAccessLog(DatabaseManager.AccessLogEntry l) {
        if (!isConnected) return;
        String sql = "INSERT INTO `access_logs` (`id`, `client_address`, `method`, `path`, `status_code`, `duration_ms`, `created_at`) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, l.id);
            ps.setString(2, l.clientIp);
            ps.setString(3, l.method);
            ps.setString(4, l.path);
            ps.setInt(5, l.statusCode);
            ps.setLong(6, l.durationMs);
            ps.setString(7, l.timestamp);
            ps.executeUpdate();
        } catch (SQLException e) {
            // bỏ qua lỗi trùng khóa nếu có
        }
    }

    /**
     * Đồng bộ toàn bộ dữ liệu từ bộ nhớ RAM (đọc từ file JSON chuẩn) sang MySQL
     * Đảm bảo giữ nguyên vẹn dữ liệu cũ và chuẩn mã hóa UTF-8 tiếng Việt 100%
     */
    public synchronized void syncAllFromMemory(List<DatabaseManager.UserEntry> users,
                                               List<DatabaseManager.ContactEntry> contacts,
                                               List<DatabaseManager.ChatMessage> messages,
                                               List<DatabaseManager.AccessLogEntry> logs) {
        if (!isConnected) return;
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {

            // 1. Đồng bộ Users
            if (users != null && !users.isEmpty()) {
                stmt.executeUpdate("DELETE FROM `users`");
                String sql = "INSERT INTO `users` (`id`, `username`, `password`, `full_name`, `role`, `created_at`) VALUES (?, ?, ?, ?, ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    for (DatabaseManager.UserEntry u : users) {
                        ps.setInt(1, u.id);
                        ps.setString(2, u.username);
                        ps.setString(3, u.password);
                        ps.setString(4, u.fullName);
                        ps.setString(5, u.role);
                        ps.setString(6, u.createdAt);
                        ps.executeUpdate();
                    }
                }
            }

            // 2. Đồng bộ Contacts
            if (contacts != null && !contacts.isEmpty()) {
                stmt.executeUpdate("DELETE FROM `contacts`");
                String sql = "INSERT INTO `contacts` (`id`, `name`, `email`, `phone`, `subject`, `message`, `status`, `created_at`) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    for (DatabaseManager.ContactEntry c : contacts) {
                        ps.setInt(1, c.id);
                        ps.setString(2, c.name);
                        ps.setString(3, c.email);
                        ps.setString(4, c.phone);
                        ps.setString(5, c.subject);
                        ps.setString(6, c.message);
                        ps.setString(7, c.status != null ? c.status : "Pending");
                        ps.setString(8, c.createdAt);
                        ps.executeUpdate();
                    }
                }
            }

            // 3. Đồng bộ Messages
            if (messages != null && !messages.isEmpty()) {
                stmt.executeUpdate("DELETE FROM `chat_messages`");
                String sql = "INSERT INTO `chat_messages` (`id`, `sender`, `receiver`, `content`, `ip_address`, `created_at`) VALUES (?, ?, ?, ?, ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    for (DatabaseManager.ChatMessage m : messages) {
                        ps.setInt(1, m.id);
                        ps.setString(2, m.sender);
                        ps.setString(3, m.receiver);
                        ps.setString(4, m.content);
                        ps.setString(5, m.ipAddress);
                        ps.setString(6, m.timestamp);
                        ps.executeUpdate();
                    }
                }
            }

            // 4. Đồng bộ Access Logs
            if (logs != null && !logs.isEmpty()) {
                String sql = "INSERT IGNORE INTO `access_logs` (`id`, `client_address`, `method`, `path`, `status_code`, `duration_ms`, `created_at`) VALUES (?, ?, ?, ?, ?, ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    int count = 0;
                    int start = Math.max(0, logs.size() - 500);
                    for (int i = start; i < logs.size(); i++) {
                        DatabaseManager.AccessLogEntry l = logs.get(i);
                        ps.setInt(1, l.id);
                        ps.setString(2, l.clientIp);
                        ps.setString(3, l.method);
                        ps.setString(4, l.path);
                        ps.setInt(5, l.statusCode);
                        ps.setLong(6, l.durationMs);
                        ps.setString(7, l.timestamp);
                        ps.addBatch();
                        count++;
                        if (count % 100 == 0) {
                            ps.executeBatch();
                        }
                    }
                    ps.executeBatch();
                }
            }

            System.out.println("[MySqlManager] ✅ Đã phục hồi và đồng bộ toàn bộ CSDL sang MySQL thành công (kèm Access Logs)! ");
        } catch (SQLException e) {
            System.err.println("[MySqlManager] Lỗi đồng bộ sang MySQL: " + e.getMessage());
        }
    }
}
