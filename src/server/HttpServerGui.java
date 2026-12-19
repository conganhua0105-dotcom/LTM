package server;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.io.File;
import java.net.URI;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * Giao diện đồ họa (GUI) quản trị Web Server sử dụng Java Swing
 * Thiết kế theo phong cách Bảng Điều Khiển Mạng chuyên nghiệp, độ tương phản cao, rõ nét
 * Hỗ trợ chọn địa chỉ IP lắng nghe (0.0.0.0, LAN, Localhost), quản lý CSDL trực quan.
 */
public class HttpServerGui extends JFrame implements ServerLogListener {
    private JComboBox<String> cmbHost;
    private JSpinner portSpinner;
    private JTextField webRootField;
    private ModernButton btnStart;
    private ModernButton btnStop;
    private ModernButton btnOpenBrowser;
    private ModernButton btnOpenData;
    private JLabel lblStatus;
    private JPanel statusBadgePanel;

    // Các thẻ thống kê
    private JLabel valTotalRequests;
    private JLabel valActiveThreads;
    private JLabel valDbRecords;
    private JLabel valUptime;

    // Bảng request
    private DefaultTableModel tableModel;
    private JTable requestTable;

    // Bảng CSDL
    private DefaultTableModel contactsTableModel;
    private JTable contactsTable;
    private DefaultTableModel chatTableModel;
    private JTable chatTable;
    private DefaultTableModel usersTableModel;
    private JTable usersTable;
    private DefaultTableModel logsTableModel;
    private JTable logsTable;

    // Console log
    private JTextArea consoleArea;

    // Chat trực tiếp trên Server GUI
    private JTextField txtServerChatSender;
    private JTextArea txtServerChatArea;
    private JTextField txtServerChatInput;
    private int lastServerChatCount = -1;

    // Đồng bộ 2 Web Server Ngang Hàng (P2P Database Replication)
    private JTextField txtPeerHost;
    private JSpinner peerPortSpinner;
    private ModernButton btnTogglePeerSync;
    private JLabel lblPeerStatus;
    private DefaultTableModel syncLogsModel;
    private JTable syncLogsTable;
    private JTextField txtDemoContactName;
    private JTextField txtDemoContactMsg;
    private JLabel lblSyncStats;

    private HttpServer server;
    private Thread serverThread;
    private long serverStartTime = 0;
    private final AtomicInteger requestCounter = new AtomicInteger(0);
    private javax.swing.Timer uptimeTimer;

    public HttpServerGui() {
        super("Bảng Điều Khiển Web Server HTTP/1.1 • Đồ Án Lập Trình Mạng (Client - Server & Database)");
        initUI();
    }

    private void initUI() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1080, 720);
        setMinimumSize(new Dimension(920, 600));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));

        // 1. THANH ĐIỀU KHIỂN TRÊN CÙNG (2 HÀNG RÕ RÀNG, KHÔNG BAO GIỜ BỊ CHE KHUẤT)
        JPanel topContainer = new JPanel(new BorderLayout(8, 8));
        topContainer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(226, 232, 240)),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        topContainer.setBackground(Color.WHITE);

        // Hàng 1: Tiêu đề hệ thống và Trạng thái Server (Badge nổi bật góc trên bên phải)
        JPanel headerRow = new JPanel(new BorderLayout(10, 0));
        headerRow.setOpaque(false);

        JPanel titlePanel = new JPanel(new GridLayout(2, 1, 0, 2));
        titlePanel.setOpaque(false);
        JLabel mainTitle = new JLabel("HỆ THỐNG WEB SERVER HTTP/1.1 (MÔ HÌNH CLIENT - SERVER)");
        mainTitle.setFont(new Font("Segoe UI", Font.BOLD, 15));
        mainTitle.setForeground(new Color(15, 23, 42));

        JLabel subTitle = new JLabel("Giao thức TCP Socket • Đa luồng Worker Pool • Hỗ trợ 2 Laptop • CSDL MySQL (XAMPP) & JSON");
        subTitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        subTitle.setForeground(new Color(100, 116, 139));
        titlePanel.add(mainTitle);
        titlePanel.add(subTitle);
        headerRow.add(titlePanel, BorderLayout.WEST);

        // Badge Trạng thái: Bọc trong Panel có màu nền và viền bo tròn rõ nét
        statusBadgePanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 6));
        statusBadgePanel.setBackground(new Color(254, 226, 226)); // Màu đỏ nhạt lúc dừng
        statusBadgePanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(248, 113, 113), 1, true),
                BorderFactory.createEmptyBorder(2, 6, 2, 6)));
        statusBadgePanel.setPreferredSize(new Dimension(280, 36));

        lblStatus = new JLabel("● TRẠNG THÁI: ĐÃ DỪNG", SwingConstants.CENTER);
        lblStatus.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblStatus.setForeground(new Color(185, 28, 28));
        statusBadgePanel.add(lblStatus);
        headerRow.add(statusBadgePanel, BorderLayout.EAST);

        topContainer.add(headerRow, BorderLayout.NORTH);

        // Hàng 2: Toolbar các trường cấu hình và nút bấm điều khiển
        JPanel controlsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        controlsRow.setOpaque(false);

        JLabel lblIp = new JLabel("IP Lắng nghe:");
        lblIp.setFont(new Font("Segoe UI", Font.BOLD, 12));
        controlsRow.add(lblIp);

        cmbHost = new JComboBox<>();
        cmbHost.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        List<String> availableIps = HttpServer.getAvailableIpAddresses();
        for (String ip : availableIps) {
            if ("0.0.0.0".equals(ip)) {
                cmbHost.addItem("0.0.0.0 (Mọi card mạng - 2 Laptop/Máy ảo)");
            } else if ("127.0.0.1".equals(ip)) {
                cmbHost.addItem("127.0.0.1 (Localhost)");
            } else {
                cmbHost.addItem(ip + " (Mạng LAN)");
            }
        }
        cmbHost.setPreferredSize(new Dimension(210, 30));
        controlsRow.add(cmbHost);

        JLabel lblPort = new JLabel("Port:");
        lblPort.setFont(new Font("Segoe UI", Font.BOLD, 12));
        controlsRow.add(lblPort);

        portSpinner = new JSpinner(new SpinnerNumberModel(8080, 1024, 65535, 1));
        portSpinner.setPreferredSize(new Dimension(75, 30));
        controlsRow.add(portSpinner);

        JLabel lblRoot = new JLabel("Web Root:");
        lblRoot.setFont(new Font("Segoe UI", Font.BOLD, 12));
        controlsRow.add(lblRoot);

        webRootField = new JTextField("www", 6);
        webRootField.setPreferredSize(new Dimension(65, 30));
        controlsRow.add(webRootField);

        // Nút Khởi động Server: Xanh lá đậm, chữ trắng
        btnStart = new ModernButton("Khởi Động Server", new Color(21, 128, 61), new Color(22, 163, 74), Color.WHITE);
        btnStart.addActionListener(e -> startServer());
        controlsRow.add(btnStart);

        // Nút Dừng Server: Đỏ sẫm, chữ trắng
        btnStop = new ModernButton("Dừng Server", new Color(185, 28, 28), new Color(220, 38, 38), Color.WHITE);
        btnStop.setEnabled(false);
        btnStop.addActionListener(e -> stopServer());
        controlsRow.add(btnStop);

        // Nút Mở Trình Duyệt: Xanh dương Navy, chữ trắng
        btnOpenBrowser = new ModernButton("Mở Trình Duyệt", new Color(30, 64, 175), new Color(37, 99, 235), Color.WHITE);
        btnOpenBrowser.setEnabled(false);
        btnOpenBrowser.addActionListener(e -> openInBrowser());
        controlsRow.add(btnOpenBrowser);

        // Nút Mở Thư Mục CSDL: Xám ghi
        btnOpenData = new ModernButton("Thư Mục CSDL", new Color(71, 85, 105), new Color(100, 116, 139), Color.WHITE);
        btnOpenData.addActionListener(e -> openDataFolder());
        controlsRow.add(btnOpenData);

        topContainer.add(controlsRow, BorderLayout.SOUTH);
        add(topContainer, BorderLayout.NORTH);

        // 2. KHU VỰC THẺ THỐNG KÊ (METRICS CARDS: 4 THẺ)
        JPanel statsPanel = new JPanel(new GridLayout(1, 4, 12, 0));
        statsPanel.setBorder(BorderFactory.createEmptyBorder(6, 16, 8, 16));
        statsPanel.setOpaque(false);

        valTotalRequests = new JLabel("0", SwingConstants.CENTER);
        valActiveThreads = new JLabel("0", SwingConstants.CENTER);
        valDbRecords = new JLabel("0 liên hệ • 0 chat", SwingConstants.CENTER);
        valUptime = new JLabel("00:00:00", SwingConstants.CENTER);

        statsPanel.add(createCard("TỔNG REQUESTS", valTotalRequests, new Color(30, 64, 175)));
        statsPanel.add(createCard("LUỒNG HOẠT ĐỘNG", valActiveThreads, new Color(21, 128, 61)));
        statsPanel.add(createCard("DỮ LIỆU CSDL (DATABASE)", valDbRecords, new Color(109, 40, 217)));
        statsPanel.add(createCard("THỜI GIAN CHẠY (UPTIME)", valUptime, new Color(180, 83, 9)));

        JPanel centerContainer = new JPanel(new BorderLayout(5, 5));
        centerContainer.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 8));
        centerContainer.add(statsPanel, BorderLayout.NORTH);

        // 3. TABS TRUNG TÂM: BẢNG REQUESTS, CONSOLE LOG, CSDL VIEWER
        JTabbedPane tabbedPane = new JTabbedPane();

        // Tab 1: Danh sách Request thời gian thực
        String[] columnNames = { "STT", "Thời gian", "Client IP:Port", "Method", "Đường dẫn (Path)", "Status Code",
                "Độ trễ (ms)", "Dung lượng" };
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        requestTable = new JTable(tableModel);
        requestTable.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        requestTable.setRowHeight(26);
        requestTable.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));
        requestTable.getTableHeader().setBackground(new Color(241, 245, 249));
        requestTable.getTableHeader().setForeground(new Color(30, 41, 59));
        requestTable.setShowVerticalLines(true);
        requestTable.setGridColor(new Color(226, 232, 240));

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(JLabel.CENTER);
        requestTable.getColumnModel().getColumn(0).setCellRenderer(centerRenderer);
        requestTable.getColumnModel().getColumn(1).setCellRenderer(centerRenderer);
        requestTable.getColumnModel().getColumn(3).setCellRenderer(centerRenderer);
        requestTable.getColumnModel().getColumn(5).setCellRenderer(centerRenderer);
        requestTable.getColumnModel().getColumn(6).setCellRenderer(centerRenderer);
        requestTable.getColumnModel().getColumn(7).setCellRenderer(centerRenderer);

        requestTable.getColumnModel().getColumn(0).setPreferredWidth(45);
        requestTable.getColumnModel().getColumn(1).setPreferredWidth(85);
        requestTable.getColumnModel().getColumn(2).setPreferredWidth(140);
        requestTable.getColumnModel().getColumn(3).setPreferredWidth(70);
        requestTable.getColumnModel().getColumn(4).setPreferredWidth(260);
        requestTable.getColumnModel().getColumn(5).setPreferredWidth(95);
        requestTable.getColumnModel().getColumn(6).setPreferredWidth(85);
        requestTable.getColumnModel().getColumn(7).setPreferredWidth(95);

        JScrollPane tableScroll = new JScrollPane(requestTable);
        tableScroll.setBorder(BorderFactory.createLineBorder(new Color(226, 232, 240)));
        tabbedPane.addTab("1. Lịch Sử Requests Socket", tableScroll);

        // Tab 2: Console Log
        consoleArea = new JTextArea();
        consoleArea.setBackground(new Color(15, 23, 42));
        consoleArea.setForeground(new Color(226, 232, 240));
        consoleArea.setFont(new Font("Consolas", Font.PLAIN, 12));
        consoleArea.setEditable(false);
        consoleArea.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        JScrollPane consoleScroll = new JScrollPane(consoleArea);
        consoleScroll.setBorder(BorderFactory.createLineBorder(new Color(226, 232, 240)));

        JPanel consolePanel = new JPanel(new BorderLayout());
        consolePanel.add(consoleScroll, BorderLayout.CENTER);

        JPanel consoleBottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        ModernButton btnClearLog = new ModernButton("Xóa Nhật Ký", new Color(71, 85, 105), new Color(100, 116, 139), Color.WHITE);
        btnClearLog.setPreferredSize(new Dimension(110, 28));
        btnClearLog.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        btnClearLog.addActionListener(e -> consoleArea.setText(""));
        consoleBottom.add(btnClearLog);
        consolePanel.add(consoleBottom, BorderLayout.SOUTH);

        tabbedPane.addTab("2. Nhật Ký Hệ Thống (Console Log)", consolePanel);

        // Tab 3: Quản Lý Cơ Sở Dữ Liệu (Database Viewer)
        JPanel dbViewPanel = createDatabaseViewPanel();
        tabbedPane.addTab("3. Cơ Sở Dữ Liệu (Database)", dbViewPanel);

        // Tab 4: Phòng Chat Mạng (Chat Trực Tiếp Với Client)
        JPanel serverChatPanel = createServerChatPanel();
        tabbedPane.addTab("4. Phòng Chat Mạng (Chat Với Client)", serverChatPanel);

        // Tab 5: Đồng Bộ 2 Web Server (P2P Replication)
        JPanel serverSyncPanel = createServerSyncPanel();
        tabbedPane.addTab("5. Đồng Bộ 2 Web Server (P2P Sync)", serverSyncPanel);

        centerContainer.add(tabbedPane, BorderLayout.CENTER);
        add(centerContainer, BorderLayout.CENTER);

        // Timer cập nhật uptime và số liệu CSDL
        uptimeTimer = new javax.swing.Timer(1000, e -> updateUptime());

        // Nạp dữ liệu CSDL lần đầu lên bảng
        refreshDatabaseTables();
        refreshServerChat();
        refreshSyncPanel();
    }

    private JPanel createDatabaseViewPanel() {
        JPanel panel = new JPanel(new BorderLayout(6, 6));
        panel.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));

        JTabbedPane dbSubTabs = new JTabbedPane();

        // Bảng 1: Bảng Liên Hệ (Contacts)
        String[] contactCols = { "ID", "Họ Tên", "Email", "Số ĐT", "Tiêu Đề", "Nội Dung Lời Nhắn", "Thời Gian Lưu" };
        contactsTableModel = new DefaultTableModel(contactCols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        contactsTable = new JTable(contactsTableModel);
        contactsTable.setRowHeight(24);
        contactsTable.getColumnModel().getColumn(0).setPreferredWidth(40);
        contactsTable.getColumnModel().getColumn(1).setPreferredWidth(130);
        contactsTable.getColumnModel().getColumn(2).setPreferredWidth(150);
        contactsTable.getColumnModel().getColumn(3).setPreferredWidth(100);
        contactsTable.getColumnModel().getColumn(4).setPreferredWidth(140);
        contactsTable.getColumnModel().getColumn(5).setPreferredWidth(260);
        contactsTable.getColumnModel().getColumn(6).setPreferredWidth(140);

        JPanel contactsPanel = new JPanel(new BorderLayout(4, 4));
        contactsPanel.add(new JScrollPane(contactsTable), BorderLayout.CENTER);

        JPanel contactsBar = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        ModernButton btnDelContact = new ModernButton("Xóa Liên Hệ Chọn", new Color(185, 28, 28), new Color(220, 38, 38), Color.WHITE);
        btnDelContact.setPreferredSize(new Dimension(140, 28));
        btnDelContact.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        btnDelContact.addActionListener(e -> deleteSelectedContact());
        contactsBar.add(btnDelContact);
        contactsPanel.add(contactsBar, BorderLayout.SOUTH);

        dbSubTabs.addTab("Bảng Liên Hệ (contacts)", contactsPanel);

        // Bảng 2: Bảng Tin Nhắn Chat (chat_messages)
        String[] chatCols = { "ID", "Người Gửi", "Người Nhận", "Nội Dung Tin Nhắn", "Địa Chỉ IP", "Thời Gian" };
        chatTableModel = new DefaultTableModel(chatCols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        chatTable = new JTable(chatTableModel);
        chatTable.setRowHeight(24);
        chatTable.getColumnModel().getColumn(0).setPreferredWidth(40);
        chatTable.getColumnModel().getColumn(1).setPreferredWidth(120);
        chatTable.getColumnModel().getColumn(2).setPreferredWidth(120);
        chatTable.getColumnModel().getColumn(3).setPreferredWidth(320);
        chatTable.getColumnModel().getColumn(4).setPreferredWidth(130);
        chatTable.getColumnModel().getColumn(5).setPreferredWidth(140);

        JPanel chatPanel = new JPanel(new BorderLayout(4, 4));
        chatPanel.add(new JScrollPane(chatTable), BorderLayout.CENTER);
        dbSubTabs.addTab("Bảng Tin Nhắn Chat (chat_messages)", chatPanel);

        // Bảng 3: Bảng Tài Khoản & Mật Khẩu (users)
        String[] userCols = { "ID", "Tên Đăng Nhập", "Mật Khẩu (Password)", "Họ và Tên", "Phân Quyền (Role)", "Ngày Tạo" };
        usersTableModel = new DefaultTableModel(userCols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        usersTable = new JTable(usersTableModel);
        usersTable.setRowHeight(24);
        usersTable.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        usersTable.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));
        usersTable.getColumnModel().getColumn(0).setPreferredWidth(40);
        usersTable.getColumnModel().getColumn(1).setPreferredWidth(130);
        usersTable.getColumnModel().getColumn(2).setPreferredWidth(140);
        usersTable.getColumnModel().getColumn(3).setPreferredWidth(180);
        usersTable.getColumnModel().getColumn(4).setPreferredWidth(110);
        usersTable.getColumnModel().getColumn(5).setPreferredWidth(140);
        JPanel usersPanel = new JPanel(new BorderLayout(4, 4));
        usersPanel.add(new JScrollPane(usersTable), BorderLayout.CENTER);
        dbSubTabs.addTab("Bảng Tài Khoản & Mật Khẩu (users)", usersPanel);

        // Bảng 4: Bảng Nhật Ký Truy Cập (access_logs)
        String[] logCols = { "ID", "Client IP", "Method", "Đường Dẫn (Path)", "Status Code", "Độ Trễ", "Thời Gian" };
        logsTableModel = new DefaultTableModel(logCols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        logsTable = new JTable(logsTableModel);
        logsTable.setRowHeight(24);
        logsTable.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        logsTable.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));
        JPanel logsPanel = new JPanel(new BorderLayout(4, 4));
        logsPanel.add(new JScrollPane(logsTable), BorderLayout.CENTER);
        dbSubTabs.addTab("Bảng Nhật Ký Socket (access_logs)", logsPanel);

        panel.add(dbSubTabs, BorderLayout.CENTER);

        JPanel topDbBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        ModernButton btnRefreshDb = new ModernButton("Làm Mới Dữ Liệu CSDL", new Color(30, 64, 175), new Color(37, 99, 235), Color.WHITE);
        btnRefreshDb.setPreferredSize(new Dimension(170, 28));
        btnRefreshDb.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        btnRefreshDb.addActionListener(e -> refreshDatabaseTables());
        topDbBar.add(btnRefreshDb);

        JLabel lblDbNote = new JLabel("Dữ liệu được lưu trữ bền vững tại thư mục data/ (JSON Database Engine)");
        lblDbNote.setFont(new Font("Segoe UI", Font.ITALIC, 12));
        lblDbNote.setForeground(new Color(100, 116, 139));
        topDbBar.add(lblDbNote);

        panel.add(topDbBar, BorderLayout.NORTH);
        return panel;
    }

    private void refreshDatabaseTables() {
        DatabaseManager.getInstance().reloadAllData();
        // Nạp contacts
        contactsTableModel.setRowCount(0);
        List<DatabaseManager.ContactEntry> contacts = DatabaseManager.getInstance().getAllContacts();
        for (DatabaseManager.ContactEntry c : contacts) {
            contactsTableModel.addRow(new Object[] {
                c.id, c.name, c.email, c.phone, c.subject, c.message, c.createdAt
            });
        }

        // Nạp messages
        chatTableModel.setRowCount(0);
        List<DatabaseManager.ChatMessage> msgs = DatabaseManager.getInstance().getRecentMessages(100);
        for (DatabaseManager.ChatMessage m : msgs) {
            chatTableModel.addRow(new Object[] {
                m.id, m.sender, m.receiver, m.content, m.ipAddress, m.timestamp
            });
        }

        // Nạp users
        if (usersTableModel != null) {
            usersTableModel.setRowCount(0);
            List<DatabaseManager.UserEntry> users = DatabaseManager.getInstance().getAllUsers();
            for (DatabaseManager.UserEntry u : users) {
                usersTableModel.addRow(new Object[] {
                    u.id, u.username, u.password, u.fullName, u.role, u.createdAt
                });
            }
        }

        // Nạp access logs
        if (logsTableModel != null) {
            logsTableModel.setRowCount(0);
            List<DatabaseManager.AccessLogEntry> logs = DatabaseManager.getInstance().getRecentLogs(100);
            for (DatabaseManager.AccessLogEntry l : logs) {
                logsTableModel.addRow(new Object[] {
                    l.id, l.clientIp, l.method, l.path, l.statusCode, l.durationMs + " ms", l.timestamp
                });
            }
        }

        updateDbStatsLabel();
    }

    private void deleteSelectedContact() {
        int row = contactsTable.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn một dòng liên hệ cần xóa trong bảng!", "Thông báo", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int id = (int) contactsTableModel.getValueAt(row, 0);
        int confirm = JOptionPane.showConfirmDialog(this, "Bạn có chắc muốn xóa bản ghi liên hệ ID=" + id + " khỏi CSDL?", "Xác nhận", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            DatabaseManager.getInstance().deleteContact(id);
            refreshDatabaseTables();
            log("DATABASE", "AdminGUI", "Đã xóa bản ghi liên hệ ID=" + id + " khỏi CSDL.");
        }
    }

    private void updateDbStatsLabel() {
        int cCount = DatabaseManager.getInstance().getContactCount();
        int mCount = DatabaseManager.getInstance().getMessageCount();
        valDbRecords.setText(cCount + " liên hệ • " + mCount + " chat");
    }

    private JPanel createCard(String title, JLabel valueLabel, Color accentColor) {
        JPanel card = new JPanel(new BorderLayout(4, 4));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(226, 232, 240), 1),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        JLabel titleLabel = new JLabel(title, SwingConstants.CENTER);
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 11));
        titleLabel.setForeground(new Color(100, 116, 139));

        valueLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        valueLabel.setForeground(accentColor);

        card.add(titleLabel, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);
        return card;
    }

    private String getSelectedHost() {
        String item = (String) cmbHost.getSelectedItem();
        if (item == null) return "0.0.0.0";
        if (item.contains(" ")) {
            return item.split(" ")[0];
        }
        return item;
    }

    private void startServer() {
        int port = (int) portSpinner.getValue();
        String webRoot = webRootField.getText().trim();
        String host = getSelectedHost();

        server = new HttpServer(host, port, webRoot, this);
        serverThread = new Thread(() -> {
            server.start();
            SwingUtilities.invokeLater(this::resetUiToStopped);
        });
        serverThread.start();

        try {
            Thread.sleep(300);
        } catch (InterruptedException ignored) {
        }

        if (!server.isRunning()) {
            JOptionPane.showMessageDialog(this,
                    "Không thể mở Web Server trên " + host + ":" + port
                            + "!\nCổng này đang bị ứng dụng khác chiếm dụng.\nHãy đổi sang số cổng khác (ví dụ: 8081, 9000).",
                    "Lỗi Xung Đột Cổng (Port Conflict)",
                    JOptionPane.ERROR_MESSAGE);
            resetUiToStopped();
            return;
        }

        serverStartTime = System.currentTimeMillis();
        uptimeTimer.start();

        btnStart.setEnabled(false);
        btnStop.setEnabled(true);
        btnOpenBrowser.setEnabled(true);
        cmbHost.setEnabled(false);
        portSpinner.setEnabled(false);
        webRootField.setEnabled(false);

        statusBadgePanel.setBackground(new Color(220, 252, 231)); // Nền xanh lá nhạt
        statusBadgePanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(74, 222, 128), 1, true),
                BorderFactory.createEmptyBorder(2, 6, 2, 6)));
        lblStatus.setText("● TRẠNG THÁI: ĐANG CHẠY (PORT " + port + ")");
        lblStatus.setForeground(new Color(21, 128, 61));

        log("SYSTEM", "ServerControl", "Web Server đã khởi chạy thành công trên " + host + ":" + port);
    }

    private void stopServer() {
        if (server != null) {
            server.stop();
        }
        resetUiToStopped();
        log("SYSTEM", "ServerControl", "Web Server đã dừng an toàn.");
    }

    private void resetUiToStopped() {
        if (uptimeTimer != null) {
            uptimeTimer.stop();
        }
        btnStart.setEnabled(true);
        btnStop.setEnabled(false);
        btnOpenBrowser.setEnabled(false);
        cmbHost.setEnabled(true);
        portSpinner.setEnabled(true);
        webRootField.setEnabled(true);

        statusBadgePanel.setBackground(new Color(254, 226, 226)); // Nền đỏ nhạt
        statusBadgePanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(248, 113, 113), 1, true),
                BorderFactory.createEmptyBorder(2, 6, 2, 6)));
        lblStatus.setText("● TRẠNG THÁI: ĐÃ DỪNG");
        lblStatus.setForeground(new Color(185, 28, 28));
        valActiveThreads.setText("0");
    }

    private void openInBrowser() {
        int port = (int) portSpinner.getValue();
        try {
            Desktop.getDesktop().browse(new URI("http://localhost:" + port));
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Không thể mở trình duyệt: " + ex.getMessage());
        }
    }

    private void openDataFolder() {
        try {
            File dataDir = new File("data");
            if (!dataDir.exists()) dataDir.mkdirs();
            Desktop.getDesktop().open(dataDir);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Không thể mở thư mục: " + ex.getMessage());
        }
    }

    private void updateUptime() {
        if (serverStartTime == 0)
            return;
        long elapsedSec = (System.currentTimeMillis() - serverStartTime) / 1000;
        long hrs = elapsedSec / 3600;
        long mins = (elapsedSec % 3600) / 60;
        long secs = elapsedSec % 60;
        valUptime.setText(String.format("%02d:%02d:%02d", hrs, mins, secs));
        valActiveThreads.setText(String.valueOf(Thread.activeCount()));
        updateDbStatsLabel();
        refreshServerChat();
        refreshSyncPanel();
    }

    private JPanel createServerChatPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        JLabel lblName = new JLabel("Tên hiển thị của Server:");
        lblName.setFont(new Font("Segoe UI", Font.BOLD, 12));
        topBar.add(lblName);

        txtServerChatSender = new JTextField("Server (Laptop-1)", 14);
        txtServerChatSender.setFont(new Font("Segoe UI", Font.BOLD, 12));
        topBar.add(txtServerChatSender);

        JLabel lblNote = new JLabel("Tin nhắn bạn gửi ở đây sẽ truyền qua Socket và hiển thị ngay trên Laptop 2 / Máy ảo!");
        lblNote.setFont(new Font("Segoe UI", Font.ITALIC, 11));
        lblNote.setForeground(new Color(100, 116, 139));
        topBar.add(lblNote);

        panel.add(topBar, BorderLayout.NORTH);

        txtServerChatArea = new JTextArea();
        txtServerChatArea.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        txtServerChatArea.setEditable(false);
        txtServerChatArea.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(new JScrollPane(txtServerChatArea), BorderLayout.CENTER);

        JPanel sendRow = new JPanel(new BorderLayout(8, 0));
        txtServerChatInput = new JTextField();
        txtServerChatInput.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        txtServerChatInput.addActionListener(e -> sendServerChatMessage());
        sendRow.add(txtServerChatInput, BorderLayout.CENTER);

        ModernButton btnSend = new ModernButton("Gửi Cho Client", new Color(21, 128, 61), new Color(22, 163, 74), Color.WHITE);
        btnSend.setPreferredSize(new Dimension(135, 32));
        btnSend.addActionListener(e -> sendServerChatMessage());
        sendRow.add(btnSend, BorderLayout.EAST);

        panel.add(sendRow, BorderLayout.SOUTH);
        return panel;
    }

    private void sendServerChatMessage() {
        String msg = txtServerChatInput.getText().trim();
        if (msg.isEmpty()) return;

        String sender = txtServerChatSender.getText().trim();
        if (sender.isEmpty()) sender = "Server (Laptop-1)";

        txtServerChatInput.setText("");

        DatabaseManager.getInstance().addMessage(sender, "Mọi người", msg, "Server-Host");
        log("CHAT", "ServerHost", "[" + sender + " -> Mọi người]: " + msg);
        refreshServerChat();
        refreshDatabaseTables();
    }

    private void refreshServerChat() {
        if (txtServerChatArea == null) return;
        List<DatabaseManager.ChatMessage> msgs = DatabaseManager.getInstance().getRecentMessages(100);
        if (msgs.size() == lastServerChatCount) return;
        lastServerChatCount = msgs.size();

        StringBuilder sb = new StringBuilder();
        for (DatabaseManager.ChatMessage m : msgs) {
            if (m.receiver != null && !m.receiver.trim().isEmpty() && !"Mọi người".equalsIgnoreCase(m.receiver)) {
                sb.append(String.format("[%s] 🔒 [Chat Riêng tới @%s] %s (%s): %s%n", m.timestamp, m.receiver, m.sender, m.ipAddress, m.content));
            } else {
                sb.append(String.format("[%s] [Chung] %s (%s): %s%n", m.timestamp, m.sender, m.ipAddress, m.content));
            }
        }
        txtServerChatArea.setText(sb.toString());
        txtServerChatArea.setCaretPosition(txtServerChatArea.getDocument().getLength());
    }

    @Override
    public void onLog(String time, String level, String client, String message) {
        SwingUtilities.invokeLater(() -> {
            if (time == null || time.isEmpty()) {
                String now = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
                consoleArea.append(String.format("[%s] [%-7s] [%s] %s%n", now, level, client, message));
            } else {
                consoleArea.append(String.format("[%s] [%-7s] [%s] %s%n", time, level, client, message));
            }
            consoleArea.setCaretPosition(consoleArea.getDocument().getLength());
        });
    }

    private void log(String level, String client, String message) {
        onLog("", level, client, message);
    }

    @Override
    public void onRequestCompleted(String clientAddress, String method, String path, int statusCode, long durationMs,
            int bytesLength) {
        SwingUtilities.invokeLater(() -> {
            int stt = requestCounter.incrementAndGet();
            valTotalRequests.setText(String.valueOf(stt));

            String timeStr = new SimpleDateFormat("HH:mm:ss").format(new Date());
            String sizeStr = bytesLength >= 1024 ? String.format("%.1f KB", bytesLength / 1024.0) : bytesLength + " B";

            tableModel.addRow(new Object[] {
                    stt,
                    timeStr,
                    clientAddress,
                    method,
                    path,
                    statusCode,
                    durationMs + " ms",
                    sizeStr
            });

            // Tự động cuộn xuống dòng mới nhất
            requestTable.scrollRectToVisible(requestTable.getCellRect(requestTable.getRowCount() - 1, 0, true));

            // Định kỳ nạp lại bảng CSDL khi có request POST
            if ("POST".equalsIgnoreCase(method) || "DELETE".equalsIgnoreCase(method)) {
                refreshDatabaseTables();
                refreshSyncPanel();
            }
        });
    }

    private JPanel createServerSyncPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        // 1. THANH CẤU HÌNH PEER SERVER TRÊN CÙNG
        JPanel topConfig = new JPanel(new BorderLayout(6, 6));
        topConfig.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder("Cấu Hình Kết Nối 2 Web Server Ngang Hàng (P2P 2-Way Database Replication)"),
                BorderFactory.createEmptyBorder(6, 8, 6, 8)));
        topConfig.setBackground(Color.WHITE);

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        row1.setOpaque(false);
        row1.add(new JLabel("IP Server đối tác (Lap kia):"));
        txtPeerHost = new JTextField("127.0.0.1", 12);
        txtPeerHost.setFont(new Font("Consolas", Font.BOLD, 12));
        row1.add(txtPeerHost);

        row1.add(new JLabel("Port đối tác:"));
        peerPortSpinner = new JSpinner(new SpinnerNumberModel(8081, 1, 65535, 1));
        peerPortSpinner.setPreferredSize(new Dimension(80, 28));
        row1.add(peerPortSpinner);

        btnTogglePeerSync = new ModernButton("Bật Kết Nối Đồng Bộ", new Color(21, 128, 61), new Color(22, 163, 74), Color.WHITE);
        btnTogglePeerSync.setPreferredSize(new Dimension(175, 30));
        btnTogglePeerSync.addActionListener(e -> togglePeerSync());
        row1.add(btnTogglePeerSync);

        ModernButton btnTestPeer = new ModernButton("Kiểm Tra Kết Nối", new Color(30, 64, 175), new Color(37, 99, 235), Color.WHITE);
        btnTestPeer.setPreferredSize(new Dimension(145, 30));
        btnTestPeer.addActionListener(e -> testPeerConnection());
        row1.add(btnTestPeer);

        topConfig.add(row1, BorderLayout.NORTH);

        JPanel row2 = new JPanel(new BorderLayout(10, 0));
        row2.setOpaque(false);
        lblPeerStatus = new JLabel("● Trạng thái: Chưa kết nối (Bấm 'Bật Kết Nối Đồng Bộ' sau khi nhập IP)");
        lblPeerStatus.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblPeerStatus.setForeground(new Color(185, 28, 28));
        row2.add(lblPeerStatus, BorderLayout.WEST);

        JLabel lblHint = new JLabel("Không cần sửa code! Nhập IP Wi-Fi của Laptop đối tác để tự động đồng bộ CSDL Web Server 2 chiều.");
        lblHint.setFont(new Font("Segoe UI", Font.ITALIC, 11));
        lblHint.setForeground(new Color(100, 116, 139));
        row2.add(lblHint, BorderLayout.EAST);

        topConfig.add(row2, BorderLayout.SOUTH);
        panel.add(topConfig, BorderLayout.NORTH);

        // 2. PHẦN GIỮA: CHIA 2 KHU VỰC (TRÁI: BẢNG DỮ LIỆU ĐỒNG BỘ CSDL, PHẢI: BẢNG THỬ NGHIỆM ĐỒNG BỘ NHANH)
        JSplitPane splitCenter = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        splitCenter.setResizeWeight(0.6);
        splitCenter.setDividerLocation(580);

        // Bên trái: Bảng Dữ Liệu Đồng Bộ Realtime
        JPanel leftPanel = new JPanel(new BorderLayout(4, 4));
        leftPanel.setBorder(BorderFactory.createTitledBorder("Nhật Ký Dữ Liệu CSDL Đang Được Đồng Bộ (Contacts & Chat Realtime)"));

        JPanel statsBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        lblSyncStats = new JLabel("Đang tải dữ liệu CSDL...");
        lblSyncStats.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblSyncStats.setForeground(new Color(30, 64, 175));
        statsBar.add(lblSyncStats);
        leftPanel.add(statsBar, BorderLayout.NORTH);

        String[] syncCols = { "Loại CSDL", "ID", "Người Gửi / Tên", "Nội Dung / Tiêu Đề", "Thời Gian", "Nguồn Dữ Liệu" };
        syncLogsModel = new DefaultTableModel(syncCols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        syncLogsTable = new JTable(syncLogsModel);
        syncLogsTable.setRowHeight(25);
        syncLogsTable.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        syncLogsTable.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));
        syncLogsTable.getColumnModel().getColumn(0).setPreferredWidth(85);
        syncLogsTable.getColumnModel().getColumn(1).setPreferredWidth(45);
        syncLogsTable.getColumnModel().getColumn(2).setPreferredWidth(120);
        syncLogsTable.getColumnModel().getColumn(3).setPreferredWidth(210);
        syncLogsTable.getColumnModel().getColumn(4).setPreferredWidth(130);
        syncLogsTable.getColumnModel().getColumn(5).setPreferredWidth(140);
        leftPanel.add(new JScrollPane(syncLogsTable), BorderLayout.CENTER);

        JPanel leftBottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        ModernButton btnRefreshSync = new ModernButton("Làm Mới CSDL", new Color(71, 85, 105), new Color(100, 116, 139), Color.WHITE);
        btnRefreshSync.setPreferredSize(new Dimension(120, 26));
        btnRefreshSync.addActionListener(e -> refreshSyncPanel());
        leftBottom.add(btnRefreshSync);
        leftPanel.add(leftBottom, BorderLayout.SOUTH);

        splitCenter.setLeftComponent(leftPanel);

        // Bên phải: Công Cụ Kiểm Thử Đồng Bộ Nhanh (P2P Sync Test)
        JPanel rightPanel = new JPanel(new BorderLayout(6, 6));
        rightPanel.setBorder(BorderFactory.createTitledBorder("Công Cụ Thử Nghiệm Đồng Bộ Nhanh (Demo Cho Giáo Viên)"));
        rightPanel.setBackground(Color.WHITE);

        JPanel testBox = new JPanel();
        testBox.setLayout(new BoxLayout(testBox, BoxLayout.Y_AXIS));
        testBox.setOpaque(false);
        testBox.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Nhóm 1: Demo Đồng bộ Form Liên hệ
        JLabel lblG1 = new JLabel("1. Thử Nghiệm Đồng Bộ Form Liên Hệ (Contacts):");
        lblG1.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblG1.setAlignmentX(Component.LEFT_ALIGNMENT);
        testBox.add(lblG1);
        testBox.add(Box.createVerticalStrut(6));

        txtDemoContactName = new JTextField("Khách Hàng (Lap A)");
        txtDemoContactName.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        txtDemoContactName.setAlignmentX(Component.LEFT_ALIGNMENT);
        testBox.add(txtDemoContactName);
        testBox.add(Box.createVerticalStrut(6));

        txtDemoContactMsg = new JTextField("Du lieu nay se tu dong luu CSDL ben Lap B ngay lap tuc!");
        txtDemoContactMsg.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        txtDemoContactMsg.setAlignmentX(Component.LEFT_ALIGNMENT);
        testBox.add(txtDemoContactMsg);
        testBox.add(Box.createVerticalStrut(8));

        ModernButton btnSendDemoContact = new ModernButton("GỬI LIÊN HỆ & ĐỒNG BỘ CSDL SANG LAP KIA", new Color(21, 128, 61), new Color(22, 163, 74), Color.WHITE);
        btnSendDemoContact.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        btnSendDemoContact.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnSendDemoContact.addActionListener(e -> sendDemoContactSync());
        testBox.add(btnSendDemoContact);

        testBox.add(Box.createVerticalStrut(18));

        // Nhóm 2: Demo Đồng bộ Tin nhắn Chat
        JLabel lblG2 = new JLabel("2. Thử Nghiệm Đồng Bộ Tin Nhắn Chat:");
        lblG2.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblG2.setAlignmentX(Component.LEFT_ALIGNMENT);
        testBox.add(lblG2);
        testBox.add(Box.createVerticalStrut(8));

        ModernButton btnSendDemoChat = new ModernButton("GỬI TIN NHẮN CHAT TEST SANG LAP KIA", new Color(30, 64, 175), new Color(37, 99, 235), Color.WHITE);
        btnSendDemoChat.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        btnSendDemoChat.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnSendDemoChat.addActionListener(e -> sendDemoChatSync());
        testBox.add(btnSendDemoChat);

        testBox.add(Box.createVerticalStrut(18));

        // Hướng dẫn giải thích
        JTextArea txtGuide = new JTextArea();
        txtGuide.setText(
                "★ NGUYÊN LÝ ĐỒNG BỘ 2 WEB SERVER:\n"
                + "• Khi khách truy cập Web trên Laptop A (hoặc gửi qua GUI), dữ liệu sẽ lưu vào CSDL json của Lap A.\n"
                + "• Đồng thời PeerSyncManager gửi HTTP POST sang Server Lap B.\n"
                + "• Server Lap B nhận gói tin, cập nhật CSDL của nó ngay lập tức.\n"
                + "• Ngược lại: Lap B gửi thì Lap A nhận được y hệt (Đồng bộ 2 chiều - Multi-Master)."
        );
        txtGuide.setFont(new Font("Segoe UI", Font.ITALIC, 11));
        txtGuide.setForeground(new Color(71, 85, 105));
        txtGuide.setBackground(new Color(248, 250, 252));
        txtGuide.setEditable(false);
        txtGuide.setLineWrap(true);
        txtGuide.setWrapStyleWord(true);
        txtGuide.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(226, 232, 240)),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        txtGuide.setAlignmentX(Component.LEFT_ALIGNMENT);
        testBox.add(txtGuide);

        rightPanel.add(new JScrollPane(testBox), BorderLayout.CENTER);
        splitCenter.setRightComponent(rightPanel);

        panel.add(splitCenter, BorderLayout.CENTER);
        return panel;
    }

    private void togglePeerSync() {
        PeerSyncManager syncMgr = PeerSyncManager.getInstance();
        boolean currentlyEnabled = syncMgr.isSyncEnabled();
        if (!currentlyEnabled) {
            String host = txtPeerHost.getText().trim();
            int port = (int) peerPortSpinner.getValue();
            if (host.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Vui lòng nhập IP máy đối tác (Peer IP)!", "Lỗi", JOptionPane.WARNING_MESSAGE);
                return;
            }
            syncMgr.setPeerConfig(host, port, true);
            btnTogglePeerSync.setText("Tắt Đồng Bộ Peer");
            btnTogglePeerSync.setBackground(new Color(185, 28, 28));
            lblPeerStatus.setText("● ĐANG KẾT NỐI: http://" + host + ":" + port + " (2-Way Active)");
            lblPeerStatus.setForeground(new Color(21, 128, 61));
            log("PEER_SYNC", "Config", "Đã bật kết nối đồng bộ 2 Server tới: " + host + ":" + port);
            testPeerConnection();
        } else {
            syncMgr.setPeerConfig("", 8080, false);
            btnTogglePeerSync.setText("Bật Kết Nối Đồng Bộ");
            btnTogglePeerSync.setBackground(new Color(21, 128, 61));
            lblPeerStatus.setText("● Trạng thái: Đã tắt đồng bộ");
            lblPeerStatus.setForeground(new Color(185, 28, 28));
            log("PEER_SYNC", "Config", "Đã ngắt kết nối đồng bộ.");
        }
    }

    private void testPeerConnection() {
        String host = txtPeerHost.getText().trim();
        int port = (int) peerPortSpinner.getValue();
        if (host.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập IP máy đối tác!", "Lỗi", JOptionPane.WARNING_MESSAGE);
            return;
        }
        new Thread(() -> {
            PeerSyncManager.getInstance().setPeerConfig(host, port, true);
            boolean ok = PeerSyncManager.getInstance().checkPeerOnline();
            SwingUtilities.invokeLater(() -> {
                if (ok) {
                    lblPeerStatus.setText("● THÔNG SUỐT: Đã kết nối thành công tới " + host + ":" + port);
                    lblPeerStatus.setForeground(new Color(21, 128, 61));
                    JOptionPane.showMessageDialog(this, "Kết nối thông suốt tới Web Server đối tác (" + host + ":" + port + ")!\nHai máy đã sẵn sàng đồng bộ CSDL 2 chiều.", "Kết Nối Thành Công", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    lblPeerStatus.setText("● KHÔNG THỂ KẾT NỐI tới " + host + ":" + port + " (Kiểm tra IP, mở Port, hoặc tắt Firewall)");
                    lblPeerStatus.setForeground(new Color(185, 28, 28));
                    JOptionPane.showMessageDialog(this, "Không thể kết nối tới Server đối tác " + host + ":" + port + "!\nHãy đảm bảo Server bên máy kia đang BẬT và 2 máy cùng chung mạng Wifi.", "Lỗi Kết Nối", JOptionPane.ERROR_MESSAGE);
                }
            });
        }).start();
    }

    private void sendDemoContactSync() {
        String name = txtDemoContactName.getText().trim();
        String msg = txtDemoContactMsg.getText().trim();
        if (name.isEmpty()) name = "Khách Hàng Demo";
        if (msg.isEmpty()) msg = "Kiểm thử đồng bộ CSDL giữa 2 Web Server.";

        DatabaseManager.ContactEntry entry = DatabaseManager.getInstance().addContact(
                name, "khach@demo.lan", "0901234567", "Đồng bộ Web Server P2P", msg, false);
        log("DATABASE", "LocalHost", "Đã thêm liên hệ mới ID=" + entry.id + " và phát lệnh đồng bộ sang Server đối tác!");
        refreshDatabaseTables();
        refreshSyncPanel();
        JOptionPane.showMessageDialog(this,
                "Đã lưu liên hệ mới vào CSDL máy này!\nNếu đã bật đồng bộ với Lap kia, CSDL bên máy kia sẽ tự động xuất hiện bản ghi này ngay lập tức.",
                "Thành Công", JOptionPane.INFORMATION_MESSAGE);
    }

    private void sendDemoChatSync() {
        String sender = "Web Server (" + getSelectedHost() + ")";
        String msg = "Tin nhắn test đồng bộ 2 chiều gửi lúc: " + new SimpleDateFormat("HH:mm:ss").format(new Date());

        DatabaseManager.ChatMessage chat = DatabaseManager.getInstance().addMessage(sender, "Mọi người", msg, "127.0.0.1", false);
        log("CHAT", "LocalHost", "[" + sender + " -> Mọi người]: " + msg);
        refreshServerChat();
        refreshDatabaseTables();
        refreshSyncPanel();
        JOptionPane.showMessageDialog(this,
                "Đã gửi và đồng bộ tin nhắn chat sang Server đối tác!",
                "Thành Công", JOptionPane.INFORMATION_MESSAGE);
    }

    private void refreshSyncPanel() {
        if (syncLogsModel == null) return;
        SwingUtilities.invokeLater(() -> {
            int cCount = DatabaseManager.getInstance().getContactCount();
            int mCount = DatabaseManager.getInstance().getMessageCount();
            if (lblSyncStats != null) {
                lblSyncStats.setText(String.format("Tổng CSDL máy này: %d liên hệ (Contacts) • %d tin nhắn (Chat)", cCount, mCount));
            }

            syncLogsModel.setRowCount(0);
            List<DatabaseManager.ContactEntry> contacts = DatabaseManager.getInstance().getAllContacts();
            for (DatabaseManager.ContactEntry c : contacts) {
                syncLogsModel.addRow(new Object[] {
                        "Liên Hệ (Web Form)",
                        c.id,
                        c.name,
                        c.subject + ": " + c.message,
                        c.createdAt,
                        "Lưu trong CSDL"
                });
            }

            List<DatabaseManager.ChatMessage> msgs = DatabaseManager.getInstance().getRecentMessages(25);
            for (DatabaseManager.ChatMessage m : msgs) {
                syncLogsModel.addRow(new Object[] {
                        "Tin Nhắn Chat",
                        m.id,
                        m.sender,
                        m.content,
                        m.timestamp,
                        "Truyền qua Socket"
                });
            }

            PeerSyncManager syncMgr = PeerSyncManager.getInstance();
            if (syncMgr.isSyncEnabled() && lblPeerStatus != null) {
                String lastStatus = syncMgr.getLastSyncStatus();
                if (lastStatus != null && !lastStatus.isEmpty()) {
                    if (syncMgr.isPeerOnline()) {
                        lblPeerStatus.setText("● " + lastStatus);
                        lblPeerStatus.setForeground(new Color(21, 128, 61));
                    }
                }
            }
        });
    }

    /**
     * Nút bấm giao diện Flat/Modern đẹp mắt, độ tương phản cao, rõ ràng sắc nét
     */
    public static class ModernButton extends JButton {
        private final Color normalBg;
        private final Color hoverBg;
        private final Color normalFg;
        private boolean isHover = false;
        private boolean isPress = false;

        public ModernButton(String text, Color bg, Color hover, Color fg) {
            super(text);
            this.normalBg = bg;
            this.hoverBg = hover;
            this.normalFg = fg;

            setFont(new Font("Segoe UI", Font.BOLD, 12));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(145, 32));

            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseEntered(java.awt.event.MouseEvent e) {
                    if (isEnabled()) {
                        isHover = true;
                        repaint();
                    }
                }

                @Override
                public void mouseExited(java.awt.event.MouseEvent e) {
                    isHover = false;
                    repaint();
                }

                @Override
                public void mousePressed(java.awt.event.MouseEvent e) {
                    if (isEnabled()) {
                        isPress = true;
                        repaint();
                    }
                }

                @Override
                public void mouseReleased(java.awt.event.MouseEvent e) {
                    isPress = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int width = getWidth();
            int height = getHeight();

            if (!isEnabled()) {
                g2.setColor(new Color(241, 245, 249));
                g2.fillRoundRect(0, 0, width, height, 6, 6);
                g2.setColor(new Color(203, 213, 225));
                g2.drawRoundRect(0, 0, width - 1, height - 1, 6, 6);
                g2.setColor(new Color(148, 163, 184));
            } else {
                if (isPress) {
                    g2.setColor(hoverBg.darker());
                } else if (isHover) {
                    g2.setColor(hoverBg);
                } else {
                    g2.setColor(normalBg);
                }
                g2.fillRoundRect(0, 0, width, height, 6, 6);
                g2.setColor(normalFg);
            }

            FontMetrics fm = g2.getFontMetrics(getFont());
            int textX = (width - fm.stringWidth(getText())) / 2;
            int textY = (height + fm.getAscent() - fm.getDescent()) / 2;

            g2.setFont(getFont());
            g2.drawString(getText(), textX, textY);
            g2.dispose();
        }
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        SwingUtilities.invokeLater(() -> {
            HttpServerGui gui = new HttpServerGui();
            gui.setVisible(true);
        });
    }
}
