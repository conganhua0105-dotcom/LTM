package client;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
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
 * Giao diện đồ họa (GUI) Client HTTP kết nối Socket TCP
 * Dành cho máy Laptop thứ 2 hoặc máy ảo kết nối đến Web Server
 * Tích hợp phòng Chat 2 máy thời gian thực và Bộ kiểm thử tự động.
 */
public class HttpClientGui extends JFrame {
    private JTextField txtHost;
    private JSpinner portSpinner;
    private JLabel lblConnStatus;
    private JPanel connStatusBadge;

    // Tab 1: Request Inspector
    private JComboBox<String> cmbMethod;
    private JTextField txtPath;
    private JTextArea txtRequestBody;
    private JLabel lblResponseStatus;
    private JLabel lblResponseTime;
    private JTextArea txtResponseHeaders;
    private JTextArea txtResponseBody;

    // Tab 2: Phòng Chat 2 máy
    private JTextField txtChatSender;
    private JTextArea txtChatArea;
    private JTextField txtChatMessage;
    private JCheckBox chkAutoRefresh;
    private javax.swing.Timer chatTimer;

    // Tab 3: Auto-Test
    private DefaultTableModel testTableModel;
    private JTable testTable;
    private JLabel lblTestSummary;

    public HttpClientGui() {
        super("HTTP Client TCP Socket • Bảng Điều Khiển Kiểm Thử & Chat Mạng (Đồ Án LTM)");
        initUI();
    }

    private void initUI() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1060, 720);
        setMinimumSize(new Dimension(880, 580));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));

        // 1. THANH KẾT NỐI MẠNG (TOP TOOLBAR)
        JPanel topContainer = new JPanel(new BorderLayout(8, 8));
        topContainer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(226, 232, 240)),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        topContainer.setBackground(Color.WHITE);

        // Header Title & Connection Status Badge
        JPanel headerRow = new JPanel(new BorderLayout(10, 0));
        headerRow.setOpaque(false);

        JPanel titlePanel = new JPanel(new GridLayout(2, 1, 0, 2));
        titlePanel.setOpaque(false);
        JLabel mainTitle = new JLabel("HTTP CLIENT (KẾT NỐI TCP SOCKET THUẦN)");
        mainTitle.setFont(new Font("Segoe UI", Font.BOLD, 15));
        mainTitle.setForeground(new Color(15, 23, 42));

        JLabel subTitle = new JLabel("Gửi gói tin HTTP • Kiểm tra kết nối 2 Laptop / Máy ảo • Chat trực tiếp • Kiểm thử CSDL");
        subTitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        subTitle.setForeground(new Color(100, 116, 139));
        titlePanel.add(mainTitle);
        titlePanel.add(subTitle);
        headerRow.add(titlePanel, BorderLayout.WEST);

        connStatusBadge = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 6));
        connStatusBadge.setBackground(new Color(241, 245, 249));
        connStatusBadge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(203, 213, 225), 1, true),
                BorderFactory.createEmptyBorder(2, 6, 2, 6)));
        connStatusBadge.setPreferredSize(new Dimension(260, 36));

        lblConnStatus = new JLabel("● TRẠNG THÁI: CHƯA KIỂM TRA", SwingConstants.CENTER);
        lblConnStatus.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblConnStatus.setForeground(new Color(100, 116, 139));
        connStatusBadge.add(lblConnStatus);
        headerRow.add(connStatusBadge, BorderLayout.EAST);

        topContainer.add(headerRow, BorderLayout.NORTH);

        // Hàng cài đặt kết nối IP & Port
        JPanel connRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        connRow.setOpaque(false);

        JLabel lblHost = new JLabel("IP Server đích:");
        lblHost.setFont(new Font("Segoe UI", Font.BOLD, 12));
        connRow.add(lblHost);

        txtHost = new JTextField("localhost", 14);
        txtHost.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        txtHost.setPreferredSize(new Dimension(140, 30));
        connRow.add(txtHost);

        JLabel lblPort = new JLabel("Port:");
        lblPort.setFont(new Font("Segoe UI", Font.BOLD, 12));
        connRow.add(lblPort);

        portSpinner = new JSpinner(new SpinnerNumberModel(8080, 1024, 65535, 1));
        portSpinner.setPreferredSize(new Dimension(80, 30));
        connRow.add(portSpinner);

        ClientButton btnPing = new ClientButton("Kiểm Tra Kết Nối (Ping)", new Color(30, 64, 175), new Color(37, 99, 235), Color.WHITE);
        btnPing.setPreferredSize(new Dimension(180, 30));
        btnPing.addActionListener(e -> checkConnection());
        connRow.add(btnPing);

        topContainer.add(connRow, BorderLayout.SOUTH);
        add(topContainer, BorderLayout.NORTH);

        // 2. KHU VỰC TABS CHỨC NĂNG
        JTabbedPane tabbedPane = new JTabbedPane();

        // Tab 1: Request Inspector
        JPanel inspectorPanel = createRequestInspectorPanel();
        tabbedPane.addTab("1. Gửi Yêu Cầu HTTP & Kiểm Tra Phản Hồi", inspectorPanel);

        // Tab 2: Phòng Chat Real-time 2 máy
        JPanel chatPanel = createChatPanel();
        tabbedPane.addTab("2. Phòng Chat Mạng LAN / Máy Ảo", chatPanel);

        // Tab 3: Bộ Kiểm Thử Tự Động (Auto-Test Suite)
        JPanel autoTestPanel = createAutoTestPanel();
        tabbedPane.addTab("3. Bộ Kiểm Thử Tự Động (Auto-Test Suite)", autoTestPanel);

        add(tabbedPane, BorderLayout.CENTER);
    }

    private JPanel createRequestInspectorPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Thanh công cụ gửi Request
        JPanel sendBar = new JPanel(new BorderLayout(8, 8));

        JPanel inputsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        cmbMethod = new JComboBox<>(new String[] { "GET", "POST", "HEAD", "DELETE", "PUT" });
        cmbMethod.setFont(new Font("Segoe UI", Font.BOLD, 12));
        cmbMethod.setPreferredSize(new Dimension(95, 30));
        inputsRow.add(cmbMethod);

        txtPath = new JTextField("/", 28);
        txtPath.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        txtPath.setPreferredSize(new Dimension(280, 30));
        inputsRow.add(txtPath);

        ClientButton btnSend = new ClientButton("GỬI REQUEST", new Color(21, 128, 61), new Color(22, 163, 74), Color.WHITE);
        btnSend.setPreferredSize(new Dimension(140, 30));
        btnSend.addActionListener(e -> executeSendRequest());
        inputsRow.add(btnSend);

        sendBar.add(inputsRow, BorderLayout.NORTH);

        // Hàng các nút mẫu nhanh (Presets)
        JPanel presetsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        JLabel lblPresets = new JLabel("Mẫu kiểm thử nhanh:");
        lblPresets.setFont(new Font("Segoe UI", Font.ITALIC, 11));
        lblPresets.setForeground(new Color(100, 116, 139));
        presetsRow.add(lblPresets);

        presetsRow.add(createPresetBtn("Trang Chủ (/)", "GET", "/", ""));
        presetsRow.add(createPresetBtn("Giới Thiệu (/about.html)", "GET", "/about.html", ""));
        presetsRow.add(createPresetBtn("API Giờ (/api/time)", "GET", "/api/time", ""));
        presetsRow.add(createPresetBtn("API Server (/api/info)", "GET", "/api/info", ""));
        presetsRow.add(createPresetBtn("DS Liên Hệ (/api/contacts)", "GET", "/api/contacts", ""));
        presetsRow.add(createPresetBtn("Gửi Liên Hệ CSDL (POST)", "POST", "/api/contact", "{\"name\":\"Nguyen Huu An\",\"email\":\"an@example.com\",\"phone\":\"0912345678\",\"subject\":\"Kiem thu LTM\",\"message\":\"Gui du lieu qua Socket Client\"}"));
        presetsRow.add(createPresetBtn("Sửa Liên Hệ (PUT)", "PUT", "/api/contacts", "{\"id\":1,\"name\":\"Nguyen Huu An (Updated)\",\"email\":\"an.update@example.com\",\"phone\":\"0988776655\",\"subject\":\"Cap Nhat PUT\",\"message\":\"Sua du lieu thanh cong qua PUT\"}"));
        presetsRow.add(createPresetBtn("Đăng Ký Tài Khoản (POST)", "POST", "/api/register", "{\"username\":\"sinhvien2\",\"password\":\"123456\",\"fullName\":\"Sinh Vien LTM 2\"}"));
        presetsRow.add(createPresetBtn("Thống Kê Traffic (GET)", "GET", "/api/analytics", ""));
        presetsRow.add(createPresetBtn("DS Online (GET)", "GET", "/api/online-users", ""));
        presetsRow.add(createPresetBtn("Lỗi 404 (/not-found)", "GET", "/not-found", ""));
        presetsRow.add(createPresetBtn("HEAD (/)", "HEAD", "/", ""));

        sendBar.add(presetsRow, BorderLayout.SOUTH);
        panel.add(sendBar, BorderLayout.NORTH);

        // Khung chia 2 cột: Trái là Request Body, Phải là Response
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        splitPane.setResizeWeight(0.35);

        // Cột trái: Request Body
        JPanel leftPanel = new JPanel(new BorderLayout(4, 4));
        JLabel lblBodyTitle = new JLabel("Request Body (Dành cho POST):");
        lblBodyTitle.setFont(new Font("Segoe UI", Font.BOLD, 12));
        leftPanel.add(lblBodyTitle, BorderLayout.NORTH);

        txtRequestBody = new JTextArea();
        txtRequestBody.setFont(new Font("Consolas", Font.PLAIN, 12));
        leftPanel.add(new JScrollPane(txtRequestBody), BorderLayout.CENTER);
        splitPane.setLeftComponent(leftPanel);

        // Cột phải: Response hiển thị
        JPanel rightPanel = new JPanel(new BorderLayout(6, 6));

        JPanel resStatusRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 4));
        lblResponseStatus = new JLabel("Status: -");
        lblResponseStatus.setFont(new Font("Segoe UI", Font.BOLD, 13));
        lblResponseStatus.setForeground(new Color(100, 116, 139));
        resStatusRow.add(lblResponseStatus);

        lblResponseTime = new JLabel("Thời gian: 0 ms");
        lblResponseTime.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblResponseTime.setForeground(new Color(100, 116, 139));
        resStatusRow.add(lblResponseTime);
        rightPanel.add(resStatusRow, BorderLayout.NORTH);

        JTabbedPane responseTabs = new JTabbedPane();

        txtResponseBody = new JTextArea();
        txtResponseBody.setFont(new Font("Consolas", Font.PLAIN, 12));
        txtResponseBody.setEditable(false);
        responseTabs.addTab("Nội Dung Phản Hồi (Body)", new JScrollPane(txtResponseBody));

        txtResponseHeaders = new JTextArea();
        txtResponseHeaders.setFont(new Font("Consolas", Font.PLAIN, 12));
        txtResponseHeaders.setEditable(false);
        responseTabs.addTab("HTTP Headers", new JScrollPane(txtResponseHeaders));

        rightPanel.add(responseTabs, BorderLayout.CENTER);
        splitPane.setRightComponent(rightPanel);

        panel.add(splitPane, BorderLayout.CENTER);
        return panel;
    }

    private JButton createPresetBtn(String title, String method, String path, String body) {
        JButton btn = new JButton(title);
        btn.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.addActionListener(e -> {
            cmbMethod.setSelectedItem(method);
            txtPath.setText(path);
            txtRequestBody.setText(body);
        });
        return btn;
    }

    private JPanel createChatPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Thanh cấu hình Chat
        JPanel topChatBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        JLabel lblSender = new JLabel("Tên hiển thị của bạn:");
        lblSender.setFont(new Font("Segoe UI", Font.BOLD, 12));
        topChatBar.add(lblSender);

        txtChatSender = new JTextField("Laptop-2", 10);
        txtChatSender.setFont(new Font("Segoe UI", Font.BOLD, 12));
        topChatBar.add(txtChatSender);

        chkAutoRefresh = new JCheckBox("Tự động nhận tin nhắn mới (mỗi 2s)", true);
        chkAutoRefresh.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        topChatBar.add(chkAutoRefresh);

        ClientButton btnRefreshChat = new ClientButton("Làm Mới Tin Nhắn", new Color(30, 64, 175), new Color(37, 99, 235), Color.WHITE);
        btnRefreshChat.setPreferredSize(new Dimension(140, 28));
        btnRefreshChat.addActionListener(e -> loadChatMessages());
        topChatBar.add(btnRefreshChat);

        panel.add(topChatBar, BorderLayout.NORTH);

        // Khung hiển thị nội dung chat
        txtChatArea = new JTextArea();
        txtChatArea.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        txtChatArea.setEditable(false);
        txtChatArea.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(new JScrollPane(txtChatArea), BorderLayout.CENTER);

        // Hàng gửi tin nhắn
        JPanel sendChatRow = new JPanel(new BorderLayout(8, 0));
        txtChatMessage = new JTextField();
        txtChatMessage.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        txtChatMessage.addActionListener(e -> sendChatMessage());
        sendChatRow.add(txtChatMessage, BorderLayout.CENTER);

        ClientButton btnSendChat = new ClientButton("Gửi Tin Nhắn", new Color(21, 128, 61), new Color(22, 163, 74), Color.WHITE);
        btnSendChat.setPreferredSize(new Dimension(120, 32));
        btnSendChat.addActionListener(e -> sendChatMessage());
        sendChatRow.add(btnSendChat, BorderLayout.EAST);

        panel.add(sendChatRow, BorderLayout.SOUTH);

        // Timer tự động polling chat
        chatTimer = new javax.swing.Timer(2000, e -> {
            if (chkAutoRefresh.isSelected()) {
                loadChatMessages();
            }
        });
        chatTimer.start();

        return panel;
    }

    private JPanel createAutoTestPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 4));
        ClientButton btnRunAll = new ClientButton("CHẠY TOÀN BỘ KIỂM THỬ (RUN ALL)", new Color(21, 128, 61), new Color(22, 163, 74), Color.WHITE);
        btnRunAll.setPreferredSize(new Dimension(240, 32));
        btnRunAll.addActionListener(e -> runAutomatedTests());
        topBar.add(btnRunAll);

        lblTestSummary = new JLabel("Chưa chạy bài kiểm thử.");
        lblTestSummary.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblTestSummary.setForeground(new Color(100, 116, 139));
        topBar.add(lblTestSummary);

        panel.add(topBar, BorderLayout.NORTH);

        String[] cols = { "STT", "Method", "URL / Path", "Mục Đích Kiểm Thử", "Status Mong Đợi", "Status Nhận Được", "Độ Trễ (ms)", "Kết Quả" };
        testTableModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        testTable = new JTable(testTableModel);
        testTable.setRowHeight(26);
        testTable.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        testTable.getColumnModel().getColumn(0).setPreferredWidth(40);
        testTable.getColumnModel().getColumn(1).setPreferredWidth(70);
        testTable.getColumnModel().getColumn(2).setPreferredWidth(180);
        testTable.getColumnModel().getColumn(3).setPreferredWidth(260);
        testTable.getColumnModel().getColumn(4).setPreferredWidth(120);
        testTable.getColumnModel().getColumn(5).setPreferredWidth(120);
        testTable.getColumnModel().getColumn(6).setPreferredWidth(90);
        testTable.getColumnModel().getColumn(7).setPreferredWidth(100);

        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(JLabel.CENTER);
        testTable.getColumnModel().getColumn(0).setCellRenderer(center);
        testTable.getColumnModel().getColumn(1).setCellRenderer(center);
        testTable.getColumnModel().getColumn(4).setCellRenderer(center);
        testTable.getColumnModel().getColumn(5).setCellRenderer(center);
        testTable.getColumnModel().getColumn(6).setCellRenderer(center);
        testTable.getColumnModel().getColumn(7).setCellRenderer(center);

        panel.add(new JScrollPane(testTable), BorderLayout.CENTER);
        return panel;
    }

    private void checkConnection() {
        String host = txtHost.getText().trim();
        int port = (int) portSpinner.getValue();

        new Thread(() -> {
            long start = System.currentTimeMillis();
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(host, port), 3000);
                long latency = System.currentTimeMillis() - start;
                SwingUtilities.invokeLater(() -> {
                    connStatusBadge.setBackground(new Color(220, 252, 231));
                    connStatusBadge.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(new Color(74, 222, 128), 1, true),
                            BorderFactory.createEmptyBorder(2, 6, 2, 6)));
                    lblConnStatus.setText(String.format("● ĐÃ KẾT NỐI: %s:%d (%d ms)", host, port, latency));
                    lblConnStatus.setForeground(new Color(21, 128, 61));
                });
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    connStatusBadge.setBackground(new Color(254, 226, 226));
                    connStatusBadge.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(new Color(248, 113, 113), 1, true),
                            BorderFactory.createEmptyBorder(2, 6, 2, 6)));
                    lblConnStatus.setText("● THẤT BẠI: " + e.getMessage());
                    lblConnStatus.setForeground(new Color(185, 28, 28));
                });
            }
        }).start();
    }

    private void executeSendRequest() {
        String host = txtHost.getText().trim();
        int port = (int) portSpinner.getValue();
        String method = (String) cmbMethod.getSelectedItem();
        String rawPath = txtPath.getText().trim();
        final String path = rawPath.startsWith("/") ? rawPath : "/" + rawPath;
        String body = txtRequestBody.getText();

        new Thread(() -> {
            HttpClientApp client = new HttpClientApp(host, port);
            HttpClientApp.ResponseResult res = client.sendRequest(method, path, "application/json; charset=UTF-8", body);

            SwingUtilities.invokeLater(() -> {
                lblResponseTime.setText("Thời gian: " + res.durationMs + " ms");
                if (res.statusCode >= 200 && res.statusCode < 300) {
                    lblResponseStatus.setText("Status: " + res.statusLine);
                    lblResponseStatus.setForeground(new Color(21, 128, 61));
                } else if (res.statusCode >= 400 && res.statusCode < 500) {
                    lblResponseStatus.setText("Status: " + res.statusLine);
                    lblResponseStatus.setForeground(new Color(217, 119, 6));
                } else {
                    lblResponseStatus.setText("Status: " + res.statusLine);
                    lblResponseStatus.setForeground(new Color(185, 28, 28));
                }

                txtResponseHeaders.setText(res.headers.toString());
                txtResponseBody.setText(res.body.toString());
            });
        }).start();
    }

    private void sendChatMessage() {
        String msg = txtChatMessage.getText().trim();
        if (msg.isEmpty()) return;

        String sender = txtChatSender.getText().trim();
        if (sender.isEmpty()) sender = "Khách";

        String host = txtHost.getText().trim();
        int port = (int) portSpinner.getValue();

        String payload = String.format("{\"sender\":\"%s\",\"receiver\":\"Mọi người\",\"content\":\"%s\"}",
                escapeJson(sender), escapeJson(msg));

        txtChatMessage.setText("");

        new Thread(() -> {
            HttpClientApp client = new HttpClientApp(host, port);
            client.sendRequest("POST", "/api/messages", "application/json; charset=UTF-8", payload);
            loadChatMessages();
        }).start();
    }

    private void loadChatMessages() {
        String host = txtHost.getText().trim();
        int port = (int) portSpinner.getValue();

        new Thread(() -> {
            HttpClientApp client = new HttpClientApp(host, port);
            HttpClientApp.ResponseResult res = client.sendRequest("GET", "/api/messages", null, null);
            if (res.isSuccess && res.body.length() > 0) {
                String body = res.body.toString();
                // Phân tích hiển thị tin nhắn thân thiện
                StringBuilder sb = new StringBuilder();
                String[] msgs = body.split("\\},\\{");
                for (String m : msgs) {
                    String sender = extractField(m, "sender");
                    String content = extractField(m, "content");
                    String time = extractField(m, "timestamp");
                    if (!sender.isEmpty() && !content.isEmpty()) {
                        sb.append(String.format("[%s] %s: %s%n", time, sender, content));
                    }
                }
                SwingUtilities.invokeLater(() -> {
                    if (sb.length() > 0) {
                        txtChatArea.setText(sb.toString());
                        txtChatArea.setCaretPosition(txtChatArea.getDocument().getLength());
                    }
                });
            }
        }).start();
    }

    private void runAutomatedTests() {
        String host = txtHost.getText().trim();
        int port = (int) portSpinner.getValue();

        testTableModel.setRowCount(0);
        lblTestSummary.setText("Đang thực hiện kiểm thử tự động...");

        new Thread(() -> {
            HttpClientApp client = new HttpClientApp(host, port);
            String[][] tests = {
                { "GET", "/", "Kiểm thử tài nguyên trang chủ HTML", "200" },
                { "GET", "/about.html", "Kiểm thử trang giới thiệu", "200" },
                { "GET", "/api/time", "Kiểm thử API thời gian máy chủ (JSON)", "200" },
                { "GET", "/api/info", "Kiểm thử API thông tin Server & CSDL (JSON)", "200" },
                { "GET", "/api/contacts", "Kiểm thử đọc dữ liệu CSDL", "200" },
                { "POST", "/api/contact", "Kiểm thử gửi liên hệ lưu CSDL", "201" },
                { "GET", "/not-found", "Kiểm thử mã lỗi 404 Not Found", "404" },
                { "HEAD", "/", "Kiểm thử phương thức HEAD", "200" },
                { "PUT", "/", "Kiểm thử mã lỗi 405 Method Not Allowed", "405" }
            };

            int passed = 0;
            for (int i = 0; i < tests.length; i++) {
                String m = tests[i][0];
                String p = tests[i][1];
                String desc = tests[i][2];
                int expected = Integer.parseInt(tests[i][3]);

                String body = "POST".equalsIgnoreCase(m) ? "{\"name\":\"AutoTester\",\"email\":\"test@test.com\",\"phone\":\"0123\",\"subject\":\"Auto\",\"message\":\"Auto Test\"}" : null;
                HttpClientApp.ResponseResult res = client.sendRequest(m, p, "application/json", body);

                boolean ok = (res.statusCode == expected) || ("POST".equalsIgnoreCase(m) && (res.statusCode == 200 || res.statusCode == 201));
                if (ok) passed++;

                final int stt = i + 1;
                final boolean pass = ok;
                SwingUtilities.invokeLater(() -> {
                    testTableModel.addRow(new Object[] {
                        stt, m, p, desc, expected, res.statusCode, res.durationMs + " ms", pass ? "✓ PASSED" : "✗ FAILED"
                    });
                });

                try { Thread.sleep(150); } catch (Exception ignored) {}
            }

            final int finalPassed = passed;
            SwingUtilities.invokeLater(() -> {
                lblTestSummary.setText(String.format("Kết quả: %d/%d ca kiểm thử thành công (%.1f%%)",
                        finalPassed, tests.length, (finalPassed * 100.0 / tests.length)));
                lblTestSummary.setForeground(finalPassed == tests.length ? new Color(21, 128, 61) : new Color(185, 28, 28));
            });
        }).start();
    }

    private static String extractField(String json, String field) {
        String pattern = "\"" + field + "\"\\s*:\\s*\"([^\"]*)\"";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(pattern).matcher(json);
        if (m.find()) return m.group(1);
        return "";
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public static class ClientButton extends JButton {
        private final Color normalBg;
        private final Color hoverBg;
        private final Color normalFg;
        private boolean isHover = false;
        private boolean isPress = false;

        public ClientButton(String text, Color bg, Color hover, Color fg) {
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

            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseEntered(java.awt.event.MouseEvent e) {
                    if (isEnabled()) { isHover = true; repaint(); }
                }
                @Override
                public void mouseExited(java.awt.event.MouseEvent e) {
                    isHover = false; repaint();
                }
                @Override
                public void mousePressed(java.awt.event.MouseEvent e) {
                    if (isEnabled()) { isPress = true; repaint(); }
                }
                @Override
                public void mouseReleased(java.awt.event.MouseEvent e) {
                    isPress = false; repaint();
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
                if (isPress) g2.setColor(hoverBg.darker());
                else if (isHover) g2.setColor(hoverBg);
                else g2.setColor(normalBg);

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
        } catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> {
            HttpClientGui gui = new HttpClientGui();
            gui.setVisible(true);
        });
    }
}
