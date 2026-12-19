package server;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Worker xử lý từng kết nối HTTP Client trên một luồng riêng biệt
 * Tích hợp hệ thống Cơ sở dữ liệu DatabaseManager và toàn bộ API chuẩn.
 */
public class ClientHandler implements Runnable {
    private static final DateTimeFormatter LOG_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Socket clientSocket;
    private final File webRoot;
    private final ServerLogListener logListener;

    public ClientHandler(Socket socket, File webRoot, ServerLogListener logListener) {
        this.clientSocket = socket;
        this.webRoot = webRoot;
        this.logListener = logListener;
    }

    public ClientHandler(Socket socket, File webRoot) {
        this(socket, webRoot, null);
    }

    @Override
    public void run() {
        String clientAddress = clientSocket.getRemoteSocketAddress().toString().replace("/", "");
        long startTime = System.currentTimeMillis();
        HttpRequest request = null;
        HttpResponse response = null;

        try {
            clientSocket.setSoTimeout(10000);

            InputStream in = clientSocket.getInputStream();
            OutputStream out = clientSocket.getOutputStream();

            // 1. Phân tích HTTP Request
            request = HttpRequest.parse(in);
            if (request == null) {
                return;
            }

            log("REQUEST", clientAddress, request.getMethod() + " " + request.getPath() +
                    (request.getContentLength() > 0 ? " [Body: " + request.getContentLength() + " bytes]" : ""));

            // 2. Xử lý logic và tạo HTTP Response
            response = processRequest(request, clientAddress);

            // 3. Gửi Response về Client (nếu là HEAD request thì không gửi body)
            boolean sendBody = !"HEAD".equalsIgnoreCase(request.getMethod());
            response.send(out, sendBody);

            long duration = System.currentTimeMillis() - startTime;
            log("RESPONSE", clientAddress, response.getStatus().toString() +
                    " (" + response.getBodyLength() + " bytes, " + duration + " ms)");

            // Ghi nhận nhật ký vào Cơ sở Dữ liệu
            try {
                DatabaseManager.getInstance().addAccessLog(
                    clientAddress,
                    request.getMethod(),
                    request.getPath(),
                    response.getStatus().getCode(),
                    duration
                );
            } catch (Exception ignored) {}

            if (logListener != null) {
                logListener.onRequestCompleted(clientAddress, request.getMethod(), request.getPath(),
                        response.getStatus().getCode(), duration, response.getBodyLength());
            }

        } catch (SocketTimeoutException e) {
            log("TIMEOUT", clientAddress, "Kết nối bị quá thời gian chờ (10s)");
        } catch (IllegalArgumentException e) {
            log("WARN", clientAddress, "Bad Request: " + e.getMessage());
            try {
                HttpResponse.badRequest(e.getMessage()).send(clientSocket.getOutputStream(), true);
            } catch (IOException ignored) {
            }
        } catch (Exception e) {
            log("ERROR", clientAddress, "Lỗi xử lý request: " + e.getMessage());
            try {
                HttpResponse.internalServerError("Đã xảy ra lỗi nội bộ máy chủ: " + e.getMessage())
                        .send(clientSocket.getOutputStream(), true);
            } catch (IOException ignored) {
            }
        } finally {
            try {
                clientSocket.close();
            } catch (IOException e) {
                log("ERROR", clientAddress, "Không thể đóng socket: " + e.getMessage());
            }
        }
    }

    /**
     * Định tuyến các phương thức HTTP
     */
    private HttpResponse processRequest(HttpRequest request, String clientAddress) throws IOException {
        String method = request.getMethod();

        switch (method) {
            case "GET":
            case "HEAD":
                return handleGetOrHead(request, clientAddress);
            case "POST":
                return handlePost(request, clientAddress);
            case "PUT":
                return handlePut(request, clientAddress);
            case "DELETE":
                return handleDelete(request, clientAddress);
            default:
                return HttpResponse.methodNotAllowed("Phương thức HTTP " + method + " chưa được hỗ trợ.");
        }
    }

    /**
     * Xử lý GET và HEAD
     */
    private HttpResponse handleGetOrHead(HttpRequest request, String clientAddress) throws IOException {
        String path = request.getPath();

        // 1. Dynamic API: Thời gian máy chủ (/api/time)
        if ("/api/time".equals(path)) {
            String json = "{\n  \"status\": \"success\",\n  \"serverTime\": \"" +
                    LocalDateTime.now().format(LOG_TIME_FORMATTER) + "\",\n  \"timezone\": \"Asia/Ho_Chi_Minh\"\n}";
            return HttpResponse.ok(json, "application/json; charset=UTF-8");
        }

        // 2. Dynamic API: Thông tin máy chủ (/api/info)
        if ("/api/info".equals(path)) {
            DatabaseManager db = DatabaseManager.getInstance();
            boolean isMySql = MySqlManager.getInstance().isConnected();
            String json = "{\n" +
                    "  \"status\": \"success\",\n" +
                    "  \"serverName\": \"Java Multi-threaded HTTP Server\",\n" +
                    "  \"protocol\": \"HTTP/1.1\",\n" +
                    "  \"architecture\": \"Client - Server Model (Socket & ThreadPool)\",\n" +
                    "  \"author\": \"Nguyen Huu An / LTM Project\",\n" +
                    "  \"activeThreads\": " + Thread.activeCount() + ",\n" +
                    "  \"activeSessions\": " + SessionManager.getInstance().getActiveSessionCount() + ",\n" +
                    "  \"isMySql\": " + isMySql + ",\n" +
                    "  \"dbEngine\": \"" + (isMySql ? "MySQL (XAMPP - ltm_db)" : "Chế độ dự phòng (JSON Files)") + "\",\n" +
                    "  \"database\": {\n" +
                    "    \"contactsCount\": " + db.getContactCount() + ",\n" +
                    "    \"messagesCount\": " + db.getMessageCount() + ",\n" +
                    "    \"usersCount\": " + db.getUserCount() + ",\n" +
                    "    \"logsCount\": " + db.getLogCount() + "\n" +
                    "  }\n" +
                    "}";
            return HttpResponse.ok(json, "application/json; charset=UTF-8");
        }

        // 3. API: Lấy danh sách liên hệ từ Database (/api/contacts hoặc /api/contact)
        if ("/api/contacts".equals(path) || "/api/contact".equals(path)) {
            if ("true".equalsIgnoreCase(request.getQueryParam("reload"))) {
                DatabaseManager.getInstance().reloadAllData();
            }
            String json = DatabaseManager.getInstance().getAllContactsJson();
            return HttpResponse.ok(json, "application/json; charset=UTF-8");
        }

        // API Nạp lại CSDL từ tệp tin đĩa cứng (/api/reload-db)
        if ("/api/reload-db".equals(path) || "/api/reload".equals(path)) {
            DatabaseManager.getInstance().reloadAllData();
            return HttpResponse.ok("{\n  \"status\": \"success\",\n  \"message\": \"Đã nạp lại CSDL từ đĩa cứng!\"\n}", "application/json; charset=UTF-8");
        }

        // 4. API: Lấy tin nhắn chat giữa 2 máy / máy ảo (/api/messages hoặc /api/chat)
        if ("/api/messages".equals(path) || "/api/chat".equals(path)) {
            String sessionId = request.getCookie("session_id");
            String username = SessionManager.getInstance().getUsername(sessionId);
            if (username == null) {
                username = request.getQueryParam("user");
            }
            DatabaseManager.UserEntry uEntry = DatabaseManager.getInstance().getUser(username);
            String role = uEntry != null ? uEntry.role : "Guest";
            String json = DatabaseManager.getInstance().getRecentMessagesForUserJson(username, role, 100);
            return HttpResponse.ok(json, "application/json; charset=UTF-8");
        }

        // 4.1 API: Lấy danh sách thành viên để chọn gửi tin nhắn riêng (/api/chat-users)
        if ("/api/chat-users".equals(path)) {
            List<DatabaseManager.UserEntry> users = DatabaseManager.getInstance().getAllUsers();
            StringBuilder sb = new StringBuilder("[");
            sb.append("{\"username\":\"Mọi người\",\"fullName\":\"👥 Mọi người (Chat Chung)\",\"role\":\"Public\"}");
            for (DatabaseManager.UserEntry u : users) {
                sb.append(",");
                sb.append(String.format("{\"username\":\"%s\",\"fullName\":\"🔒 %s (@%s)\",\"role\":\"%s\"}",
                    DatabaseManager.escapeJson(u.username),
                    DatabaseManager.escapeJson(u.fullName),
                    DatabaseManager.escapeJson(u.username),
                    DatabaseManager.escapeJson(u.role)));
            }
            sb.append("]");
            return HttpResponse.ok(sb.toString(), "application/json; charset=UTF-8");
        }

        // API Tài Khoản Ngân Hàng (Accounts)
        if ("/api/accounts".equals(path)) {
            String json = DatabaseManager.getInstance().getAllAccountsJson();
            return HttpResponse.ok(json, "application/json; charset=UTF-8");
        }

        // API Lịch Sử Giao Dịch Chuyển Tiền (Transactions)
        if ("/api/transactions".equals(path)) {
            String json = DatabaseManager.getInstance().getRecentTransactionsJson(100);
            return HttpResponse.ok(json, "application/json; charset=UTF-8");
        }

        // API Trạng Thái Đồng Bộ 2 Server (Peer Status)
        if ("/api/peer-status".equals(path)) {
            String json = PeerSyncManager.getInstance().getStatusJson();
            return HttpResponse.ok(json, "application/json; charset=UTF-8");
        }

        // 5. API: Thống kê cơ sở dữ liệu (/api/db-stats)
        if ("/api/db-stats".equals(path)) {
            String json = DatabaseManager.getInstance().getDatabaseStatsJson();
            return HttpResponse.ok(json, "application/json; charset=UTF-8");
        }

        // 6. API: Lấy nhật ký truy cập từ CSDL (/api/logs)
        if ("/api/logs".equals(path)) {
            String sessionId = request.getCookie("session_id");
            String username = SessionManager.getInstance().getUsername(sessionId);
            DatabaseManager.UserEntry user = DatabaseManager.getInstance().getUser(username);
            if (user == null || !"Admin".equalsIgnoreCase(user.role)) {
                return HttpResponse.forbidden("Chỉ tài khoản Quản Trị Viên (Admin) mới có quyền xem toàn bộ Nhật ký máy chủ!");
            }
            String json = DatabaseManager.getInstance().getRecentLogsJson(100);
            return HttpResponse.ok(json, "application/json; charset=UTF-8");
        }

        // 7. API: Lấy danh sách tài khoản (/api/users)
        if ("/api/users".equals(path)) {
            String sessionId = request.getCookie("session_id");
            String username = SessionManager.getInstance().getUsername(sessionId);
            DatabaseManager.UserEntry user = DatabaseManager.getInstance().getUser(username);
            if (user == null || !"Admin".equalsIgnoreCase(user.role)) {
                return HttpResponse.forbidden("Chỉ tài khoản Quản Trị Viên (Admin) mới có quyền quản lý danh sách người dùng!");
            }
            DatabaseManager.getInstance().reloadAllData();
            String json = DatabaseManager.getInstance().getAllUsersJson();
            return HttpResponse.ok(json, "application/json; charset=UTF-8");
        }

        // 8. API: Kiểm tra trạng thái đăng nhập (/api/auth-status)
        if ("/api/auth-status".equals(path)) {
            String sessionId = request.getCookie("session_id");
            boolean isLoggedIn = SessionManager.getInstance().isValid(sessionId);
            String username = isLoggedIn ? SessionManager.getInstance().getUsername(sessionId) : "";
            DatabaseManager.UserEntry user = isLoggedIn ? DatabaseManager.getInstance().getUser(username) : null;
            String role = (user != null) ? user.role : "Guest";
            String fullName = (user != null) ? user.fullName : username;

            String json = String.format(
                "{\n  \"isLoggedIn\": %b,\n  \"username\": \"%s\",\n  \"role\": \"%s\",\n  \"fullName\": \"%s\"\n}",
                isLoggedIn, escapeJson(username), escapeJson(role), escapeJson(fullName)
            );
            return HttpResponse.ok(json, "application/json; charset=UTF-8");
        }

        // 8.1 API: Danh sách người dùng trực tuyến & trạng thái kết nối (/api/online-users)
        if ("/api/online-users".equals(path)) {
            List<String> onlineUsernames = SessionManager.getInstance().getOnlineUsers();
            List<DatabaseManager.UserEntry> allUsers = DatabaseManager.getInstance().getAllUsers();
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < allUsers.size(); i++) {
                if (i > 0) sb.append(",");
                DatabaseManager.UserEntry u = allUsers.get(i);
                boolean isOnline = onlineUsernames.contains(u.username.toLowerCase());
                sb.append(String.format("{\"id\":%d,\"username\":\"%s\",\"fullName\":\"%s\",\"role\":\"%s\",\"online\":%b}",
                    u.id, escapeJson(u.username), escapeJson(u.fullName), escapeJson(u.role), isOnline));
            }
            sb.append("]");
            return HttpResponse.ok(sb.toString(), "application/json; charset=UTF-8");
        }

        // 8.2 API: Thống kê chi tiết lưu lượng mạng & biểu đồ Histogram (/api/analytics)
        if ("/api/analytics".equals(path)) {
            String sessionId = request.getCookie("session_id");
            String username = SessionManager.getInstance().getUsername(sessionId);
            DatabaseManager.UserEntry user = DatabaseManager.getInstance().getUser(username);
            if (user == null || !"Admin".equalsIgnoreCase(user.role)) {
                return HttpResponse.forbidden("Chỉ tài khoản Quản Trị Viên (Admin) mới có quyền truy cập dữ liệu giám sát hệ thống!");
            }
            String json = DatabaseManager.getInstance().getAnalyticsJson();
            return HttpResponse.ok(json, "application/json; charset=UTF-8");
        }

        // 8.3 API: Lấy thông tin tài khoản đang đăng nhập (/api/me hoặc /api/user/profile)
        if ("/api/me".equals(path) || "/api/user/profile".equals(path)) {
            String sessionId = request.getCookie("session_id");
            String username = SessionManager.getInstance().getUsername(sessionId);
            if (username == null) {
                return HttpResponse.unauthorized("Chưa đăng nhập! Vui lòng đăng nhập.");
            }
            DatabaseManager.UserEntry user = DatabaseManager.getInstance().getUser(username);
            if (user == null) {
                return HttpResponse.notFound("Không tìm thấy thông tin tài khoản!");
            }
            return HttpResponse.ok(user.toJson(false), "application/json; charset=UTF-8");
        }

        // 9. API: Lấy danh sách file đã Upload (/api/files)
        if ("/api/files".equals(path)) {
            return listUploadedFiles();
        }

        // Nếu đã đăng nhập rồi mà truy cập /login.html thì chuyển thẳng vào /admin.html
        if ("/login.html".equals(path)) {
            String sessionId = request.getCookie("session_id");
            if (SessionManager.getInstance().isValid(sessionId)) {
                return HttpResponse.redirect("/admin.html");
            }
        }

        // 10. Trang bảo vệ yêu cầu đăng nhập: admin.html và chat.html (Khách chưa đăng nhập không vào được)
        if ("/admin.html".equals(path) || "/chat.html".equals(path)) {
            String sessionId = request.getCookie("session_id");
            if (!SessionManager.getInstance().isValid(sessionId)) {
                return HttpResponse.redirect("/login.html");
            }
        }

        // 11. Phục vụ tài nguyên tĩnh (Static Files: HTML, CSS, JS, Images, ...)
        if ("/".equals(path) || path.isEmpty()) {
            path = "/index.html";
        }

        // Phòng chống lỗi bảo mật Path Traversal (vd: /../../windows)
        Path normalizedWebRoot = webRoot.toPath().toAbsolutePath().normalize();
        Path targetPath = Paths.get(webRoot.getAbsolutePath(), path.replace('/', File.separatorChar)).normalize();

        if (!targetPath.startsWith(normalizedWebRoot)) {
            return HttpResponse.badRequest("Truy cập bị từ chối: Đường dẫn tài nguyên không hợp lệ!");
        }

        File targetFile = targetPath.toFile();
        if (targetFile.exists() && targetFile.isFile()) {
            byte[] fileBytes = Files.readAllBytes(targetPath);
            String mimeType = MimeTypes.getMimeType(targetFile.getName());
            return HttpResponse.ok(fileBytes, mimeType);
        } else {
            // Thử nạp trang 404 tùy biến
            File custom404 = new File(webRoot, "404.html");
            if (custom404.exists() && custom404.isFile()) {
                byte[] notFoundBytes = Files.readAllBytes(custom404.toPath());
                HttpResponse res = new HttpResponse(HttpStatus.NOT_FOUND);
                res.setBody(notFoundBytes, "text/html; charset=UTF-8");
                return res;
            }
            return HttpResponse.notFound("Không tìm thấy tài nguyên yêu cầu: " + path);
        }
    }

    /**
     * Xử lý POST (Lưu liên hệ vào DB, Gửi tin nhắn chat, Đăng nhập, Upload file)
     */
    private HttpResponse handlePost(HttpRequest request, String clientAddress) {
        String path = request.getPath();
        String body = request.getBody();

        // 1. API Gửi và lưu liên hệ vào Database (/api/contact hoặc /api/contacts hoặc /api/submit)
        if ("/api/contact".equals(path) || "/api/contacts".equals(path) || "/api/submit".equals(path)) {
            Map<String, String> params = parseBodyParams(body, request.getContentType());
            String name = getField(params, body, "name", "Khách Vô Danh");
            String email = getField(params, body, "email", "khong-co@example.com");
            String phone = getField(params, body, "phone", "");
            String subject = getField(params, body, "subject", "Liên hệ từ Web");
            String message = getField(params, body, "message", "");

            if (message.isEmpty()) {
                message = getField(params, body, "content", "Nội dung liên hệ");
            }

            DatabaseManager.ContactEntry entry = DatabaseManager.getInstance().addContact(name, email, phone, subject, message);
            log("DATABASE", clientAddress, "Đã lưu bản ghi liên hệ mới ID=" + entry.id + " (" + name + ")");

            String jsonResponse = "{\n" +
                    "  \"status\": \"success\",\n" +
                    "  \"message\": \"Liên hệ của bạn đã được lưu thành công vào Cơ sở Dữ liệu!\",\n" +
                    "  \"data\": " + entry.toJson() + "\n" +
                    "}";
            return HttpResponse.created(jsonResponse, "application/json; charset=UTF-8");
        }

        // 2. API Phòng Chat Realtime giữa 2 máy / máy ảo (/api/messages hoặc /api/chat)
        if ("/api/messages".equals(path) || "/api/chat".equals(path)) {
            String sessionId = request.getCookie("session_id");
            String username = SessionManager.getInstance().getUsername(sessionId);
            Map<String, String> params = parseBodyParams(body, request.getContentType());
            String senderParam = getField(params, body, "sender", "").trim();

            // Kiểm tra xác thực: Chưa đăng nhập không được gửi tin nhắn
            if (username == null && (senderParam.isEmpty() || senderParam.toLowerCase().contains("khách") || senderParam.toLowerCase().contains("guest"))) {
                return HttpResponse.unauthorized("Bạn chưa đăng nhập! Vui lòng đăng nhập tài khoản để gửi tin nhắn.");
            }

            DatabaseManager.UserEntry uEntry = (username != null) ? DatabaseManager.getInstance().getUser(username) : null;
            String sender = (uEntry != null) ? (uEntry.fullName + " (" + uEntry.username + ")") : (senderParam.isEmpty() ? "Client-" + clientAddress.split(":")[0] : senderParam);

            String receiver = getField(params, body, "receiver", "Mọi người");
            String content = getField(params, body, "content", "");
            if (content.isEmpty()) {
                content = getField(params, body, "message", "");
            }

            if (content.trim().isEmpty()) {
                return HttpResponse.badRequest("Nội dung tin nhắn không được để trống!");
            }

            DatabaseManager.ChatMessage msg = DatabaseManager.getInstance().addMessage(sender, receiver, content, clientAddress);
            log("CHAT", clientAddress, "[" + sender + " -> " + receiver + "]: " + content);

            String jsonResponse = "{\n" +
                    "  \"status\": \"success\",\n" +
                    "  \"message\": \"Tin nhắn đã được gửi và lưu vào Cơ sở Dữ liệu!\",\n" +
                    "  \"data\": " + msg.toJson() + "\n" +
                    "}";
            return HttpResponse.created(jsonResponse, "application/json; charset=UTF-8");
        }

        // 2.1 API Đăng ký tài khoản mới (/api/register)
        if ("/api/register".equals(path)) {
            DatabaseManager.getInstance().reloadAllData();
            Map<String, String> params = parseBodyParams(body, request.getContentType());
            String user = getField(params, body, "username", "").trim();
            String pass = getField(params, body, "password", "").trim();
            String fullName = getField(params, body, "fullName", "").trim();
            if (fullName.isEmpty()) fullName = user;

            if (user.isEmpty() || pass.isEmpty()) {
                return HttpResponse.badRequest("Tên tài khoản và mật khẩu không được để trống!");
            }
            if (user.length() < 3) {
                return HttpResponse.badRequest("Tên tài khoản phải có ít nhất 3 ký tự!");
            }
            if (pass.length() < 3) {
                return HttpResponse.badRequest("Mật khẩu phải có ít nhất 3 ký tự!");
            }

            DatabaseManager.UserEntry newUser = DatabaseManager.getInstance().addUser(user, pass, fullName, "Member");
            if (newUser == null) {
                return HttpResponse.conflict("Tên tài khoản '" + user + "' đã tồn tại! Vui lòng chọn tên khác.");
            }
            log("AUTH", clientAddress, "Đăng ký thành công tài khoản mới: " + user + " (" + fullName + ")");
            String jsonRes = String.format(
                "{\n  \"status\": \"success\",\n  \"message\": \"Đăng ký tài khoản thành công! Bạn có thể đăng nhập ngay.\",\n  \"user\": %s\n}",
                newUser.toJson(false)
            );
            return HttpResponse.created(jsonRes, "application/json; charset=UTF-8");
        }

        // 3. API Đăng nhập (/api/login)
        if ("/api/login".equals(path)) {
            DatabaseManager.getInstance().reloadAllData();
            Map<String, String> params = parseBodyParams(body, request.getContentType());
            String user = getField(params, body, "username", "");
            String pass = getField(params, body, "password", "");

            DatabaseManager.UserEntry authenticatedUser = DatabaseManager.getInstance().authenticate(user, pass);
            if (authenticatedUser != null) {
                // Kiểm tra xem tài khoản có đang bị khóa do đã đăng nhập ở thiết bị khác không (Chống đăng nhập đồng thời)
                String currentCookieSid = request.getCookie("session_id");
                String existingSid = SessionManager.getInstance().getSessionIdForUser(authenticatedUser.username);

                // Nếu đang có thiết bị khác đăng nhập
                if (existingSid != null && !existingSid.equals(currentCookieSid)) {
                    log("AUTH-CONFLICT", clientAddress, "Từ chối đăng nhập: Tài khoản '" + user + "' đang đăng nhập ở thiết bị khác (is_locked = true)!");
                    String lockJson = "{\n" +
                            "  \"status\": \"error\",\n" +
                            "  \"is_locked\": true,\n" +
                            "  \"message\": \"Hệ thống báo lỗi: tài khoản đang đăng nhập ở thiết bị khác (is_locked = true).\"\n" +
                            "}";
                    HttpResponse res = new HttpResponse(HttpStatus.BAD_REQUEST);
                    return res.setBody(lockJson, "application/json; charset=UTF-8");
                }

                String sessionId = SessionManager.getInstance().forceCreateSession(authenticatedUser.username);
                String jsonRes = String.format(
                    "{\n  \"status\": \"success\",\n  \"is_locked\": false,\n  \"message\": \"Đăng nhập thành công (tài khoản được mở khóa tự động)!\",\n  \"user\": %s\n}",
                    authenticatedUser.toJson(false)
                );
                HttpResponse res = HttpResponse.ok(jsonRes, "application/json; charset=UTF-8");
                res.setCookie("session_id", sessionId, "/", true);
                log("AUTH", clientAddress, "Đăng nhập thành công tài khoản: " + user + " (" + authenticatedUser.fullName + ")");
                return res;
            } else {
                return HttpResponse.unauthorized("Sai tên tài khoản hoặc mật khẩu! Vui lòng thử lại.");
            }
        }

        // 4. API Đăng xuất (/api/logout)
        if ("/api/logout".equals(path)) {
            String sessionId = request.getCookie("session_id");
            String username = SessionManager.getInstance().getUsername(sessionId);
            SessionManager.getInstance().invalidate(sessionId);
            log("AUTH", clientAddress, "Đã đăng xuất an toàn: " + (username != null ? username : sessionId) + " (tài khoản được mở khóa tự động).");
            HttpResponse res = HttpResponse.ok("{\n  \"status\": \"success\",\n  \"is_locked\": false,\n  \"message\": \"Đăng nhập thành công (tài khoản được mở khóa tự động).\"\n}",
                    "application/json; charset=UTF-8");
            res.setCookie("session_id", "deleted", "/", true);
            return res;
        }

        // 5. API Upload File (/api/upload)
        if ("/api/upload".equals(path)) {
            return handleFileUpload(request);
        }

        // 6. API Echo (/api/echo)
        if ("/api/echo".equals(path)) {
            return HttpResponse.ok("{\n  \"echo\": \"" + escapeJson(body) + "\"\n}", "application/json; charset=UTF-8");
        }

        // 7. API Chuyển Tiền Cục Bộ (/api/transfer)
        if ("/api/transfer".equals(path)) {
            Map<String, String> params = parseBodyParams(body, request.getContentType());
            String from = getField(params, body, "fromAccount", "ACC-LAP-A");
            String to = getField(params, body, "toAccount", "ACC-LAP-B");
            String amountStr = getField(params, body, "amount", "0");
            String msg = getField(params, body, "message", "Chuyển tiền P2P");

            try {
                long amount = Long.parseLong(amountStr.replaceAll("[^0-9]", ""));
                DatabaseManager.TransactionEntry tx = DatabaseManager.getInstance().transferMoney(from, to, amount, msg, false, null);
                log("BANK", clientAddress, String.format("Giao dịch [%s]: %s -> %s (%,d đ): %s", tx.txCode, from, to, amount, msg));

                String jsonRes = String.format(
                    "{\n  \"status\": \"success\",\n  \"message\": \"Chuyển tiền thành công và đã phát lệnh đồng bộ sang Server đối tác!\",\n  \"data\": %s\n}",
                    tx.toJson()
                );
                return HttpResponse.created(jsonRes, "application/json; charset=UTF-8");
            } catch (Exception e) {
                return HttpResponse.badRequest("Lỗi giao dịch: " + e.getMessage());
            }
        }

        // 8. API Tiếp Nhận Giao Dịch Đồng Bộ Từ Server Đối Tác (/api/sync-transfer)
        if ("/api/sync-transfer".equals(path)) {
            Map<String, String> params = parseBodyParams(body, request.getContentType());
            String txCode = getField(params, body, "txCode", "");
            String from = getField(params, body, "fromAccount", "");
            String to = getField(params, body, "toAccount", "");
            String amountStr = getField(params, body, "amount", "0");
            String msg = getField(params, body, "message", "");

            try {
                long amount = Long.parseLong(amountStr.replaceAll("[^0-9]", ""));
                DatabaseManager.TransactionEntry tx = DatabaseManager.getInstance().transferMoney(from, to, amount, msg, true, txCode);
                log("PEER-SYNC", clientAddress, String.format("Đã đồng bộ giao dịch từ Peer [%s]: %s -> %s (%,d đ)", txCode, from, to, amount));
                return HttpResponse.ok("{\n  \"status\": \"success\",\n  \"message\": \"Đã nhận và đồng bộ giao dịch thành công!\"\n}", "application/json; charset=UTF-8");
            } catch (Exception e) {
                return HttpResponse.badRequest("Lỗi xử lý sync-transfer: " + e.getMessage());
            }
        }

        // 9. API Tiếp Nhận Liên Hệ Đồng Bộ (/api/sync-contact)
        if ("/api/sync-contact".equals(path)) {
            Map<String, String> params = parseBodyParams(body, request.getContentType());
            String name = getField(params, body, "name", "Khách Peer");
            String email = getField(params, body, "email", "");
            String phone = getField(params, body, "phone", "");
            String subject = getField(params, body, "subject", "Đồng bộ từ Peer");
            String message = getField(params, body, "message", "");

            DatabaseManager.ContactEntry entry = DatabaseManager.getInstance().addContact(name, email, phone, subject, message, true);
            log("PEER-SYNC", clientAddress, "Đã nhận liên hệ đồng bộ từ Server đối tác: " + name);
            return HttpResponse.ok("{\n  \"status\": \"success\",\n  \"message\": \"Đã nhận liên hệ đồng bộ thành công!\"\n}", "application/json; charset=UTF-8");
        }

        // 10. API Tiếp Nhận Tin Nhắn Chat Đồng Bộ (/api/sync-chat)
        if ("/api/sync-chat".equals(path)) {
            Map<String, String> params = parseBodyParams(body, request.getContentType());
            String sender = getField(params, body, "sender", "Peer-Server");
            String receiver = getField(params, body, "receiver", "Mọi người");
            String content = getField(params, body, "content", "");

            DatabaseManager.ChatMessage msg = DatabaseManager.getInstance().addMessage(sender, receiver, content, clientAddress, true);
            log("PEER-SYNC", clientAddress, "Đã nhận tin nhắn đồng bộ từ Server đối tác: [" + sender + "]: " + content);
            return HttpResponse.ok("{\n  \"status\": \"success\",\n  \"message\": \"Đã nhận tin nhắn đồng bộ thành công!\"\n}", "application/json; charset=UTF-8");
        }

        // 11. API Cấu Hình Đồng Bộ Peer (/api/peer-config)
        if ("/api/peer-config".equals(path)) {
            Map<String, String> params = parseBodyParams(body, request.getContentType());
            String peerIp = getField(params, body, "peerHost", "");
            String portStr = getField(params, body, "peerPort", "8080");
            boolean enabled = "true".equalsIgnoreCase(getField(params, body, "enabled", "true"));
            int port = 8080;
            try { port = Integer.parseInt(portStr); } catch (Exception ignored) {}

            PeerSyncManager.getInstance().setPeerConfig(peerIp, port, enabled);
            log("PEER-CONFIG", clientAddress, "Cập nhật cấu hình Peer Server: " + peerIp + ":" + port + " (Bật: " + enabled + ")");
            return HttpResponse.ok(PeerSyncManager.getInstance().getStatusJson(), "application/json; charset=UTF-8");
        }

        return HttpResponse.ok("{\n  \"status\": \"success\",\n  \"message\": \"Đã xử lý POST tại " + path + "\"\n}",
                "application/json; charset=UTF-8");
    }

    /**
     * Xử lý DELETE (Xóa file đã upload hoặc xóa bản ghi liên hệ trong DB)
     */
    private HttpResponse handleDelete(HttpRequest request, String clientAddress) {
        String path = request.getPath();

        // Xóa file đã upload (/api/files?name=filename)
        if ("/api/files".equals(path)) {
            // Kiểm tra phân quyền: Chỉ tài khoản Quản Trị Viên (Admin) mới có quyền xóa tệp tin!
            String sessionId = request.getCookie("session_id");
            String username = SessionManager.getInstance().getUsername(sessionId);
            DatabaseManager.UserEntry user = DatabaseManager.getInstance().getUser(username);
            if (user == null || !"Admin".equalsIgnoreCase(user.role)) {
                return HttpResponse.forbidden("Chỉ tài khoản Quản Trị Viên (Admin) mới có quyền xóa tệp tin trên máy chủ!");
            }

            String fileName = request.getQueryParam("name");
            if (fileName == null || fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")) {
                return HttpResponse.badRequest("Tên file không hợp lệ!");
            }
            File uploadDir = new File(webRoot, "uploads");
            File targetFile = new File(uploadDir, fileName);
            if (targetFile.exists() && targetFile.delete()) {
                log("FILE", clientAddress, "Admin [" + username + "] đã xóa file: " + fileName);
                return HttpResponse.ok("{\n  \"status\": \"success\",\n  \"message\": \"Đã xóa file thành công!\"\n}",
                        "application/json; charset=UTF-8");
            } else {
                return HttpResponse.notFound("Không tìm thấy file để xóa!");
            }
        }

        // Xóa liên hệ trong Database (/api/contacts?id=1 hoặc /api/contact?id=1)
        if ("/api/contacts".equals(path) || "/api/contact".equals(path)) {
            // Kiểm tra phân quyền: Chỉ tài khoản Admin mới có quyền xóa CSDL!
            String sessionId = request.getCookie("session_id");
            String username = SessionManager.getInstance().getUsername(sessionId);
            DatabaseManager.UserEntry user = DatabaseManager.getInstance().getUser(username);
            if (user == null || !"Admin".equalsIgnoreCase(user.role)) {
                return HttpResponse.forbidden("Chỉ tài khoản Quản Trị Viên (Admin) mới có quyền xóa dữ liệu CSDL!");
            }

            String idStr = request.getQueryParam("id");
            if (idStr != null) {
                try {
                    int id = Integer.parseInt(idStr);
                    boolean deleted = DatabaseManager.getInstance().deleteContact(id);
                    if (deleted) {
                        log("DATABASE", clientAddress, "Admin [" + username + "] đã xóa bản ghi liên hệ ID=" + id);
                        return HttpResponse.ok("{\n  \"status\": \"success\",\n  \"message\": \"Đã xóa bản ghi liên hệ khỏi CSDL!\"\n}",
                                "application/json; charset=UTF-8");
                    } else {
                        return HttpResponse.notFound("Không tìm thấy bản ghi liên hệ có ID=" + id);
                    }
                } catch (NumberFormatException e) {
                    return HttpResponse.badRequest("ID liên hệ không hợp lệ!");
                }
            }
            return HttpResponse.badRequest("Vui lòng cung cấp tham số ?id=...");
        }

        return HttpResponse.methodNotAllowed("Phương thức DELETE không được hỗ trợ tại đường dẫn này.");
    }

    /**
     * Xử lý PUT (Cập nhật dữ liệu liên hệ, cập nhật mật khẩu người dùng)
     */
    private HttpResponse handlePut(HttpRequest request, String clientAddress) {
        String path = request.getPath();
        String body = request.getBody();

        // 1. Cập nhật bản ghi liên hệ trong Database (/api/contacts hoặc /api/contact)
        if ("/api/contacts".equals(path) || "/api/contact".equals(path)) {
            // Kiểm tra phân quyền: Chỉ tài khoản Admin mới có quyền sửa dữ liệu CSDL!
            String sessionId = request.getCookie("session_id");
            String username = SessionManager.getInstance().getUsername(sessionId);
            DatabaseManager.UserEntry user = DatabaseManager.getInstance().getUser(username);
            if (user == null || !"Admin".equalsIgnoreCase(user.role)) {
                return HttpResponse.forbidden("Chỉ tài khoản Quản Trị Viên (Admin) mới có quyền chỉnh sửa dữ liệu CSDL!");
            }

            Map<String, String> params = parseBodyParams(body, request.getContentType());
            String idStr = getField(params, body, "id", request.getQueryParam("id"));
            if (idStr == null || idStr.trim().isEmpty()) {
                return HttpResponse.badRequest("Thiếu mã ID liên hệ cần cập nhật (ví dụ: {\"id\": 1, ...})!");
            }
            try {
                int id = Integer.parseInt(idStr.trim());
                String name = getField(params, body, "name", "");
                String email = getField(params, body, "email", "");
                String phone = getField(params, body, "phone", "");
                String subject = getField(params, body, "subject", "");
                String message = getField(params, body, "message", "");
                String status = getField(params, body, "status", "");

                DatabaseManager.ContactEntry updated = DatabaseManager.getInstance().updateContact(id, name, email, phone, subject, message, status);
                if (updated != null) {
                    log("DATABASE", clientAddress, "Đã cập nhật bản ghi liên hệ ID=" + id + " thành công qua HTTP PUT");
                    String res = "{\n  \"status\": \"success\",\n  \"message\": \"Đã cập nhật bản ghi liên hệ thành công (HTTP PUT)!\",\n  \"data\": " + updated.toJson() + "\n}";
                    return HttpResponse.ok(res, "application/json; charset=UTF-8");
                } else {
                    return HttpResponse.notFound("Không tìm thấy bản ghi liên hệ có ID=" + id + " để cập nhật!");
                }
            } catch (NumberFormatException e) {
                return HttpResponse.badRequest("ID liên hệ không hợp lệ: " + idStr);
            }
        }

        // 2. Cập nhật mật khẩu tài khoản người dùng (/api/user/password hoặc /api/account/password)
        if ("/api/user/password".equals(path) || "/api/account/password".equals(path)) {
            String sessionId = request.getCookie("session_id");
            String username = SessionManager.getInstance().getUsername(sessionId);
            Map<String, String> params = parseBodyParams(body, request.getContentType());
            if (username == null || username.trim().isEmpty()) {
                username = getField(params, body, "username", "");
            }
            String oldPass = getField(params, body, "oldPassword", "");
            String newPass = getField(params, body, "newPassword", "");

            if (username.trim().isEmpty() || newPass.trim().isEmpty()) {
                return HttpResponse.badRequest("Vui lòng cung cấp tên tài khoản và mật khẩu mới!");
            }
            DatabaseManager.UserEntry user = DatabaseManager.getInstance().getUser(username);
            if (user == null) {
                return HttpResponse.notFound("Không tìm thấy người dùng: " + username);
            }
            if (!oldPass.isEmpty() && !user.password.equals(oldPass)) {
                return HttpResponse.badRequest("Mật khẩu cũ không chính xác!");
            }
            DatabaseManager.getInstance().updateUserPassword(username, newPass);
            log("AUTH", clientAddress, "Tài khoản [" + username + "] đã đổi mật khẩu thành công qua HTTP PUT");
            return HttpResponse.ok("{\n  \"status\": \"success\",\n  \"message\": \"Đổi mật khẩu tài khoản thành công qua HTTP PUT!\"\n}", "application/json; charset=UTF-8");
        }

        return HttpResponse.badRequest("Phương thức PUT không được hỗ trợ tại đường dẫn: " + path);
    }

    /**
     * Lưu file upload từ Client vào thư mục www/uploads
     */
    private HttpResponse handleFileUpload(HttpRequest request) {
        try {
            File uploadDir = new File(webRoot, "uploads");
            if (!uploadDir.exists())
                uploadDir.mkdirs();

            String fileName = request.getQueryParam("filename");
            if (fileName == null || fileName.isEmpty()) {
                fileName = request.getHeader("x-filename");
            }

            byte[] fileData = request.getBodyBytes();

            // Nếu là dạng multipart/form-data
            String contentType = request.getContentType();
            if (contentType != null && contentType.contains("multipart/form-data")) {
                MultipartData mp = parseMultipart(fileData, contentType);
                if (mp != null && mp.filename != null && mp.data != null) {
                    fileName = mp.filename;
                    fileData = mp.data;
                }
            }

            if (fileName == null || fileName.isEmpty()) {
                fileName = "upload_" + System.currentTimeMillis() + ".dat";
            } else {
                fileName = Paths.get(fileName).getFileName().toString();
            }

            File destFile = new File(uploadDir, fileName);
            try (FileOutputStream fos = new FileOutputStream(destFile)) {
                fos.write(fileData);
            }

            log("UPLOAD", clientSocket.getRemoteSocketAddress().toString(),
                    "Đã upload file: " + fileName + " (" + fileData.length + " bytes)");

            String json = "{\n" +
                    "  \"status\": \"success\",\n" +
                    "  \"message\": \"Tải tệp lên thành công!\",\n" +
                    "  \"fileName\": \"" + escapeJson(fileName) + "\",\n" +
                    "  \"fileSize\": " + fileData.length + ",\n" +
                    "  \"url\": \"/uploads/" + escapeJson(fileName) + "\"\n" +
                    "}";
            return HttpResponse.created(json, "application/json; charset=UTF-8");
        } catch (Exception e) {
            return HttpResponse.internalServerError("Lỗi khi lưu file: " + e.getMessage());
        }
    }

    private static class MultipartData {
        String filename;
        byte[] data;
    }

    private MultipartData parseMultipart(byte[] body, String contentType) {
        try {
            String boundaryMarker = "--";
            int bIndex = contentType.indexOf("boundary=");
            if (bIndex == -1)
                return null;
            String boundary = boundaryMarker + contentType.substring(bIndex + 9).trim();
            byte[] boundaryBytes = boundary.getBytes(StandardCharsets.US_ASCII);

            int headerStart = indexOf(body, boundaryBytes, 0) + boundaryBytes.length;
            byte[] crlf2 = "\r\n\r\n".getBytes(StandardCharsets.US_ASCII);
            int dataStart = indexOf(body, crlf2, headerStart) + 4;

            String partHeader = new String(body, headerStart, dataStart - headerStart, StandardCharsets.UTF_8);
            String fnMarker = "filename=\"";
            int fnIdx = partHeader.indexOf(fnMarker);
            if (fnIdx == -1)
                return null;
            int fnEnd = partHeader.indexOf("\"", fnIdx + fnMarker.length());
            String filename = partHeader.substring(fnIdx + fnMarker.length(), fnEnd);

            int dataEnd = indexOf(body, boundaryBytes, dataStart) - 2;
            if (dataEnd <= dataStart)
                return null;

            byte[] fileBytes = new byte[dataEnd - dataStart];
            System.arraycopy(body, dataStart, fileBytes, 0, fileBytes.length);

            MultipartData result = new MultipartData();
            result.filename = filename;
            result.data = fileBytes;
            return result;
        } catch (Exception ignored) {
            return null;
        }
    }

    private int indexOf(byte[] source, byte[] target, int start) {
        for (int i = start; i <= source.length - target.length; i++) {
            boolean match = true;
            for (int j = 0; j < target.length; j++) {
                if (source[i + j] != target[j]) {
                    match = false;
                    break;
                }
            }
            if (match)
                return i;
        }
        return -1;
    }

    private HttpResponse listUploadedFiles() {
        File uploadDir = new File(webRoot, "uploads");
        if (!uploadDir.exists())
            uploadDir.mkdirs();

        File[] files = uploadDir.listFiles();
        StringBuilder sb = new StringBuilder();
        sb.append("[\n");

        if (files != null) {
            for (int i = 0; i < files.length; i++) {
                File f = files[i];
                if (f.isFile()) {
                    String timeStr = LocalDateTime
                            .ofInstant(Instant.ofEpochMilli(f.lastModified()), ZoneId.systemDefault())
                            .format(LOG_TIME_FORMATTER);
                    sb.append("  {\n");
                    sb.append("    \"name\": \"").append(escapeJson(f.getName())).append("\",\n");
                    sb.append("    \"size\": ").append(f.length()).append(",\n");
                    sb.append("    \"updatedAt\": \"").append(timeStr).append("\",\n");
                    sb.append("    \"url\": \"/uploads/").append(escapeJson(f.getName())).append("\"\n");
                    sb.append("  }");
                    if (i < files.length - 1)
                        sb.append(",");
                    sb.append("\n");
                }
            }
        }
        sb.append("]");
        return HttpResponse.ok(sb.toString(), "application/json; charset=UTF-8");
    }

    /**
     * Bóc tách các tham số form URL-encoded nếu body là dạng form submit
     */
    private Map<String, String> parseBodyParams(String body, String contentType) {
        Map<String, String> map = new HashMap<>();
        if (body == null || body.trim().isEmpty()) return map;

        if (contentType != null && contentType.contains("application/x-www-form-urlencoded") || body.contains("=")) {
            String[] pairs = body.split("&");
            for (String pair : pairs) {
                int idx = pair.indexOf('=');
                if (idx != -1) {
                    try {
                        String key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                        String val = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                        map.put(key.trim(), val);
                    } catch (Exception ignored) {}
                }
            }
        }
        return map;
    }

    private String getField(Map<String, String> formMap, String json, String key, String defaultValue) {
        if (formMap.containsKey(key) && !formMap.get(key).isEmpty()) {
            return formMap.get(key);
        }
        String fromJson = extractJsonField(json, key);
        if (!fromJson.isEmpty()) {
            return fromJson;
        }
        return defaultValue;
    }

    private String extractJsonField(String json, String field) {
        if (json == null)
            return "";
        String pattern = "\"" + field + "\"\\s*:\\s*\"([^\"]*)\"";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(pattern).matcher(json);
        if (m.find()) {
            return m.group(1);
        }
        return "";
    }

    private String escapeJson(String input) {
        return DatabaseManager.escapeJson(input);
    }

    private void log(String level, String client, String message) {
        String time = LocalDateTime.now().format(LOG_TIME_FORMATTER);
        System.out.printf("[%s] [%-8s] [%s] %s%n", time, level, client, message);
        if (logListener != null) {
            logListener.onLog(time, level, client, message);
        }
    }
}
