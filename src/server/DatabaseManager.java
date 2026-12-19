package server;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Hệ thống Quản lý Cơ sở Dữ liệu Nhúng (Embedded Database Engine)
 * Lưu trữ dữ liệu có cấu trúc ra các tệp JSON trong thư mục data/
 * Hỗ trợ giao dịch thread-safe, auto-increment ID, và CRUD hoàn chỉnh.
 * 
 * Các bảng dữ liệu:
 * 1. contacts: Lưu thông tin liên hệ gửi qua form/API /api/contact
 * 2. chat_messages: Lưu tin nhắn trao đổi qua lại giữa 2 laptop / 2 máy ảo
 * 3. users: Lưu danh sách tài khoản người dùng và phân quyền
 * 4. access_logs: Lưu nhật ký lịch sử truy cập hệ thống
 * 5. accounts: Lưu tài khoản ngân hàng và số dư (Mô hình đồng bộ 2 Server)
 * 6. transactions: Lưu lịch sử giao dịch chuyển tiền giữa 2 máy
 */
public class DatabaseManager {
    private static final String DATA_DIR = "data";
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static volatile DatabaseManager instance;

    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private final File dataFolder;

    // Bộ đếm ID tự tăng
    private final AtomicInteger contactIdGen = new AtomicInteger(0);
    private final AtomicInteger messageIdGen = new AtomicInteger(0);
    private final AtomicInteger userIdGen = new AtomicInteger(0);
    private final AtomicInteger logIdGen = new AtomicInteger(0);
    private final AtomicInteger txIdGen = new AtomicInteger(0);

    // Bộ nhớ Cache trong RAM
    private final List<ContactEntry> contacts = new ArrayList<>();
    private final List<ChatMessage> messages = new ArrayList<>();
    private final List<UserEntry> users = new ArrayList<>();
    private final List<AccessLogEntry> logs = new ArrayList<>();
    private final List<BankAccount> accounts = new ArrayList<>();
    private final List<TransactionEntry> transactions = new ArrayList<>();

    // Các lớp thực thể (Entity)
    public static class ContactEntry {
        public int id;
        public String name;
        public String email;
        public String phone;
        public String subject;
        public String message;
        public String status;
        public String createdAt;

        public ContactEntry(int id, String name, String email, String phone, String subject, String message, String status, String createdAt) {
            this.id = id;
            this.name = name != null ? name : "";
            this.email = email != null ? email : "";
            this.phone = phone != null ? phone : "";
            this.subject = subject != null ? subject : "";
            this.message = message != null ? message : "";
            this.status = (status != null && !status.trim().isEmpty()) ? status.trim() : "Pending";
            this.createdAt = createdAt != null ? createdAt : LocalDateTime.now().format(TIME_FORMATTER);
        }

        public ContactEntry(int id, String name, String email, String phone, String subject, String message, String createdAt) {
            this(id, name, email, phone, subject, message, "Pending", createdAt);
        }

        public String toJson() {
            return String.format(
                "{\"id\":%d,\"name\":\"%s\",\"email\":\"%s\",\"phone\":\"%s\",\"subject\":\"%s\",\"message\":\"%s\",\"status\":\"%s\",\"createdAt\":\"%s\"}",
                id, escapeJson(name), escapeJson(email), escapeJson(phone), escapeJson(subject), escapeJson(message), escapeJson(status), escapeJson(createdAt)
            );
        }
    }

    public static class ChatMessage {
        public int id;
        public String sender;
        public String receiver;
        public String content;
        public String ipAddress;
        public String timestamp;

        public ChatMessage(int id, String sender, String receiver, String content, String ipAddress, String timestamp) {
            this.id = id;
            this.sender = sender != null && !sender.trim().isEmpty() ? sender.trim() : "Khách";
            this.receiver = receiver != null && !receiver.trim().isEmpty() ? receiver.trim() : "Mọi người";
            this.content = content != null ? content : "";
            this.ipAddress = ipAddress != null ? ipAddress : "127.0.0.1";
            this.timestamp = timestamp != null ? timestamp : LocalDateTime.now().format(TIME_FORMATTER);
        }

        public String toJson() {
            return String.format(
                "{\"id\":%d,\"sender\":\"%s\",\"receiver\":\"%s\",\"content\":\"%s\",\"ipAddress\":\"%s\",\"timestamp\":\"%s\"}",
                id, escapeJson(sender), escapeJson(receiver), escapeJson(content), escapeJson(ipAddress), escapeJson(timestamp)
            );
        }
    }

    public static class UserEntry {
        public int id;
        public String username;
        public String password;
        public String fullName;
        public String role;
        public String createdAt;

        public UserEntry(int id, String username, String password, String fullName, String role, String createdAt) {
            this.id = id;
            this.username = username;
            this.password = password;
            this.fullName = fullName != null ? fullName : username;
            this.role = role != null ? role : "Member";
            this.createdAt = createdAt != null ? createdAt : LocalDateTime.now().format(TIME_FORMATTER);
        }

        public String toJson(boolean includePassword) {
            if (includePassword) {
                return String.format(
                    "{\"id\":%d,\"username\":\"%s\",\"password\":\"%s\",\"fullName\":\"%s\",\"role\":\"%s\",\"createdAt\":\"%s\"}",
                    id, escapeJson(username), escapeJson(password), escapeJson(fullName), escapeJson(role), escapeJson(createdAt)
                );
            } else {
                return String.format(
                    "{\"id\":%d,\"username\":\"%s\",\"fullName\":\"%s\",\"role\":\"%s\",\"createdAt\":\"%s\"}",
                    id, escapeJson(username), escapeJson(fullName), escapeJson(role), escapeJson(createdAt)
                );
            }
        }
    }

    public static class AccessLogEntry {
        public int id;
        public String clientIp;
        public String method;
        public String path;
        public int statusCode;
        public long durationMs;
        public String timestamp;

        public AccessLogEntry(int id, String clientIp, String method, String path, int statusCode, long durationMs, String timestamp) {
            this.id = id;
            this.clientIp = clientIp != null ? clientIp : "";
            this.method = method != null ? method : "";
            this.path = path != null ? path : "";
            this.statusCode = statusCode;
            this.durationMs = durationMs;
            this.timestamp = timestamp != null ? timestamp : LocalDateTime.now().format(TIME_FORMATTER);
        }

        public String toJson() {
            return String.format(
                "{\"id\":%d,\"clientIp\":\"%s\",\"method\":\"%s\",\"path\":\"%s\",\"statusCode\":%d,\"durationMs\":%d,\"timestamp\":\"%s\"}",
                id, escapeJson(clientIp), escapeJson(method), escapeJson(path), statusCode, durationMs, escapeJson(timestamp)
            );
        }
    }

    public static class BankAccount {
        public String accountId;
        public String ownerName;
        public long balance;
        public String updatedAt;

        public BankAccount(String accountId, String ownerName, long balance, String updatedAt) {
            this.accountId = accountId;
            this.ownerName = ownerName != null ? ownerName : accountId;
            this.balance = balance;
            this.updatedAt = updatedAt != null ? updatedAt : LocalDateTime.now().format(TIME_FORMATTER);
        }

        public String toJson() {
            return String.format(
                "{\"accountId\":\"%s\",\"ownerName\":\"%s\",\"balance\":%d,\"updatedAt\":\"%s\"}",
                escapeJson(accountId), escapeJson(ownerName), balance, escapeJson(updatedAt)
            );
        }
    }

    public static class TransactionEntry {
        public int id;
        public String txCode;
        public String fromAccount;
        public String toAccount;
        public long amount;
        public String message;
        public String timestamp;
        public boolean isSynced;

        public TransactionEntry(int id, String txCode, String fromAccount, String toAccount, long amount, String message, String timestamp, boolean isSynced) {
            this.id = id;
            this.txCode = (txCode != null && !txCode.isEmpty()) ? txCode : "TX" + System.currentTimeMillis();
            this.fromAccount = fromAccount;
            this.toAccount = toAccount;
            this.amount = amount;
            this.message = message != null ? message : "";
            this.timestamp = timestamp != null ? timestamp : LocalDateTime.now().format(TIME_FORMATTER);
            this.isSynced = isSynced;
        }

        public String toJson() {
            return String.format(
                "{\"id\":%d,\"txCode\":\"%s\",\"fromAccount\":\"%s\",\"toAccount\":\"%s\",\"amount\":%d,\"message\":\"%s\",\"timestamp\":\"%s\",\"isSynced\":%b}",
                id, escapeJson(txCode), escapeJson(fromAccount), escapeJson(toAccount), amount, escapeJson(message), escapeJson(timestamp), isSynced
            );
        }
    }

    private DatabaseManager() {
        dataFolder = new File(DATA_DIR);
        if (!dataFolder.exists()) {
            dataFolder.mkdirs();
        }
        loadAllData();
    }

    public static DatabaseManager getInstance() {
        if (instance == null) {
            synchronized (DatabaseManager.class) {
                if (instance == null) {
                    instance = new DatabaseManager();
                }
            }
        }
        return instance;
    }

    // ==========================================
    // CÁC HÀM XỬ LÝ LIÊN HỆ (CONTACTS CRUD)
    // ==========================================

    public ContactEntry addContact(String name, String email, String phone, String subject, String message) {
        return addContact(name, email, phone, subject, message, false);
    }

    public ContactEntry addContact(String name, String email, String phone, String subject, String message, boolean isFromSync) {
        lock.writeLock().lock();
        try {
            int newId = contactIdGen.incrementAndGet();
            String time = LocalDateTime.now().format(TIME_FORMATTER);
            ContactEntry entry = new ContactEntry(newId, name, email, phone, subject, message, time);
            contacts.add(entry);
            if (MySqlManager.getInstance().isConnected()) {
                MySqlManager.getInstance().insertContact(entry);
            }
            persistContacts();

            // Nếu không phải từ sync thì tự động đẩy sang Server đối tác
            if (!isFromSync) {
                PeerSyncManager.getInstance().syncContactAsync(entry);
            }
            return entry;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public List<ContactEntry> getAllContacts() {
        lock.readLock().lock();
        try {
            return new ArrayList<>(contacts);
        } finally {
            lock.readLock().unlock();
        }
    }



    public String getAllContactsJson() {
        lock.readLock().lock();
        try {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < contacts.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(contacts.get(i).toJson());
            }
            sb.append("]");
            return sb.toString();
        } finally {
            lock.readLock().unlock();
        }
    }



    public boolean deleteContact(int id) {
        lock.writeLock().lock();
        try {
            boolean removed = contacts.removeIf(c -> c.id == id);
            if (removed) {
                if (MySqlManager.getInstance().isConnected()) {
                    MySqlManager.getInstance().deleteContact(id);
                }
                persistContacts();
            }
            return removed;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public ContactEntry updateContact(int id, String name, String email, String phone, String subject, String message) {
        return updateContact(id, name, email, phone, subject, message, null);
    }

    public ContactEntry updateContact(int id, String name, String email, String phone, String subject, String message, String status) {
        lock.writeLock().lock();
        try {
            for (ContactEntry c : contacts) {
                if (c.id == id) {
                    if (name != null && !name.trim().isEmpty()) c.name = name.trim();
                    if (email != null && !email.trim().isEmpty()) c.email = email.trim();
                    if (phone != null) c.phone = phone.trim();
                    if (subject != null && !subject.trim().isEmpty()) c.subject = subject.trim();
                    if (message != null && !message.trim().isEmpty()) c.message = message.trim();
                    if (status != null && !status.trim().isEmpty()) c.status = status.trim();
                    if (MySqlManager.getInstance().isConnected()) {
                        MySqlManager.getInstance().updateContact(c);
                    }
                    persistContacts();
                    return c;
                }
            }
            return null;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public ContactEntry restoreContact(int id, String name, String email, String phone, String subject, String message, String createdAt) {
        lock.writeLock().lock();
        try {
            contacts.removeIf(c -> c.id == id);
            ContactEntry entry = new ContactEntry(id, name, email, phone, subject, message, createdAt);
            contacts.add(entry);
            contacts.sort((a, b) -> Integer.compare(a.id, b.id));
            if (id > contactIdGen.get()) {
                contactIdGen.set(id);
            }
            persistContacts();
            return entry;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public int getContactCount() {
        lock.readLock().lock();
        try {
            return contacts.size();
        } finally {
            lock.readLock().unlock();
        }
    }



    // ==========================================
    // CÁC HÀM PHÒNG CHAT (CHAT MESSAGES)
    // ==========================================

    public ChatMessage addMessage(String sender, String receiver, String content, String ipAddress) {
        return addMessage(sender, receiver, content, ipAddress, false);
    }

    public ChatMessage addMessage(String sender, String receiver, String content, String ipAddress, boolean isFromSync) {
        lock.writeLock().lock();
        try {
            int newId = messageIdGen.incrementAndGet();
            String time = LocalDateTime.now().format(TIME_FORMATTER);
            ChatMessage msg = new ChatMessage(newId, sender, receiver, content, ipAddress, time);
            messages.add(msg);
            if (MySqlManager.getInstance().isConnected()) {
                MySqlManager.getInstance().insertMessage(msg);
            }

            // Giới hạn lưu trữ 500 tin nhắn gần nhất
            if (messages.size() > 500) {
                messages.remove(0);
            }
            persistMessages();

            // Nếu không phải từ sync thì tự động đẩy sang Server đối tác
            if (!isFromSync) {
                PeerSyncManager.getInstance().syncChatAsync(msg);
            }
            return msg;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public List<ChatMessage> getRecentMessages(int limit) {
        lock.readLock().lock();
        try {
            int start = Math.max(0, messages.size() - limit);
            return new ArrayList<>(messages.subList(start, messages.size()));
        } finally {
            lock.readLock().unlock();
        }
    }

    public void clearMessages() {
        lock.writeLock().lock();
        try {
            messages.clear();
            messageIdGen.set(0);
            persistMessages();
        } finally {
            lock.writeLock().unlock();
        }
    }



    public String getRecentMessagesJson(int limit) {
        lock.readLock().lock();
        try {
            int start = Math.max(0, messages.size() - limit);
            List<ChatMessage> sub = messages.subList(start, messages.size());
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < sub.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(sub.get(i).toJson());
            }
            sb.append("]");
            return sb.toString();
        } finally {
            lock.readLock().unlock();
        }
    }

    public static boolean matchesUser(String target, String username) {
        if (target == null || username == null) return false;
        String t = target.trim().toLowerCase();
        String u = username.trim().toLowerCase();
        if (t.equals(u)) return true;
        if (t.contains("(" + u + ")") || u.contains("(" + t + ")")) return true;
        String tClean = t.replaceAll("[\\s-_]", "");
        String uClean = u.replaceAll("[\\s-_]", "");
        return tClean.equals(uClean) || tClean.contains(uClean) || uClean.contains(tClean);
    }

    public String getRecentMessagesForUserJson(String username, String role, int limit) {
        lock.readLock().lock();
        try {
            boolean isAdmin = "Admin".equalsIgnoreCase(role) || "admin".equalsIgnoreCase(username);
            List<ChatMessage> visible = new ArrayList<>();
            for (ChatMessage m : messages) {
                // Tin nhắn công khai cho mọi người
                if (m.receiver == null || m.receiver.trim().isEmpty() || "Mọi người".equalsIgnoreCase(m.receiver)) {
                    visible.add(m);
                } 
                // Tin nhắn riêng:
                else {
                    boolean isSender = (username != null && matchesUser(m.sender, username));
                    boolean isReceiver = (username != null && matchesUser(m.receiver, username));

                    if (isSender || isReceiver) {
                        // Người gửi hoặc người nhận đích được xem
                        visible.add(m);
                    } else if (isAdmin) {
                        // Admin thấy có tin nhắn riêng nhưng nội dung bị mã hóa bảo vệ quyền riêng tư
                        ChatMessage masked = new ChatMessage(m.id, m.sender, m.receiver,
                            "[Tin nhắn riêng tư • Chỉ người nhận @" + m.receiver + " mới được phép mở xem]",
                            m.ipAddress, m.timestamp);
                        visible.add(masked);
                    }
                    // Bất kỳ người nào khác: không nhìn thấy tin nhắn này
                }
            }

            int start = Math.max(0, visible.size() - limit);
            List<ChatMessage> sub = visible.subList(start, visible.size());
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < sub.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(sub.get(i).toJson());
            }
            sb.append("]");
            return sb.toString();
        } finally {
            lock.readLock().unlock();
        }
    }



    public int getMessageCount() {
        lock.readLock().lock();
        try {
            return messages.size();
        } finally {
            lock.readLock().unlock();
        }
    }



    // ==========================================
    // CÁC HÀM NGÂN HÀNG & CHUYỂN TIỀN (BANKING REPLICATION)
    // ==========================================

    public List<BankAccount> getAllAccounts() {
        lock.readLock().lock();
        try {
            return new ArrayList<>(accounts);
        } finally {
            lock.readLock().unlock();
        }
    }



    public String getAllAccountsJson() {
        lock.readLock().lock();
        try {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < accounts.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(accounts.get(i).toJson());
            }
            sb.append("]");
            return sb.toString();
        } finally {
            lock.readLock().unlock();
        }
    }



    public BankAccount getAccount(String accountId) {
        if (accountId == null) return null;
        lock.readLock().lock();
        try {
            for (BankAccount acc : accounts) {
                if (acc.accountId.equalsIgnoreCase(accountId.trim())) {
                    return acc;
                }
            }
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }



    public List<TransactionEntry> getRecentTransactions(int limit) {
        lock.readLock().lock();
        try {
            int start = Math.max(0, transactions.size() - limit);
            List<TransactionEntry> sub = new ArrayList<>(transactions.subList(start, transactions.size()));
            Collections.reverse(sub); // Mới nhất lên đầu
            return sub;
        } finally {
            lock.readLock().unlock();
        }
    }



    public String getRecentTransactionsJson(int limit) {
        lock.readLock().lock();
        try {
            List<TransactionEntry> list = getRecentTransactions(limit);
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(list.get(i).toJson());
            }
            sb.append("]");
            return sb.toString();
        } finally {
            lock.readLock().unlock();
        }
    }



    /**
     * Thực hiện chuyển tiền giữa 2 tài khoản và tự động đồng bộ 2 chiều
     */
    public TransactionEntry transferMoney(String fromAccId, String toAccId, long amount, String message, boolean isFromSync, String customTxCode) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Số tiền chuyển phải lớn hơn 0!");
        }
        if (fromAccId.equalsIgnoreCase(toAccId)) {
            throw new IllegalArgumentException("Tài khoản nguồn và tài khoản đích không được trùng nhau!");
        }

        lock.writeLock().lock();
        try {
            // Kiểm tra trùng lặp mã giao dịch nếu là từ đồng bộ
            if (customTxCode != null && !customTxCode.isEmpty()) {
                for (TransactionEntry t : transactions) {
                    if (t.txCode.equalsIgnoreCase(customTxCode)) {
                        return t; // Giao dịch này đã được xử lý rồi, tránh lặp vô tận
                    }
                }
            }

            BankAccount fromAcc = getAccount(fromAccId);
            BankAccount toAcc = getAccount(toAccId);

            if (fromAcc == null) throw new IllegalArgumentException("Không tìm thấy tài khoản nguồn: " + fromAccId);
            if (toAcc == null) throw new IllegalArgumentException("Không tìm thấy tài khoản đích: " + toAccId);

            if (!isFromSync && fromAcc.balance < amount) {
                throw new IllegalStateException(String.format("Số dư tài khoản %s không đủ! (Hiện có: %,d đ, cần chuyển: %,d đ)", fromAcc.ownerName, fromAcc.balance, amount));
            }

            // Trừ tiền nguồn và cộng tiền đích
            fromAcc.balance -= amount;
            toAcc.balance += amount;
            String now = LocalDateTime.now().format(TIME_FORMATTER);
            fromAcc.updatedAt = now;
            toAcc.updatedAt = now;

            int newId = txIdGen.incrementAndGet();
            String txCode = (customTxCode != null && !customTxCode.isEmpty()) ? customTxCode : "TX" + System.currentTimeMillis();
            TransactionEntry tx = new TransactionEntry(newId, txCode, fromAccId, toAccId, amount, message, now, isFromSync);
            transactions.add(tx);

            if (transactions.size() > 500) {
                transactions.remove(0);
            }

            persistAccounts();
            persistTransactions();

            // Nếu đây là giao dịch phát sinh tại Server này, tự động đồng bộ sang Server đối tác!
            if (!isFromSync) {
                PeerSyncManager.getInstance().syncTransferAsync(tx);
            }

            return tx;
        } finally {
            lock.writeLock().unlock();
        }
    }

    // ==========================================
    // CÁC HÀM NGƯỜI DÙNG (USERS / AUTH)
    // ==========================================

    public UserEntry authenticate(String username, String password) {
        if (username == null || password == null) return null;
        lock.readLock().lock();
        try {
            for (UserEntry u : users) {
                if (u.username.equalsIgnoreCase(username.trim()) && u.password.equals(password)) {
                    return u;
                }
            }
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }

    public UserEntry getUser(String username) {
        if (username == null) return null;
        lock.readLock().lock();
        try {
            for (UserEntry u : users) {
                if (u.username.equalsIgnoreCase(username.trim())) {
                    return u;
                }
            }
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }

    public UserEntry addUser(String username, String password, String fullName, String role) {
        lock.writeLock().lock();
        try {
            for (UserEntry u : users) {
                if (u.username.equalsIgnoreCase(username)) {
                    return null;
                }
            }
            int newId = userIdGen.incrementAndGet();
            String time = LocalDateTime.now().format(TIME_FORMATTER);
            UserEntry u = new UserEntry(newId, username, password, fullName, role, time);
            users.add(u);
            if (MySqlManager.getInstance().isConnected()) {
                MySqlManager.getInstance().insertUser(u);
            }
            persistUsers();
            return u;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean updateUserPassword(String username, String newPassword) {
        if (username == null || newPassword == null) return false;
        lock.writeLock().lock();
        try {
            for (UserEntry u : users) {
                if (u.username.equalsIgnoreCase(username.trim())) {
                    u.password = newPassword.trim();
                    if (MySqlManager.getInstance().isConnected()) {
                        MySqlManager.getInstance().updateUserPassword(u.username, u.password);
                    }
                    persistUsers();
                    return true;
                }
            }
            return false;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public String getAllUsersJson() {
        lock.readLock().lock();
        try {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < users.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(users.get(i).toJson(true));
            }
            sb.append("]");
            return sb.toString();
        } finally {
            lock.readLock().unlock();
        }
    }

    public List<UserEntry> getAllUsers() {
        lock.readLock().lock();
        try {
            return new ArrayList<>(users);
        } finally {
            lock.readLock().unlock();
        }
    }

    public List<AccessLogEntry> getRecentLogs(int limit) {
        lock.readLock().lock();
        try {
            int start = Math.max(0, logs.size() - limit);
            List<AccessLogEntry> sub = logs.subList(start, logs.size());
            List<AccessLogEntry> reversed = new ArrayList<>(sub);
            Collections.reverse(reversed);
            return reversed;
        } finally {
            lock.readLock().unlock();
        }
    }



    public int getUserCount() {
        lock.readLock().lock();
        try {
            return users.size();
        } finally {
            lock.readLock().unlock();
        }
    }



    // ==========================================
    // CÁC HÀM NHẬT KÝ TRUY CẬP (ACCESS LOGS)
    // ==========================================

    public void addAccessLog(String clientIp, String method, String path, int statusCode, long durationMs) {
        lock.writeLock().lock();
        try {
            int newId = logIdGen.incrementAndGet();
            String time = LocalDateTime.now().format(TIME_FORMATTER);
            AccessLogEntry entry = new AccessLogEntry(newId, clientIp, method, path, statusCode, durationMs, time);
            logs.add(entry);
            if (MySqlManager.getInstance().isConnected()) {
                MySqlManager.getInstance().insertAccessLog(entry);
            }
            if (logs.size() > 1000) {
                logs.remove(0);
            }
            if (logs.size() % 5 == 0) {
                persistLogs();
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    public String getRecentLogsJson(int limit) {
        if (MySqlManager.getInstance().isConnected()) {
            List<AccessLogEntry> dbLogs = MySqlManager.getInstance().loadRecentLogs(limit);
            if (!dbLogs.isEmpty()) {
                StringBuilder sb = new StringBuilder("[");
                for (int i = 0; i < dbLogs.size(); i++) {
                    if (i > 0) sb.append(",");
                    sb.append(dbLogs.get(i).toJson());
                }
                sb.append("]");
                return sb.toString();
            }
        }
        lock.readLock().lock();
        try {
            int start = Math.max(0, logs.size() - limit);
            List<AccessLogEntry> sub = logs.subList(start, logs.size());
            List<AccessLogEntry> reversed = new ArrayList<>(sub);
            Collections.reverse(reversed);

            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < reversed.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(reversed.get(i).toJson());
            }
            sb.append("]");
            return sb.toString();
        } finally {
            lock.readLock().unlock();
        }
    }



    public int getLogCount() {
        lock.readLock().lock();
        try {
            return logs.size();
        } finally {
            lock.readLock().unlock();
        }
    }



    // ==========================================
    // THỐNG KÊ TOÀN DIỆN CƠ SỞ DỮ LIỆU
    // ==========================================

    public String getDatabaseStatsJson() {
        lock.readLock().lock();
        try {
            boolean isMySql = MySqlManager.getInstance().isConnected();
            return String.format(
                "{\n" +
                "  \"status\": \"success\",\n" +
                "  \"engine\": \"%s\",\n" +
                "  \"isMySql\": %b,\n" +
                "  \"storageDirectory\": \"%s\",\n" +
                "  \"tables\": {\n" +
                "    \"contacts\": %d,\n" +
                "    \"chat_messages\": %d,\n" +
                "    \"users\": %d,\n" +
                "    \"access_logs\": %d,\n" +
                "    \"accounts\": %d,\n" +
                "    \"transactions\": %d\n" +
                "  }\n" +
                "}",
                isMySql ? "MySQL / MariaDB (XAMPP ltm_db)" : "Chế độ dự phòng (JSON File System)",
                isMySql,
                escapeJson(dataFolder.getAbsolutePath().replace("\\", "/")),
                contacts.size(),
                messages.size(),
                users.size(),
                logs.size(),
                accounts.size(),
                transactions.size()
            );
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Báo cáo thống kê phân tích lưu lượng (Traffic Analytics)
     * Phục vụ trực tiếp Dashboard quản trị giám sát hệ thống (Image 1 & 3)
     */
    public String getAnalyticsJson() {
        lock.readLock().lock();
        try {
            int total = logs.size();
            int c2xx = 0, c3xx = 0, c4xx = 0, c5xx = 0;
            int mGet = 0, mPost = 0, mPut = 0, mDelete = 0, mHead = 0, mOther = 0;
            long totalDuration = 0;
            Map<String, Integer> ipCounts = new LinkedHashMap<>();
            Map<String, int[]> timeBuckets = new LinkedHashMap<>(); // minute -> [total, 2xx, 4xx, 5xx]

            for (AccessLogEntry entry : logs) {
                // Status breakdown
                int st = entry.statusCode;
                if (st >= 200 && st < 300) c2xx++;
                else if (st >= 300 && st < 400) c3xx++;
                else if (st >= 400 && st < 500) c4xx++;
                else if (st >= 500 && st < 600) c5xx++;

                // Method breakdown
                String m = entry.method != null ? entry.method.toUpperCase() : "GET";
                switch (m) {
                    case "GET": mGet++; break;
                    case "POST": mPost++; break;
                    case "PUT": mPut++; break;
                    case "DELETE": mDelete++; break;
                    case "HEAD": mHead++; break;
                    default: mOther++; break;
                }

                totalDuration += entry.durationMs;

                // IP breakdown
                String ip = entry.clientIp != null && !entry.clientIp.isEmpty() ? entry.clientIp : "127.0.0.1";
                ipCounts.put(ip, ipCounts.getOrDefault(ip, 0) + 1);

                // Timeline bucket by minute (HH:mm)
                String t = entry.timestamp != null && entry.timestamp.length() >= 16 ? entry.timestamp.substring(11, 16) : "00:00";
                int[] counts = timeBuckets.computeIfAbsent(t, k -> new int[4]);
                counts[0]++; // total
                if (st >= 200 && st < 300) counts[1]++;
                else if (st >= 400 && st < 500) counts[2]++;
                else if (st >= 500) counts[3]++;
            }

            double avgMs = total > 0 ? (double) totalDuration / total : 0.0;
            int uniqueIps = ipCounts.size();

            // Sắp xếp top IPs
            List<Map.Entry<String, Integer>> sortedIps = new ArrayList<>(ipCounts.entrySet());
            sortedIps.sort((a, b) -> b.getValue().compareTo(a.getValue()));

            StringBuilder sb = new StringBuilder("{\n");
            sb.append("  \"status\": \"success\",\n");
            sb.append(String.format("  \"totalRequests\": %d,\n", total));
            sb.append(String.format("  \"uniqueIps\": %d,\n", uniqueIps));
            sb.append(String.format(java.util.Locale.US, "  \"avgDurationMs\": %.2f,\n", avgMs));
            sb.append(String.format("  \"activeSessions\": %d,\n", SessionManager.getInstance().getActiveSessionCount()));
            sb.append(String.format("  \"statusBreakdown\": {\"2xx\": %d, \"3xx\": %d, \"4xx\": %d, \"5xx\": %d},\n", c2xx, c3xx, c4xx, c5xx));
            sb.append(String.format("  \"methodBreakdown\": {\"GET\": %d, \"POST\": %d, \"PUT\": %d, \"DELETE\": %d, \"HEAD\": %d, \"OTHER\": %d},\n", mGet, mPost, mPut, mDelete, mHead, mOther));

            // Top IPs JSON
            sb.append("  \"topIps\": [");
            for (int i = 0; i < Math.min(sortedIps.size(), 10); i++) {
                if (i > 0) sb.append(",");
                Map.Entry<String, Integer> e = sortedIps.get(i);
                sb.append(String.format("{\"ip\":\"%s\",\"count\":%d}", escapeJson(e.getKey()), e.getValue()));
            }
            sb.append("],\n");

            // Timeline JSON (histogram)
            sb.append("  \"timeline\": [");
            int tIndex = 0;
            for (Map.Entry<String, int[]> e : timeBuckets.entrySet()) {
                if (tIndex > 0) sb.append(",");
                sb.append(String.format("{\"time\":\"%s\",\"total\":%d,\"c2xx\":%d,\"c4xx\":%d,\"c5xx\":%d}",
                    escapeJson(e.getKey()), e.getValue()[0], e.getValue()[1], e.getValue()[2], e.getValue()[3]));
                tIndex++;
            }
            sb.append("]\n");
            sb.append("}");
            return sb.toString();
        } finally {
            lock.readLock().unlock();
        }
    }



    // ==========================================
    // ĐỌC VÀ GHI DỮ LIỆU BỀN VỮNG RA ĐĨA (FILE I/O)
    // ==========================================

    public void reloadAllData() {
        lock.writeLock().lock();
        try {
            MySqlManager.getInstance().initDatabase();
            users.clear();
            contacts.clear();
            messages.clear();
            logs.clear();
            accounts.clear();
            transactions.clear();
            loadUsers();
            loadContacts();
            loadMessages();
            loadLogs();
            loadAccounts();
            loadTransactions();

            // Nếu MySQL đang kết nối, đồng bộ ngay toàn bộ dữ liệu sạch UTF-8 sang MySQL
            if (MySqlManager.getInstance().isConnected()) {
                MySqlManager.getInstance().syncAllFromMemory(users, contacts, messages, logs);
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    private void loadAllData() {
        reloadAllData();
    }

    private void loadUsers() {
        File file = new File(dataFolder, "users.json");
        if (!file.exists()) {
            users.add(new UserEntry(1, "admin", "123456", "Quản Trị Viên (Admin)", "Admin", "2026-09-01 08:00:00"));
            users.add(new UserEntry(2, "laptop1", "123456", "Người dùng Laptop 1", "Member", "2026-09-01 08:00:00"));
            users.add(new UserEntry(3, "laptop2", "123456", "Người dùng Laptop 2", "Member", "2026-09-01 08:00:00"));
            users.add(new UserEntry(4, "user", "123456", "Khách thử nghiệm", "Guest", "2026-09-01 08:00:00"));
            userIdGen.set(4);
            persistUsers();
            return;
        }
        try {
            String content = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim();
            if (content.startsWith("[") && content.endsWith("]")) {
                List<String> items = parseJsonArrayObjects(content);
                int maxId = 0;
                for (String item : items) {
                    int id = parseJsonInt(item, "id", 0);
                    String u = parseJsonString(item, "username");
                    String p = parseJsonString(item, "password");
                    String f = parseJsonString(item, "fullName");
                    String r = parseJsonString(item, "role");
                    String c = parseJsonString(item, "createdAt");
                    if (!u.isEmpty()) {
                        users.add(new UserEntry(id, u, p, f, r, c));
                        if (id > maxId) maxId = id;
                    }
                }
                userIdGen.set(maxId);
            }
        } catch (Exception e) {
            System.err.println("[DatabaseManager] Lỗi nạp users.json: " + e.getMessage());
        }
    }

    private void loadContacts() {
        File file = new File(dataFolder, "contacts.json");
        if (!file.exists()) {
            contacts.add(new ContactEntry(1, "Nguyễn Văn An", "an.nguyen@example.com", "0901234567", "Hỏi đáp LTM", "Hệ thống Web Server hoạt động rất tốt!", "2026-09-20 10:15:30"));
            contacts.add(new ContactEntry(2, "Trần Thị Bình", "binh.tran@example.com", "0912345678", "Hợp tác dự án", "Cần kết nối API từ ứng dụng Java Client.", "2026-09-21 14:20:00"));
            contactIdGen.set(2);
            persistContacts();
            return;
        }
        try {
            String content = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim();
            if (content.startsWith("[") && content.endsWith("]")) {
                List<String> items = parseJsonArrayObjects(content);
                int maxId = 0;
                for (String item : items) {
                    int id = parseJsonInt(item, "id", 0);
                    String name = parseJsonString(item, "name");
                    String email = parseJsonString(item, "email");
                    String phone = parseJsonString(item, "phone");
                    String subject = parseJsonString(item, "subject");
                    String message = parseJsonString(item, "message");
                    String status = parseJsonString(item, "status");
                    if (status.isEmpty()) status = "Pending";
                    String createdAt = parseJsonString(item, "createdAt");
                    contacts.add(new ContactEntry(id, name, email, phone, subject, message, status, createdAt));
                    if (id > maxId) maxId = id;
                }
                contactIdGen.set(maxId);
            }
        } catch (Exception e) {
            System.err.println("[DatabaseManager] Lỗi nạp contacts.json: " + e.getMessage());
        }
    }

    private void loadMessages() {
        File file = new File(dataFolder, "chat_messages.json");
        if (!file.exists()) {
            messages.add(new ChatMessage(1, "Hệ Thống", "Mọi người", "Chào mừng bạn đến với Phòng Chat LAN / Máy ảo của Web Server!", "127.0.0.1", "2026-09-25 09:00:00"));
            messages.add(new ChatMessage(2, "Laptop-1", "Mọi người", "Xin chào! Máy 1 đã kết nối mạng thành công.", "192.168.1.10", "2026-09-25 09:02:15"));
            messageIdGen.set(2);
            persistMessages();
            return;
        }
        try {
            String content = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim();
            if (content.startsWith("[") && content.endsWith("]")) {
                List<String> items = parseJsonArrayObjects(content);
                int maxId = 0;
                for (String item : items) {
                    int id = parseJsonInt(item, "id", 0);
                    String sender = parseJsonString(item, "sender");
                    String receiver = parseJsonString(item, "receiver");
                    String msg = parseJsonString(item, "content");
                    String ip = parseJsonString(item, "ipAddress");
                    String time = parseJsonString(item, "timestamp");
                    messages.add(new ChatMessage(id, sender, receiver, msg, ip, time));
                    if (id > maxId) maxId = id;
                }
                messageIdGen.set(maxId);
            }
        } catch (Exception e) {
            System.err.println("[DatabaseManager] Lỗi nạp chat_messages.json: " + e.getMessage());
        }
    }

    private void loadAccounts() {
        File file = new File(dataFolder, "accounts.json");
        if (!file.exists()) {
            accounts.add(new BankAccount("ACC-LAP-A", "Laptop A (Server 1)", 10000000L, "2026-11-01 08:00:00"));
            accounts.add(new BankAccount("ACC-LAP-B", "Laptop B (Server 2)", 5000000L, "2026-11-01 08:00:00"));
            persistAccounts();
            return;
        }
        try {
            String content = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim();
            if (content.startsWith("[") && content.endsWith("]")) {
                List<String> items = parseJsonArrayObjects(content);
                for (String item : items) {
                    String id = parseJsonString(item, "accountId");
                    String owner = parseJsonString(item, "ownerName");
                    long bal = parseJsonLong(item, "balance", 0L);
                    String updated = parseJsonString(item, "updatedAt");
                    if (!id.isEmpty()) {
                        accounts.add(new BankAccount(id, owner, bal, updated));
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[DatabaseManager] Lỗi nạp accounts.json: " + e.getMessage());
        }
    }

    private void loadTransactions() {
        File file = new File(dataFolder, "transactions.json");
        if (!file.exists()) {
            return;
        }
        try {
            String content = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim();
            if (content.startsWith("[") && content.endsWith("]")) {
                List<String> items = parseJsonArrayObjects(content);
                int maxId = 0;
                for (String item : items) {
                    int id = parseJsonInt(item, "id", 0);
                    String txCode = parseJsonString(item, "txCode");
                    String from = parseJsonString(item, "fromAccount");
                    String to = parseJsonString(item, "toAccount");
                    long amount = parseJsonLong(item, "amount", 0L);
                    String msg = parseJsonString(item, "message");
                    String time = parseJsonString(item, "timestamp");
                    boolean synced = "true".equalsIgnoreCase(parseJsonString(item, "isSynced"));
                    transactions.add(new TransactionEntry(id, txCode, from, to, amount, msg, time, synced));
                    if (id > maxId) maxId = id;
                }
                txIdGen.set(maxId);
            }
        } catch (Exception e) {
            System.err.println("[DatabaseManager] Lỗi nạp transactions.json: " + e.getMessage());
        }
    }

    private void loadLogs() {
        File file = new File(dataFolder, "access_logs.json");
        if (!file.exists()) {
            return;
        }
        try {
            String content = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim();
            if (content.startsWith("[") && content.endsWith("]")) {
                List<String> items = parseJsonArrayObjects(content);
                int maxId = 0;
                for (String item : items) {
                    int id = parseJsonInt(item, "id", 0);
                    String ip = parseJsonString(item, "clientIp");
                    String method = parseJsonString(item, "method");
                    String path = parseJsonString(item, "path");
                    int status = parseJsonInt(item, "statusCode", 200);
                    long duration = parseJsonInt(item, "durationMs", 0);
                    String time = parseJsonString(item, "timestamp");
                    logs.add(new AccessLogEntry(id, ip, method, path, status, duration, time));
                    if (id > maxId) maxId = id;
                }
                logIdGen.set(maxId);
            }
        } catch (Exception e) {
            System.err.println("[DatabaseManager] Lỗi nạp access_logs.json: " + e.getMessage());
        }
    }

    public void persistAll() {
        persistContacts();
        persistMessages();
        persistUsers();
        persistLogs();
        persistAccounts();
        persistTransactions();
    }

    private void persistContacts() {
        writeAtomic(new File(dataFolder, "contacts.json"), getAllContactsJson());
    }

    private void persistMessages() {
        writeAtomic(new File(dataFolder, "chat_messages.json"), getRecentMessagesJson(500));
    }

    private void persistAccounts() {
        writeAtomic(new File(dataFolder, "accounts.json"), getAllAccountsJson());
    }

    private void persistTransactions() {
        StringBuilder sb = new StringBuilder("[");
        int start = Math.max(0, transactions.size() - 500);
        for (int i = start; i < transactions.size(); i++) {
            if (i > start) sb.append(",");
            sb.append(transactions.get(i).toJson());
        }
        sb.append("]");
        writeAtomic(new File(dataFolder, "transactions.json"), sb.toString());
    }

    private void persistUsers() {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < users.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(users.get(i).toJson(true));
        }
        sb.append("]");
        writeAtomic(new File(dataFolder, "users.json"), sb.toString());
    }

    private void persistLogs() {
        StringBuilder sb = new StringBuilder("[");
        int start = Math.max(0, logs.size() - 500);
        for (int i = start; i < logs.size(); i++) {
            if (i > start) sb.append(",");
            sb.append(logs.get(i).toJson());
        }
        sb.append("]");
        writeAtomic(new File(dataFolder, "access_logs.json"), sb.toString());
    }

    private void writeAtomic(File targetFile, String content) {
        try {
            File tempFile = new File(targetFile.getParentFile(), targetFile.getName() + ".tmp");
            Files.write(tempFile.toPath(), content.getBytes(StandardCharsets.UTF_8));
            Files.move(tempFile.toPath(), targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            try {
                Files.write(targetFile.toPath(), content.getBytes(StandardCharsets.UTF_8));
            } catch (IOException ex) {
                System.err.println("[DatabaseManager] Lỗi ghi tệp DB " + targetFile.getName() + ": " + ex.getMessage());
            }
        }
    }

    // ==========================================
    // JSON HELPER UTILITIES (Thuần Java, 0 Dependency)
    // ==========================================

    public static String escapeJson(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < ' ') {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    private static List<String> parseJsonArrayObjects(String jsonArray) {
        List<String> list = new ArrayList<>();
        int level = 0;
        int start = -1;
        boolean inQuote = false;
        boolean escape = false;

        for (int i = 0; i < jsonArray.length(); i++) {
            char c = jsonArray.charAt(i);
            if (escape) {
                escape = false;
                continue;
            }
            if (c == '\\') {
                escape = true;
                continue;
            }
            if (c == '"') {
                inQuote = !inQuote;
                continue;
            }
            if (!inQuote) {
                if (c == '{') {
                    if (level == 0) start = i;
                    level++;
                } else if (c == '}') {
                    level--;
                    if (level == 0 && start != -1) {
                        list.add(jsonArray.substring(start, i + 1));
                        start = -1;
                    }
                }
            }
        }
        return list;
    }

    public static String parseJsonString(String json, String field) {
        String pattern = "\"" + field + "\"\\s*:\\s*\"";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = p.matcher(json);
        if (m.find()) {
            int start = m.end();
            StringBuilder val = new StringBuilder();
            boolean escape = false;
            for (int i = start; i < json.length(); i++) {
                char c = json.charAt(i);
                if (escape) {
                    if (c == 'n') val.append('\n');
                    else if (c == 'r') val.append('\r');
                    else if (c == 't') val.append('\t');
                    else val.append(c);
                    escape = false;
                } else if (c == '\\') {
                    escape = true;
                } else if (c == '"') {
                    return val.toString();
                } else {
                    val.append(c);
                }
            }
        }
        return "";
    }

    public static int parseJsonInt(String json, String field, int defaultValue) {
        String pattern = "\"" + field + "\"\\s*:\\s*(-?\\d+)";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = p.matcher(json);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (Exception ignored) {}
        }
        return defaultValue;
    }

    public static long parseJsonLong(String json, String field, long defaultValue) {
        String pattern = "\"" + field + "\"\\s*:\\s*(-?\\d+)";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = p.matcher(json);
        if (m.find()) {
            try {
                return Long.parseLong(m.group(1));
            } catch (Exception ignored) {}
        }
        return defaultValue;
    }

    public static void main(String[] args) {
        System.out.println("[DatabaseManager] Đang đồng bộ dữ liệu chuẩn UTF-8 sang MySQL...");
        DatabaseManager db = DatabaseManager.getInstance();
        db.reloadAllData();
        System.out.println("[DatabaseManager] Hoàn tất! Số liên hệ: " + db.getContactCount() + ", số tin nhắn: " + db.getMessageCount() + ", số users: " + db.getUserCount());
    }
}
