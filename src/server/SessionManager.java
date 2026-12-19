package server;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Quản lý phiên làm việc (Session) của người dùng sử dụng Cookie Token
 * Hỗ trợ tính năng: Chống đăng nhập đồng thời & Đăng xuất an toàn mở khóa tự động
 */
public class SessionManager {
    private static final SessionManager INSTANCE = new SessionManager();
    // Ánh xạ sessionId -> Tên tài khoản
    private final Map<String, String> activeSessions = new ConcurrentHashMap<>();
    // Ánh xạ username (chữ thường) -> sessionId (đang hoạt động)
    private final Map<String, String> userToSession = new ConcurrentHashMap<>();

    private SessionManager() {}

    public static SessionManager getInstance() {
        return INSTANCE;
    }

    /**
     * Kiểm tra xem tài khoản này có đang đăng nhập ở một thiết bị khác hay không
     */
    public boolean isUserLoggedIn(String username) {
        if (username == null) return false;
        return userToSession.containsKey(username.trim().toLowerCase());
    }

    /**
     * Lấy sessionId hiện tại của tài khoản
     */
    public String getSessionIdForUser(String username) {
        if (username == null) return null;
        return userToSession.get(username.trim().toLowerCase());
    }

    /**
     * Tạo phiên làm việc mới khi người dùng đăng nhập thành công.
     * Nếu tài khoản đã đăng nhập ở thiết bị khác, hàm sẽ trả về null (is_locked = true).
     */
    public synchronized String createSession(String username) {
        if (username == null) return null;
        String lower = username.trim().toLowerCase();
        
        // Chống đăng nhập đồng thời: Nếu đã có phiên hoạt động thì từ chối (is_locked = true)
        if (userToSession.containsKey(lower)) {
            return null;
        }

        String sessionId = UUID.randomUUID().toString();
        activeSessions.put(sessionId, username.trim());
        userToSession.put(lower, sessionId);
        return sessionId;
    }

    /**
     * Cho phép ép buộc tạo phiên mới nếu cần
     */
    public synchronized String forceCreateSession(String username) {
        if (username == null) return null;
        String lower = username.trim().toLowerCase();
        String oldSid = userToSession.remove(lower);
        if (oldSid != null) {
            activeSessions.remove(oldSid);
        }
        String sessionId = UUID.randomUUID().toString();
        activeSessions.put(sessionId, username.trim());
        userToSession.put(lower, sessionId);
        return sessionId;
    }

    /**
     * Kiểm tra xem sessionId có hợp lệ hay không
     */
    public boolean isValid(String sessionId) {
        return sessionId != null && activeSessions.containsKey(sessionId);
    }

    /**
     * Lấy tên người dùng từ sessionId
     */
    public String getUsername(String sessionId) {
        if (sessionId == null) return null;
        return activeSessions.get(sessionId);
    }

    /**
     * Đăng xuất an toàn: Hủy phiên và TỰ ĐỘNG MỞ KHÓA TÀI KHOẢN (is_locked = false)
     */
    public synchronized void invalidate(String sessionId) {
        if (sessionId != null) {
            String username = activeSessions.remove(sessionId);
            if (username != null) {
                userToSession.remove(username.trim().toLowerCase());
            }
        }
    }

    public synchronized void unlockUser(String username) {
        if (username != null) {
            String lower = username.trim().toLowerCase();
            String sid = userToSession.remove(lower);
            if (sid != null) {
                activeSessions.remove(sid);
            }
        }
    }

    public int getActiveSessionCount() {
        return activeSessions.size();
    }

    public synchronized java.util.List<String> getOnlineUsers() {
        return new java.util.ArrayList<>(userToSession.keySet());
    }
}
