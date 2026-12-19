package server;

import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Lớp khởi chạy Web Server chính sử dụng ServerSocket đa luồng (ThreadPool)
 * Hỗ trợ cấu hình địa chỉ IP (Bind Address) và Port, tự động phát hiện IP mạng LAN/máy ảo.
 */
public class HttpServer {
    private static final String DEFAULT_HOST = "0.0.0.0";
    private static final int DEFAULT_PORT = 8080;
    private static final String DEFAULT_WEB_ROOT = "www";
    private static final int THREAD_POOL_SIZE = 50;
    public static long SERVER_START_TIME = System.currentTimeMillis();

    private String host;
    private int port;
    private final File webRoot;
    private ServerSocket serverSocket;
    private ExecutorService threadPool;
    private volatile boolean isRunning = false;
    private ServerLogListener logListener;

    public HttpServer(String host, int port, String webRootPath, ServerLogListener logListener) {
        this.host = (host != null && !host.trim().isEmpty()) ? host.trim() : DEFAULT_HOST;
        this.port = port;
        this.webRoot = new File(webRootPath);
        this.logListener = logListener;

        if (!this.webRoot.exists()) {
            boolean created = this.webRoot.mkdirs();
            if (created) {
                System.out.println("Thư mục Web Root chưa tồn tại, đã tự động tạo: " + this.webRoot.getAbsolutePath());
            }
        }
        File uploadDir = new File(this.webRoot, "uploads");
        if (!uploadDir.exists()) uploadDir.mkdirs();

        File dataDir = new File("data");
        if (!dataDir.exists()) dataDir.mkdirs();

        // Khởi tạo Database Engine
        DatabaseManager.getInstance();
    }

    public HttpServer(int port, String webRootPath, ServerLogListener logListener) {
        this(DEFAULT_HOST, port, webRootPath, logListener);
    }

    public HttpServer(int port, String webRootPath) {
        this(DEFAULT_HOST, port, webRootPath, null);
    }

    public void setLogListener(ServerLogListener listener) {
        this.logListener = listener;
    }

    public void setHost(String host) {
        this.host = (host != null && !host.trim().isEmpty()) ? host.trim() : DEFAULT_HOST;
    }

    public String getHost() {
        return host;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public int getPort() {
        return port;
    }

    public File getWebRoot() {
        return webRoot;
    }

    public boolean isRunning() {
        return isRunning;
    }

    /**
     * Lấy danh sách tất cả các địa chỉ IPv4 của các card mạng đang hoạt động trên máy
     */
    public static List<String> getAvailableIpAddresses() {
        List<String> ips = new ArrayList<>();
        ips.add("0.0.0.0"); // Lắng nghe mọi card mạng
        ips.add("127.0.0.1"); // Chỉ máy cục bộ
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (!iface.isUp() || iface.isLoopback()) continue;

                Enumeration<InetAddress> addresses = iface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    // Chỉ lấy IPv4 thông thường (không phải IPv6)
                    if (addr instanceof java.net.Inet4Address) {
                        String ipStr = addr.getHostAddress();
                        if (!ips.contains(ipStr)) {
                            ips.add(ipStr);
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return ips;
    }

    public void start() {
        if (isRunning) return;
        try {
            threadPool = Executors.newFixedThreadPool(THREAD_POOL_SIZE);
            serverSocket = new ServerSocket();
            serverSocket.setReuseAddress(true);
            
            InetAddress bindAddr = InetAddress.getByName(host);
            serverSocket.bind(new InetSocketAddress(bindAddr, port));
            isRunning = true;

            printBanner();

            // Đăng ký hook tắt server an toàn khi bấm Ctrl+C
            Runtime.getRuntime().addShutdownHook(new Thread(this::stop));

            while (isRunning) {
                try {
                    Socket clientSocket = serverSocket.accept();
                    threadPool.submit(new ClientHandler(clientSocket, webRoot, logListener));
                } catch (IOException e) {
                    if (!isRunning) {
                        break;
                    }
                    System.err.println("Lỗi khi tiếp nhận kết nối Client: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            System.err.println("Không thể khởi động Web Server trên " + host + ":" + port + ": " + e.getMessage());
            if (logListener != null) {
                logListener.onLog("", "ERROR", "SYSTEM", "Lỗi khởi động Server: " + e.getMessage());
            }
        } finally {
            stop();
        }
    }

    public void stop() {
        if (!isRunning) return;
        isRunning = false;
        System.out.println("\n[SYSTEM] Đang dừng Web Server...");

        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            System.err.println("Lỗi khi đóng ServerSocket: " + e.getMessage());
        }

        if (threadPool != null) {
            threadPool.shutdown();
            try {
                if (!threadPool.awaitTermination(3, TimeUnit.SECONDS)) {
                    threadPool.shutdownNow();
                }
            } catch (InterruptedException e) {
                threadPool.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        // Lưu toàn bộ dữ liệu CSDL ra đĩa
        try {
            DatabaseManager.getInstance().persistAll();
        } catch (Exception ignored) {}

        System.out.println("[SYSTEM] Web Server đã dừng hoàn toàn an toàn.");
    }

    private void printBanner() {
        System.out.println("======================================================================");
        System.out.println("   JAVA MULTI-THREADED HTTP WEB SERVER (CLIENT - SERVER MODEL)");
        System.out.println("======================================================================");
        System.out.printf("  * Trạng thái : Đang chạy (Listening)%n");
        System.out.printf("  * IP lắng nghe: %s%n", host.equals("0.0.0.0") ? "0.0.0.0 (Mọi card mạng)" : host);
        System.out.printf("  * Cổng (Port): %d%n", port);
        System.out.printf("  * Web Root   : %s%n", webRoot.getAbsolutePath());
        System.out.printf("  * Cơ sở dữ liệu: data/ (contacts, chat, users, logs)%n");
        System.out.printf("  * Luồng tối đa: %d worker threads%n", THREAD_POOL_SIZE);
        System.out.println("----------------------------------------------------------------------");
        System.out.println("  1. Truy cập trên máy này (Localhost):");
        System.out.printf("     -> Trang chủ : http://localhost:%d/%n", port);
        System.out.printf("     -> Phòng Chat: http://localhost:%d/chat.html%n", port);
        System.out.printf("     -> Đăng nhập : http://localhost:%d/login.html%n", port);
        System.out.printf("     -> Quản trị  : http://localhost:%d/admin.html%n", port);
        System.out.printf("     -> Quản lý tệp: http://localhost:%d/files.html%n", port);
        System.out.println("----------------------------------------------------------------------");
        System.out.println("  2. Truy cập từ Laptop khác hoặc Máy ảo cùng mạng LAN:");
        List<String> ips = getAvailableIpAddresses();
        boolean hasLanIp = false;
        for (String ip : ips) {
            if (!ip.equals("0.0.0.0") && !ip.equals("127.0.0.1")) {
                System.out.printf("     -> Trang chủ  : http://%s:%d/%n", ip, port);
                System.out.printf("     -> Phòng Chat : http://%s:%d/chat.html%n", ip, port);
                hasLanIp = true;
            }
        }
        if (!hasLanIp) {
            System.out.println("     (Chưa phát hiện IP mạng LAN, vui lòng kiểm tra kết nối mạng Wifi/Ethernet)");
        }
        System.out.println("----------------------------------------------------------------------");
        System.out.println("  3. Các Endpoint API dữ liệu (Database):");
        System.out.printf("     -> GET  /api/time     : Thời gian máy chủ%n");
        System.out.printf("     -> GET  /api/info     : Thông tin Server & DB%n");
        System.out.printf("     -> GET  /api/contacts : Danh sách liên hệ trong CSDL%n");
        System.out.printf("     -> POST /api/contact  : Lưu liên hệ mới vào CSDL%n");
        System.out.printf("     -> GET  /api/messages : Lấy tin nhắn chat giữa 2 máy%n");
        System.out.printf("     -> POST /api/messages : Gửi tin nhắn chat lưu CSDL%n");
        System.out.printf("     -> GET  /api/db-stats : Thống kê bảng CSDL%n");
        System.out.println("----------------------------------------------------------------------");
        System.out.println("  Nhấn Ctrl + C để dừng Web Server.");
        System.out.println("======================================================================\n");
    }

    public static void main(String[] args) {
        String host = DEFAULT_HOST;
        int port = DEFAULT_PORT;
        String webRoot = DEFAULT_WEB_ROOT;

        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                // Có thể đối số đầu là host
                host = args[0];
            }
        }

        if (args.length > 1) {
            try {
                port = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                webRoot = args[1];
            }
        }

        if (args.length > 2) {
            webRoot = args[2];
        }

        HttpServer server = new HttpServer(host, port, webRoot, null);
        server.start();
    }
}
