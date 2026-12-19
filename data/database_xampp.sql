-- ==============================================================
-- KỊCH BẢN TẠO CƠ SỞ DỮ LIỆU CHO HỆ THỐNG WEB SERVER (XAMPP / MySQL)
-- Môn học: Lập Trình Mạng
-- Cơ sở dữ liệu: ltm_db
-- ==============================================================

CREATE DATABASE IF NOT EXISTS `ltm_db` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `ltm_db`;

-- 1. Bảng tài khoản người dùng & phân quyền (users)
DROP TABLE IF EXISTS `users`;
CREATE TABLE `users` (
    `id` INT AUTO_INCREMENT PRIMARY KEY,
    `username` VARCHAR(50) NOT NULL UNIQUE,
    `password` VARCHAR(100) NOT NULL,
    `full_name` VARCHAR(100) NOT NULL,
    `role` VARCHAR(20) NOT NULL DEFAULT 'Member',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO `users` (`id`, `username`, `password`, `full_name`, `role`, `created_at`) VALUES
(1, 'admin', '123456', 'Quản Trị Viên (Admin)', 'Admin', '2026-09-01 08:00:00'),
(2, 'user1', '123', 'Sinh Viên Kiểm Thử (user1)', 'Member', '2026-09-01 08:00:00'),
(3, 'laptop1', '123456', 'Người dùng Laptop 1', 'Member', '2026-09-01 08:00:00'),
(4, 'laptop2', '123456', 'Người dùng Laptop 2', 'Member', '2026-09-01 08:00:00'),
(5, 'user', '123456', 'Khách thử nghiệm', 'Guest', '2026-09-01 08:00:00');

-- 2. Bảng lưu danh bạ / liên hệ góp ý (contacts)
DROP TABLE IF EXISTS `contacts`;
CREATE TABLE `contacts` (
    `id` INT AUTO_INCREMENT PRIMARY KEY,
    `name` VARCHAR(100) NOT NULL,
    `email` VARCHAR(100) NOT NULL,
    `phone` VARCHAR(20) NOT NULL,
    `subject` VARCHAR(255) NOT NULL,
    `message` TEXT NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO `contacts` (`id`, `name`, `email`, `phone`, `subject`, `message`, `created_at`) VALUES
(1, 'Nguyễn Văn An', 'an.nguyen@example.com', '0901234567', 'Hỏi đáp LTM', 'Hệ thống Web Server hoạt động rất tốt!', '2026-09-20 10:15:30'),
(2, 'Trần Thị Bình', 'binh.tran@example.com', '0912345678', 'Hợp tác dự án', 'Cần kết nối API từ ứng dụng Java Client.', '2026-09-21 14:20:00');

-- 3. Bảng lưu tin nhắn phòng chat mạng LAN (chat_messages)
DROP TABLE IF EXISTS `chat_messages`;
CREATE TABLE `chat_messages` (
    `id` INT AUTO_INCREMENT PRIMARY KEY,
    `sender` VARCHAR(50) NOT NULL,
    `receiver` VARCHAR(50) NOT NULL DEFAULT 'Mọi người',
    `content` TEXT NOT NULL,
    `ip_address` VARCHAR(50) NOT NULL DEFAULT '127.0.0.1',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO `chat_messages` (`id`, `sender`, `receiver`, `content`, `ip_address`, `created_at`) VALUES
(1, 'Hệ Thống', 'Mọi người', 'Chào mừng bạn đến với Phòng Chat LAN / Máy ảo của Web Server!', '127.0.0.1', '2026-09-25 09:00:00'),
(2, 'Laptop-1', 'Mọi người', 'Xin chào! Máy 1 đã kết nối mạng thành công.', '192.168.1.10', '2026-09-25 09:02:15');

-- 4. Bảng lưu nhật ký truy cập mạng Socket (access_logs)
DROP TABLE IF EXISTS `access_logs`;
CREATE TABLE `access_logs` (
    `id` INT AUTO_INCREMENT PRIMARY KEY,
    `client_address` VARCHAR(100) NOT NULL,
    `method` VARCHAR(10) NOT NULL,
    `path` VARCHAR(255) NOT NULL,
    `status_code` INT NOT NULL,
    `duration_ms` INT NOT NULL DEFAULT 0,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
