package client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * Chương trình HTTP Client kết nối TCP Socket thuần tới Web Server
 * Minh họa chi tiết mô hình Client - Server ở tầng Transport (TCP) & Application (HTTP)
 * Hỗ trợ kiểm thử đầy đủ các URL trong đề cương, kiểm tra kết nối mạng, và chat qua lại giữa 2 máy.
 */
public class HttpClientApp {
    private static final String DEFAULT_HOST = "localhost";
    private static final int DEFAULT_PORT = 8080;

    private String host;
    private int port;

    public HttpClientApp(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public void setHost(String host) {
        this.host = host;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }

    /**
     * Kiểm tra trạng thái kết nối TCP tới Server (Health Check)
     */
    public boolean testConnection() {
        System.out.println("\n------------------------------------------------------------");
        System.out.printf("[*] Đang kiểm tra kết nối TCP tới Web Server tại %s:%d ...%n", host, port);
        long start = System.currentTimeMillis();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 4000);
            long latency = System.currentTimeMillis() - start;
            System.out.printf("[OK] KẾT NỐI THÀNH CÔNG! Độ trễ phản hồi mạng: %d ms%n", latency);
            System.out.printf("     Địa chỉ Client cục bộ: %s%n", socket.getLocalSocketAddress());
            System.out.printf("     Địa chỉ Server đích  : %s%n", socket.getRemoteSocketAddress());
            System.out.println("------------------------------------------------------------");
            return true;
        } catch (IOException e) {
            System.err.printf("[ERROR] KHÔNG THỂ KẾT NỐI tới %s:%d!%n", host, port);
            System.err.printf("        Nguyên nhân: %s%n", e.getMessage());
            System.err.println("        Gợi ý kiểm tra:");
            System.err.println("        1. Web Server đã được bật chưa?");
            System.err.println("        2. Địa chỉ IP hoặc số Port có bị gõ sai không?");
            System.err.println("        3. Tường lửa (Firewall) trên máy chủ có đang chặn cổng không?");
            System.out.println("------------------------------------------------------------");
            return false;
        }
    }

    public static class ResponseResult {
        public int statusCode = -1;
        public String statusLine = "";
        public StringBuilder headers = new StringBuilder();
        public StringBuilder body = new StringBuilder();
        public long durationMs = 0;
        public boolean isSuccess = false;
    }

    /**
     * Gửi một HTTP Request thủ công qua TCP Socket thuần và trả về kết quả
     */
    public ResponseResult sendRequest(String method, String path, String contentType, String body) {
        ResponseResult result = new ResponseResult();
        System.out.println("\n------------------------------------------------------------");
        System.out.println(">>> ĐANG GỬI HTTP REQUEST TỚI: " + host + ":" + port + path);
        long startTime = System.currentTimeMillis();

        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 5000);
            socket.setSoTimeout(6000);

            OutputStream out = socket.getOutputStream();
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

            // 1. Tạo chuỗi HTTP Request chuẩn giao thức HTTP/1.1
            StringBuilder requestBuilder = new StringBuilder();
            requestBuilder.append(method.toUpperCase()).append(" ").append(path).append(" HTTP/1.1\r\n");
            requestBuilder.append("Host: ").append(host).append(":").append(port).append("\r\n");
            requestBuilder.append("User-Agent: CustomJavaSocketClient/2.0 (LTM-Client-Socket)\r\n");
            requestBuilder.append("Accept: */*\r\n");
            requestBuilder.append("Connection: close\r\n");

            byte[] bodyBytes = (body != null) ? body.getBytes(StandardCharsets.UTF_8) : new byte[0];
            if (bodyBytes.length > 0) {
                requestBuilder.append("Content-Type: ").append(contentType != null ? contentType : "application/json; charset=UTF-8")
                        .append("\r\n");
                requestBuilder.append("Content-Length: ").append(bodyBytes.length).append("\r\n");
            }
            requestBuilder.append("\r\n");

            // Ghi Header
            out.write(requestBuilder.toString().getBytes(StandardCharsets.UTF_8));
            // Ghi Body nếu có
            if (bodyBytes.length > 0) {
                out.write(bodyBytes);
            }
            out.flush();

            System.out.println(">>> [REQUEST ĐÃ GỬI TẦNG SOCKET]:");
            System.out.println(requestBuilder.toString().trim());
            if (bodyBytes.length > 0) {
                System.out.println("[Body Data: " + body + "]");
            }

            // 2. Nhận và đọc phản hồi từ Server
            System.out.println("\n<<< [PHẢN HỒI NHẬN ĐƯỢC TỪ SERVER]:");
            String line;
            boolean isBody = false;
            int headerCount = 0;

            while ((line = reader.readLine()) != null) {
                if (!isBody) {
                    if (line.isEmpty()) {
                        isBody = true;
                        System.out.println("--- [BẮT ĐẦU NỘI DUNG BODY] ---");
                    } else {
                        if (headerCount == 0) {
                            result.statusLine = line;
                            System.out.println("-> STATUS LINE: " + line);
                            // Bóc tách status code
                            String[] parts = line.split("\\s+");
                            if (parts.length >= 2) {
                                try {
                                    result.statusCode = Integer.parseInt(parts[1]);
                                } catch (Exception ignored) {}
                            }
                        } else {
                            result.headers.append(line).append("\n");
                            System.out.println("   " + line);
                        }
                        headerCount++;
                    }
                } else {
                    result.body.append(line).append("\n");
                }
            }

            if (result.body.length() > 0) {
                System.out.println(result.body.toString().trim());
            } else if (!"HEAD".equalsIgnoreCase(method)) {
                System.out.println("(Không có nội dung body hoặc body rỗng)");
            }

            result.durationMs = System.currentTimeMillis() - startTime;
            result.isSuccess = true;
            System.out.printf("<<< Hoàn tất nhận phản hồi trong %d ms (Status: %d)%n", result.durationMs, result.statusCode);
            System.out.println("------------------------------------------------------------");

        } catch (IOException e) {
            result.durationMs = System.currentTimeMillis() - startTime;
            System.err.println("Lỗi kết nối Socket tới Server: " + e.getMessage());
        }
        return result;
    }

    /**
     * Chạy toàn bộ Bộ Kiểm Thử Tự Động theo đề cương môn học
     */
    public void runFullTestSuite() {
        System.out.println("\n========================================================");
        System.out.println("   BỘ KIỂM THỬ TỰ ĐỘNG HỆ THỐNG MẠNG (AUTOMATED TEST SUITE)");
        System.out.printf("   Mục tiêu: %s:%d%n", host, port);
        System.out.println("========================================================");

        String[][] testCases = {
            { "GET", "/", "Kiểm thử tài nguyên trang chủ HTML (Root path)" },
            { "GET", "/about.html", "Kiểm thử trang giới thiệu kiến trúc mạng" },
            { "GET", "/api/time", "Kiểm thử API thời gian máy chủ (JSON)" },
            { "GET", "/api/info", "Kiểm thử API thông tin hệ thống & CSDL (JSON)" },
            { "GET", "/api/contacts", "Kiểm thử lấy danh sách dữ liệu CSDL" },
            { "POST", "/api/contact", "Kiểm thử gửi dữ liệu lưu vào CSDL (POST)" },
            { "GET", "/not-found-url-test", "Kiểm thử phản hồi lỗi 404 Not Found" },
            { "HEAD", "/", "Kiểm thử phương thức HEAD (Không nhận Body)" },
            { "PUT", "/", "Kiểm thử phương thức không hỗ trợ (405 Method Not Allowed)" }
        };

        int passed = 0;
        int failed = 0;

        for (int i = 0; i < testCases.length; i++) {
            String method = testCases[i][0];
            String path = testCases[i][1];
            String desc = testCases[i][2];

            System.out.printf("\n[TEST %d/%d] %s %s - %s%n", (i + 1), testCases.length, method, path, desc);

            String body = null;
            if ("POST".equalsIgnoreCase(method)) {
                body = "{\"name\":\"AutoTester\",\"email\":\"tester@hutech.edu.vn\",\"phone\":\"0988776655\",\"subject\":\"Auto Test\",\"message\":\"Thử nghiệm tự động lưu vào CSDL\"}";
            }

            ResponseResult res = sendRequest(method, path, "application/json", body);

            boolean isCasePass = false;
            if (path.contains("not-found")) {
                isCasePass = (res.statusCode == 404);
            } else if ("PUT".equalsIgnoreCase(method)) {
                isCasePass = (res.statusCode == 405);
            } else if ("POST".equalsIgnoreCase(method)) {
                isCasePass = (res.statusCode == 201 || res.statusCode == 200);
            } else {
                isCasePass = (res.statusCode == 200);
            }

            if (isCasePass) {
                System.out.printf("===> [PASSED] Test %d đạt yêu cầu (Status: %d, Thời gian: %d ms)%n", (i + 1), res.statusCode, res.durationMs);
                passed++;
            } else {
                System.out.printf("===> [FAILED] Test %d không đạt (Status nhận được: %d)%n", (i + 1), res.statusCode);
                failed++;
            }

            try {
                Thread.sleep(200);
            } catch (InterruptedException ignored) {}
        }

        System.out.println("\n========================================================");
        System.out.println("                 KẾT QUẢ TỔNG HỢP KIỂM THỬ");
        System.out.println("========================================================");
        System.out.printf("  * Tổng số ca kiểm thử : %d%n", testCases.length);
        System.out.printf("  * Thành công (PASSED) : %d%n", passed);
        System.out.printf("  * Thất bại   (FAILED) : %d%n", failed);
        System.out.printf("  * Tỷ lệ thành công    : %.1f%%%n", (passed * 100.0 / testCases.length));
        System.out.println("========================================================\n");
    }

    /**
     * Chế độ Chat thời gian thực trực tiếp trong Terminal giữa 2 máy / máy ảo
     */
    public void runTerminalChat(Scanner scanner) {
        System.out.println("\n========================================================");
        System.out.println("     PHÒNG CHAT TRỰC TIẾP QUA MẠNG (TERMINAL CHAT)");
        System.out.printf("     Đang kết nối tới Server: %s:%d%n", host, port);
        System.out.println("========================================================");
        System.out.print("Nhập Tên hiển thị của bạn (vd: Laptop-1, Laptop-2, May-Ao): ");
        String nickname = scanner.nextLine().trim();
        if (nickname.isEmpty()) nickname = "Khách-" + (int)(Math.random() * 900 + 100);

        System.out.println("\n[!] Đã vào phòng chat với tên: " + nickname);
        System.out.println("[!] Gõ nội dung tin nhắn rồi nhấn Enter để gửi.");
        System.out.println("[!] Gõ /refresh để xem các tin nhắn mới nhất từ máy khác.");
        System.out.println("[!] Gõ /exit để thoát phòng chat.");
        System.out.println("--------------------------------------------------------");

        // Lấy và hiển thị các tin nhắn gần nhất
        sendRequest("GET", "/api/messages", null, null);

        while (true) {
            System.out.printf("%n[%s] > ", nickname);
            String input = scanner.nextLine().trim();

            if ("/exit".equalsIgnoreCase(input)) {
                System.out.println("Đã rời phòng chat.");
                break;
            }

            if ("/refresh".equalsIgnoreCase(input) || input.isEmpty()) {
                sendRequest("GET", "/api/messages", null, null);
                continue;
            }

            // Gửi tin nhắn lên Server lưu vào Database
            String jsonPayload = String.format(
                "{\"sender\":\"%s\",\"receiver\":\"Mọi người\",\"content\":\"%s\"}",
                escapeJson(nickname), escapeJson(input)
            );
            sendRequest("POST", "/api/messages", "application/json; charset=UTF-8", jsonPayload);
        }
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public void runInteractiveMenu() {
        try (Scanner scanner = new Scanner(System.in)) {
            while (true) {
                System.out.println("\n========================================================");
                System.out.println("   HTTP CLIENT (SỬ DỤNG TCP SOCKET THUẦN)");
                System.out.printf("   Máy chủ mục tiêu: %s:%d%n", host, port);
                System.out.println("========================================================");
                System.out.println("  [KIỂM THỬ KẾT NỐI & TÀI NGUYÊN WEB THEO ĐỀ CƯƠNG]");
                System.out.println("  1. Kiểm tra kết nối TCP (Ping / Health Check)");
                System.out.println("  2. GET  /            (Lấy Trang chủ index.html)");
                System.out.println("  3. GET  /about.html  (Lấy Trang giới thiệu kiến trúc)");
                System.out.println("  4. GET  /api/time    (Lấy dữ liệu JSON thời gian Server)");
                System.out.println("  5. GET  /api/info    (Lấy thông tin Server & Cơ sở dữ liệu)");
                System.out.println("  6. GET  /api/contacts(Xem danh sách liên hệ đã lưu CSDL)");
                System.out.println("  7. POST /api/contact (Nhập Form gửi liên hệ lưu vào CSDL)");
                System.out.println("  8. GET  /not-found   (Kiểm thử mã lỗi 404 Not Found)");
                System.out.println("  9. HEAD /            (Chỉ lấy HTTP Headers của trang chủ)");
                System.out.println("--------------------------------------------------------");
                System.out.println("  [CHỨC NĂNG NÂNG CAO CHO 2 MÁY / MÁY ẢO]");
                System.out.println("  10. CHAT QUA LẠI GIỮA 2 MÁY (Phòng Chat trực tuyến)");
                System.out.println("  11. CHẠY TOÀN BỘ KIỂM THỬ TỰ ĐỘNG (Auto-Test Suite)");
                System.out.println("  12. Tùy chỉnh (Nhập Method, Path và Body theo ý bạn)");
                System.out.println("  13. Đổi địa chỉ IP hoặc Port của Server đích");
                System.out.println("  0.  Thoát chương trình");
                System.out.println("========================================================");
                System.out.print("Vui lòng chọn (0-13): ");

                String choice = scanner.nextLine().trim();
                switch (choice) {
                    case "1":
                        testConnection();
                        break;
                    case "2":
                        sendRequest("GET", "/", null, null);
                        break;
                    case "3":
                        sendRequest("GET", "/about.html", null, null);
                        break;
                    case "4":
                        sendRequest("GET", "/api/time", null, null);
                        break;
                    case "5":
                        sendRequest("GET", "/api/info", null, null);
                        break;
                    case "6":
                        sendRequest("GET", "/api/contacts", null, null);
                        break;
                    case "7":
                        System.out.print("Nhập Họ tên của bạn: ");
                        String name = scanner.nextLine().trim();
                        System.out.print("Nhập Email: ");
                        String email = scanner.nextLine().trim();
                        System.out.print("Nhập Số điện thoại: ");
                        String phone = scanner.nextLine().trim();
                        System.out.print("Nhập Tiêu đề: ");
                        String subject = scanner.nextLine().trim();
                        System.out.print("Nhập Lời nhắn: ");
                        String msg = scanner.nextLine().trim();

                        String json = String.format(
                            "{\"name\":\"%s\",\"email\":\"%s\",\"phone\":\"%s\",\"subject\":\"%s\",\"message\":\"%s\"}",
                            escapeJson(name), escapeJson(email), escapeJson(phone), escapeJson(subject), escapeJson(msg)
                        );
                        sendRequest("POST", "/api/contact", "application/json; charset=UTF-8", json);
                        break;
                    case "8":
                        sendRequest("GET", "/not-found-page-test", null, null);
                        break;
                    case "9":
                        sendRequest("HEAD", "/", null, null);
                        break;
                    case "10":
                        runTerminalChat(scanner);
                        break;
                    case "11":
                        runFullTestSuite();
                        break;
                    case "12":
                        System.out.print("Nhập Method (GET/POST/HEAD/DELETE): ");
                        String customMethod = scanner.nextLine().trim().toUpperCase();
                        System.out.print("Nhập Đường dẫn Path (vd: /css/style.css): ");
                        String customPath = scanner.nextLine().trim();
                        if (!customPath.startsWith("/"))
                            customPath = "/" + customPath;

                        String customBody = null;
                        String customType = null;
                        if ("POST".equalsIgnoreCase(customMethod)) {
                            System.out.print("Nhập Content-Type (mặc định application/json): ");
                            customType = scanner.nextLine().trim();
                            if (customType.isEmpty())
                                customType = "application/json; charset=UTF-8";
                            System.out.print("Nhập nội dung Body: ");
                            customBody = scanner.nextLine().trim();
                        }
                        sendRequest(customMethod, customPath, customType, customBody);
                        break;
                    case "13":
                        System.out.printf("Địa chỉ IP Server hiện tại: %s. Nhập IP mới (Enter để giữ nguyên): ", host);
                        String newHost = scanner.nextLine().trim();
                        if (!newHost.isEmpty()) host = newHost;

                        System.out.printf("Cổng Port hiện tại: %d. Nhập Port mới (Enter để giữ nguyên): ", port);
                        String portStr = scanner.nextLine().trim();
                        if (!portStr.isEmpty()) {
                            try {
                                port = Integer.parseInt(portStr);
                            } catch (NumberFormatException e) {
                                System.out.println("Port không hợp lệ, giữ nguyên port cũ.");
                            }
                        }
                        System.out.printf("--> Đã cập nhật mục tiêu kết nối: %s:%d%n", host, port);
                        break;
                    case "0":
                        System.out.println("Tạm biệt! Đã đóng HTTP Client.");
                        return;
                    default:
                        System.out.println("Lựa chọn không hợp lệ, vui lòng chọn lại từ 0 đến 13!");
                }

                System.out.print("\nNhấn Enter để tiếp tục...");
                scanner.nextLine();
            }
        }
    }

    public static void main(String[] args) {
        String host = DEFAULT_HOST;
        int port = DEFAULT_PORT;

        if (args.length >= 1) {
            host = args[0];
        }
        if (args.length >= 2) {
            try {
                port = Integer.parseInt(args[1]);
            } catch (NumberFormatException ignored) {
            }
        }

        HttpClientApp client = new HttpClientApp(host, port);

        // Nếu có tham số dòng lệnh thứ 3 thì chạy dạng 1 lệnh (non-interactive)
        if (args.length >= 3) {
            String method = args[2];
            String path = (args.length >= 4) ? args[3] : "/";
            String body = (args.length >= 5) ? args[4] : null;
            String contentType = body != null ? "application/json" : null;
            client.sendRequest(method, path, contentType, body);
        } else {
            client.runInteractiveMenu();
        }
    }
}
