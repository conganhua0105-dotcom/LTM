package server;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Trình Quản Lý Đồng Bộ 2 Server Ngang Hàng (Peer-to-Peer 2-Way Replication)
 * Cho phép 2 Laptop / 2 Server kết nối và đồng bộ dữ liệu CSDL thời gian thực:
 * - Đồng bộ giao dịch chuyển tiền (Banking Transaction Replication)
 * - Đồng bộ danh bạ liên hệ (Contacts Replication)
 * - Đồng bộ phòng chat mạng (Chat Replication)
 */
public class PeerSyncManager {
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static volatile PeerSyncManager instance;

    private String peerHost = "";
    private int peerPort = 8080;
    private volatile boolean syncEnabled = false;
    private volatile String lastSyncStatus = "Chưa kết nối máy đối tác";
    private volatile String lastSyncTime = "";
    private volatile boolean isPeerOnline = false;

    private final ExecutorService syncExecutor = Executors.newFixedThreadPool(4);

    private PeerSyncManager() {}

    public static PeerSyncManager getInstance() {
        if (instance == null) {
            synchronized (PeerSyncManager.class) {
                if (instance == null) {
                    instance = new PeerSyncManager();
                }
            }
        }
        return instance;
    }

    public synchronized void setPeerConfig(String host, int port, boolean enabled) {
        this.peerHost = (host != null) ? host.trim() : "";
        this.peerPort = (port > 0) ? port : 8080;
        this.syncEnabled = enabled;
        if (enabled && !this.peerHost.isEmpty()) {
            checkPeerOnlineAsync();
        } else {
            this.isPeerOnline = false;
            this.lastSyncStatus = "Chế độ đồng bộ đang tắt";
        }
    }

    public String getPeerHost() {
        return peerHost;
    }

    public int getPeerPort() {
        return peerPort;
    }

    public boolean isSyncEnabled() {
        return syncEnabled && !peerHost.isEmpty();
    }

    public boolean isPeerOnline() {
        return isPeerOnline;
    }

    public String getLastSyncStatus() {
        return lastSyncStatus;
    }

    public String getLastSyncTime() {
        return lastSyncTime;
    }

    /**
     * Kiểm tra xem Server đối tác có đang hoạt động hay không (Ping TCP)
     */
    public boolean checkPeerOnline() {
        if (peerHost == null || peerHost.isEmpty()) {
            isPeerOnline = false;
            lastSyncStatus = "Chưa nhập IP máy đối tác (Peer IP)";
            return false;
        }
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(peerHost, peerPort), 2500);
            isPeerOnline = true;
            lastSyncStatus = "Đã kết nối thông suốt với Server đối tác: " + peerHost + ":" + peerPort;
            lastSyncTime = LocalDateTime.now().format(TIME_FORMATTER);
            return true;
        } catch (Exception e) {
            isPeerOnline = false;
            lastSyncStatus = "Không thể kết nối tới Server đối tác: " + e.getMessage();
            return false;
        }
    }

    public void checkPeerOnlineAsync() {
        syncExecutor.submit(this::checkPeerOnline);
    }

    /**
     * Đồng bộ giao dịch chuyển tiền sang Server đối tác (P2P Banking Replication)
     */
    public void syncTransferAsync(DatabaseManager.TransactionEntry tx) {
        if (!isSyncEnabled()) return;
        syncExecutor.submit(() -> {
            try {
                String targetUrl = "http://" + peerHost + ":" + peerPort + "/api/sync-transfer";
                String payload = tx.toJson();
                String res = sendHttpPost(targetUrl, payload);
                lastSyncStatus = "Đồng bộ giao dịch " + tx.txCode + " sang " + peerHost + " thành công!";
                lastSyncTime = LocalDateTime.now().format(TIME_FORMATTER);
                System.out.println("[PEER-SYNC] >>> " + lastSyncStatus);
            } catch (Exception e) {
                lastSyncStatus = "Lỗi đồng bộ giao dịch sang " + peerHost + ": " + e.getMessage();
                System.err.println("[PEER-SYNC] [ERROR] " + lastSyncStatus);
            }
        });
    }

    /**
     * Đồng bộ liên hệ mới sang Server đối tác
     */
    public void syncContactAsync(DatabaseManager.ContactEntry contact) {
        if (!isSyncEnabled()) return;
        syncExecutor.submit(() -> {
            try {
                String targetUrl = "http://" + peerHost + ":" + peerPort + "/api/sync-contact";
                String payload = contact.toJson();
                sendHttpPost(targetUrl, payload);
                lastSyncStatus = "Đồng bộ liên hệ '" + contact.name + "' sang " + peerHost + " thành công!";
                lastSyncTime = LocalDateTime.now().format(TIME_FORMATTER);
                System.out.println("[PEER-SYNC] >>> " + lastSyncStatus);
            } catch (Exception e) {
                lastSyncStatus = "Lỗi đồng bộ liên hệ sang " + peerHost + ": " + e.getMessage();
                System.err.println("[PEER-SYNC] [ERROR] " + lastSyncStatus);
            }
        });
    }

    /**
     * Đồng bộ tin nhắn chat sang Server đối tác
     */
    public void syncChatAsync(DatabaseManager.ChatMessage msg) {
        if (!isSyncEnabled()) return;
        syncExecutor.submit(() -> {
            try {
                String targetUrl = "http://" + peerHost + ":" + peerPort + "/api/sync-chat";
                String payload = msg.toJson();
                sendHttpPost(targetUrl, payload);
                lastSyncStatus = "Đồng bộ tin nhắn của '" + msg.sender + "' sang " + peerHost + " thành công!";
                lastSyncTime = LocalDateTime.now().format(TIME_FORMATTER);
                System.out.println("[PEER-SYNC] >>> " + lastSyncStatus);
            } catch (Exception e) {
                lastSyncStatus = "Lỗi đồng bộ chat sang " + peerHost + ": " + e.getMessage();
                System.err.println("[PEER-SYNC] [ERROR] " + lastSyncStatus);
            }
        });
    }

    private String sendHttpPost(String urlString, String jsonBody) throws Exception {
        URL url = new URL(urlString);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        conn.setRequestProperty("User-Agent", "PeerSyncClient/1.0");
        conn.setConnectTimeout(3000);
        conn.setReadTimeout(3000);
        conn.setDoOutput(true);

        byte[] input = jsonBody.getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(input, 0, input.length);
        }

        int code = conn.getResponseCode();
        StringBuilder response = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream(),
                StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                response.append(line);
            }
        }
        if (code < 200 || code >= 300) {
            throw new RuntimeException("HTTP " + code + ": " + response.toString());
        }
        return response.toString();
    }

    public String getStatusJson() {
        return String.format(
            "{\n" +
            "  \"peerHost\": \"%s\",\n" +
            "  \"peerPort\": %d,\n" +
            "  \"syncEnabled\": %b,\n" +
            "  \"isPeerOnline\": %b,\n" +
            "  \"lastSyncStatus\": \"%s\",\n" +
            "  \"lastSyncTime\": \"%s\"\n" +
            "}",
            DatabaseManager.escapeJson(peerHost),
            peerPort,
            syncEnabled,
            isPeerOnline,
            DatabaseManager.escapeJson(lastSyncStatus),
            DatabaseManager.escapeJson(lastSyncTime)
        );
    }
}
