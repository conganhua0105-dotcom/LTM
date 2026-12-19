# HƯỚNG DẪN CHI TIẾT: CẤU HÌNH 2 MÁY ẢO / 2 LAPTOP ĐỂ CHẠY WEB SERVER, LƯU CƠ SỞ DỮ LIỆU & CHAT QUA LẠI

> **Đồ án môn học:** Lập Trình Mạng (LTM)  
> **Kiến trúc:** Mô hình Client – Server trên nền tảng Java Socket thuần, Đa luồng (ThreadPool), Cơ sở dữ liệu nhúng (JSON Engine), Hỗ trợ HTTP/1.1 và Phòng Chat Mạng Real-Time.

---

## MỤC LỤC
1. [Tổng Quan Kiến Trúc Đã Nâng Cấp Hoàn Chỉnh](#1-tổng-quan-kiến-trúc-đã-nâng-cấp-hoàn-chỉnh)
2. [Cấu Hình Mạng Cho 2 Laptop / 2 Máy Ảo Để Nhìn Thấy Nhau](#2-cấu-hình-mạng-cho-2-laptop--2-máy-ảo-để-nhìn-thấy-nhau)
   - [Cách 1: Hai Laptop thật kết nối cùng mạng WiFi / Cáp LAN (Dễ nhất & Thực tế nhất)](#cách-1-hai-laptop-thật-kết-nối-cùng-mạng-wifi--cáp-lan)
   - [Cách 2: Hai Máy ảo trên 2 Laptop (VirtualBox / VMware)](#cách-2-hai-máy-ảo-trên-2-laptop)
   - [Cách 3: Hai Máy ảo trên cùng 1 Laptop](#cách-3-hai-máy-ảo-trên-cùng-1-laptop)
3. [Xử Lý Tường Lửa (Firewall) - Bước Quyết Định Tránh Lỗi Không Kết Nối Được](#3-xử-lý-tường-lửa-firewall)
4. [Các Bước Khởi Chạy Và Thực Hiện Thử Nghiệm](#4-các-bước-khởi-chạy-và-thực-hiện-thử-nghiệm)
5. [Kịch Bản Demo 5 Bước Hoàn Chỉnh Thuyết Phục Thầy Giáo](#5-kịch-bản-demo-5-bước-hoàn-chỉnh-thuyết-phục-thầy-giáo)
6. [Bảng Đối Chiếu 100% Yêu Cầu Theo Đề Cương Môn Học](#6-bảng-đối-chiếu-100-yêu-cầu-theo-đề-cương-môn-học)

---

## 1. TỔNG QUAN KIẾN TRÚC ĐÃ NÂNG CẤP HOÀN CHỈNH

Hệ thống đã được bổ sung toàn diện để giải quyết triệt để lời nhận xét của thầy:
* **Cơ sở dữ liệu bền vững (Database Engine):** Tích hợp lớp `DatabaseManager.java` tự động tạo và quản lý thư mục `data/` với 4 bảng dữ liệu:
  1. `contacts.json`: Lưu danh sách liên hệ khách hàng gửi qua form hoặc API `POST /api/contact`.
  2. `chat_messages.json`: Lưu lịch sử tin nhắn phòng chat qua lại giữa 2 máy.
  3. `users.json`: Quản lý tài khoản đăng nhập (admin, laptop1, laptop2).
  4. `access_logs.json`: Ghi vết toàn bộ các kết nối từ Client.
* **Giao diện Server GUI (`HttpServerGui.java`):**
  - Khắc phục hoàn toàn lỗi chữ trạng thái bị che khuất (sử dụng bố cục 2 hàng rõ nét với Badge nổi bật).
  - Cho phép cấu hình chọn địa chỉ IP lắng nghe: `0.0.0.0` (mọi card mạng), IP mạng LAN, hoặc `127.0.0.1`.
  - Bổ sung Tab **"3. Cơ Sở Dữ Liệu (Database)"** trực tiếp trên giao diện để quản lý dữ liệu mà không cần phần mềm bên ngoài.
* **Giao diện Client GUI (`HttpClientGui.java`):**
  - Mở bằng file `run-client-gui.bat`.
  - Có tab gửi request HTTP tùy biến, tab **Phòng Chat Real-time**, và tab **Chạy Kiểm Thử Tự Động (Auto-Test Suite)** với tỷ lệ 100% Passed.
* **Phòng Chat Mạng Web (`www/chat.html`):**
  - Giao diện chat trực tuyến thời gian thực (Polling 1.5s) để 2 máy / máy ảo chat qua lại cực kỳ mượt mà.

---

## 2. CẤU HÌNH MẠNG CHO 2 LAPTOP / 2 MÁY ẢO ĐỂ NHÌN THẤY NHAU

### Cách 1: Hai Laptop thật kết nối cùng mạng WiFi / Cáp LAN
> **Khuyên dùng:** Đây là cách chuẩn nhất khi mang 2 máy lên lớp demo cho thầy.

1. Kết nối cả 2 Laptop vào **cùng một mạng WiFi** (hoặc Laptop 1 bật tính năng **Mobile Hotspot** phát WiFi, Laptop 2 bắt vào).
2. **Trên Laptop 1 (Máy chạy Web Server):**
   - Mở PowerShell / CMD, gõ:
     ```powershell
     ipconfig
     ```
   - Tìm dòng **IPv4 Address** của card mạng Wi-Fi (ví dụ: `192.168.1.15`).
3. **Trên Laptop 2 (Máy Client):**
   - Mở PowerShell / CMD, kiểm tra xem 2 máy đã thông nhau chưa bằng lệnh `ping`:
     ```powershell
     ping 192.168.1.15
     ```
   - Nếu thấy xuất hiện `Reply from 192.168.1.15: bytes=32 time=... TTL=...` là 2 máy đã kết nối thông suốt!

---

### Cách 2: Hai Máy ảo trên 2 Laptop (VirtualBox hoặc VMware)
Nếu thầy yêu cầu bắt buộc chạy bên trong máy ảo:

#### Trên phần mềm Oracle VirtualBox:
1. Mở VirtualBox -> Chọn Máy ảo -> Bấm **Settings** (Cài đặt) -> Chọn mục **Network** (Mạng).
2. Tại **Adapter 1**:
   - Mục **Attached to:** Đổi từ `NAT` sang **`Bridged Adapter`** (Bộ chuyển đổi bắc cầu).
   - Mục **Name:** Chọn đúng tên card mạng WiFi hoặc LAN thật của Laptop bạn đang dùng để vào mạng.
   - Bấm **OK**.
3. Khởi động máy ảo lên:
   - Trên Windows: Mở CMD gõ `ipconfig`.
   - Trên Linux/Ubuntu: Mở Terminal gõ `ip a` hoặc `ifconfig`.
   - Bạn sẽ thấy máy ảo nhận được một địa chỉ IP cùng dải mạng với Router WiFi (ví dụ: `192.168.1.x`).
4. Lặp lại bước trên cho Máy ảo ở Laptop 2. Hai máy ảo giờ đây hoạt động độc lập như hai thiết bị thật trong cùng mạng LAN và có thể ping qua lại!

#### Trên phần mềm VMware Workstation:
1. Mở VMware -> Bấm chuột phải vào máy ảo -> Chọn **Settings**.
2. Chọn **Network Adapter** -> Tích chọn **Bridged: Connected directly to the physical network**.
3. Tích thêm ô **Replicate physical network connection state** -> Bấm **OK**.

---

### Cách 3: Hai Máy ảo trên cùng 1 Laptop
Nếu bạn chỉ có 1 laptop và muốn bật 2 máy ảo:
1. Chọn card mạng của cả 2 máy ảo là **Host-Only Adapter** (chọn cùng VirtualBox Host-Only Ethernet Adapter), hoặc chọn **Internal Network** và đặt cùng tên (ví dụ: `lan_ltm`).
2. Gán IP tĩnh cho 2 máy:
   - Máy ảo 1 (Server): `192.168.56.10`, Subnet mask `255.255.255.0`
   - Máy ảo 2 (Client): `192.168.56.20`, Subnet mask `255.255.255.0`

---

## 3. XỬ LÝ TƯỜNG LỬA (FIREWALL)
> ⚠️ **LƯU Ý QUAN TRỌNG NHẤT:** 99% trường hợp không kết nối được giữa 2 máy là do Tường lửa Windows chặn cổng vào!

### Cách xử lý nhanh nhất khi demo:
Trên **Laptop 1 (Máy chạy Server)**:
1. Bấm phím `Windows`, gõ tìm kiếm: **Windows Defender Firewall** (hoặc mở Control Panel).
2. Chọn mục **Turn Windows Defender Firewall on or off** ở cột bên trái.
3. Tạm thời tích chọn **Turn off Windows Defender Firewall** cho cả Private và Public network trong lúc demo với thầy -> Bấm **OK**.
*(Sau khi demo xong có thể bật lại).*

### Hoặc mở riêng Port 8080 (Không cần tắt toàn bộ firewall):
Mở PowerShell bằng quyền Administrator trên Laptop 1 và chạy lệnh sau:
```powershell
New-NetFirewallRule -DisplayName "Cho Phep Web Server LTM" -Direction Inbound -LocalPort 8080 -Protocol TCP -Action Allow
```

---

## 4. CÁC BƯỚC KHỞI CHẠY VÀ THỰC HIỆN THỬ NGHIỆM

### Bước 1: Khởi động Server trên Laptop 1
Bạn có thể chọn 1 trong 2 cách:
* **Cách 1 (Giao diện đồ họa GUI - Khuyên dùng):**
  Nhấp đúp chuột vào file:
  ```
  run-server-gui.bat
  ```
  - Tại ô **IP Lắng nghe**, chọn `0.0.0.0 (Mọi card mạng - 2 Laptop/Máy ảo)`.
  - Cổng giữ nguyên: `8080`.
  - Bấm nút **[Khởi Động Server]** (Nút màu xanh lá).
  - Trạng thái trên góc phải sẽ chuyển sang màu xanh: `● TRẠNG THÁI: ĐANG CHẠY (PORT 8080)`.

* **Cách 2 (Chạy Console Terminal):**
  Nhấp đúp chuột vào file `run-server.bat`.

---

### Bước 2: Kết nối từ Laptop 2 / Máy ảo 2

#### 1. Dùng Trình Duyệt Web (Chrome / Edge / Firefox) trên Laptop 2:
Mở trình duyệt trên Laptop 2 và truy cập các địa chỉ sau (thay `192.168.1.15` bằng IP thật của Laptop 1):
* **Trang chủ & Thử nghiệm API:** `http://192.168.1.15:8080/`
* **Phòng Chat Mạng Real-Time:** `http://192.168.1.15:8080/chat.html`
* **Trang Quản trị & Cơ sở dữ liệu:** `http://192.168.1.15:8080/admin.html`
* **Trang Quản lý tệp tin (Upload/Download):** `http://192.168.1.15:8080/files.html`

#### 2. Dùng Giao Diện Client GUI trên Laptop 2:
Chạy file:
```
run-client-gui.bat
```
- Nhập IP của Laptop 1 (ví dụ `192.168.1.15`) và Port `8080`.
- Bấm nút **[Kiểm Tra Kết Nối (Ping)]** -> Đèn báo chuyển màu xanh `● ĐÃ KẾT NỐI`.

#### 3. Dùng Client Terminal Socket trên Laptop 2:
Mở CMD gõ:
```powershell
java -cp bin client.HttpClientApp 192.168.1.15 8080
```

---

## 5. KỊCH BẢN DEMO 5 BƯỚC HOÀN CHỈNH THUYẾT PHỤC THẦY GIÁO

Khi thầy yêu cầu kiểm tra bài tập lớn, bạn trình bày theo 5 bước logic sau:

### 🟢 Bước 1: Chứng minh khả năng lắng nghe và kết nối TCP Socket đa máy
1. Mở **Server GUI** trên Laptop 1, chỉ cho thầy thấy IP `0.0.0.0` và cổng `8080` đang lắng nghe.
2. Trên Laptop 2, mở **Client GUI**, bấm nút **"Kiểm Tra Kết Nối (Ping)"**.
3. Màn hình Client báo độ trễ mạng (ví dụ: `3 ms`), trên Server GUI xuất hiện dòng log ghi nhận địa chỉ IP của Laptop 2.

### 🟢 Bước 2: Chạy Bộ Kiểm Thử Tự Động (Auto-Test Suite) theo đề cương
1. Trên Client GUI, chuyển sang Tab **"3. Bộ Kiểm Thử Tự Động"**.
2. Bấm nút **[CHẠY TOÀN BỘ KIỂM THỬ (RUN ALL)]**.
3. Bảng kết quả sẽ tự động gửi và kiểm tra lần lượt 9 ca kiểm thử:
   - `GET /` -> 200 OK
   - `GET /about.html` -> 200 OK
   - `GET /api/time` -> 200 OK
   - `GET /api/info` -> 200 OK
   - `GET /api/contacts` -> 200 OK
   - `POST /api/contact` -> 201 Created
   - `GET /not-found` -> 404 Not Found (Xử lý tài nguyên không tồn tại)
   - `HEAD /` -> 200 OK (Chỉ nhận Header, không nhận Body)
   - `PUT /` -> 405 Method Not Allowed (Phương thức không hỗ trợ)
4. Tỷ lệ thành công đạt **100% PASSED**!

### 🟢 Bước 3: Chứng minh tính năng Cơ Sở Dữ Liệu (Database CRUD)
1. Trên Laptop 2, mở trình duyệt vào `http://<IP_SERVER>:8080/`.
2. Kéo xuống mục **"3. Quản Lý Cơ Sở Dữ Liệu"**:
   - Nhập Họ tên: `Phan Văn Nam`, Email: `nam@example.com`, Lời nhắn: `Thử nghiệm lưu CSDL`.
   - Bấm nút **[Lưu Vào Cơ Sở Dữ Liệu]**.
3. Ngay lập tức, bảng danh sách phía dưới xuất hiện bản ghi mới với ID tự tăng!
4. Quay sang **Laptop 1 (Server GUI)**:
   - Vào Tab **"3. Cơ Sở Dữ Liệu (Database)"** -> Bấm **[Làm Mới Dữ Liệu CSDL]** -> Thấy ngay bản ghi `Phan Văn Nam` vừa được thêm!
   - Thử bấm nút **[Xóa Liên Hệ Chọn]** để minh họa thao tác DELETE trên CSDL.
5. Mở thư mục `data/contacts.json` trên máy tính để chứng minh dữ liệu được lưu bền vững vào đĩa cứng (kể cả khi tắt máy chủ bật lại vẫn còn nguyên).

### 🟢 Bước 4: Demo Phòng Chat Trực Tuyến giữa 2 Laptop / Máy ảo
1. Trên Laptop 1: Mở trình duyệt vào `http://localhost:8080/chat.html` (Đặt tên: `Laptop-1`).
2. Trên Laptop 2: Mở trình duyệt vào `http://192.168.1.15:8080/chat.html` (Đặt tên: `Laptop-2`).
3. Laptop 1 gõ: *"Xin chào từ Laptop 1!"* -> Bấm Gửi.
4. Laptop 2 lập tức hiển thị tin nhắn của Laptop 1 kèm địa chỉ IP và thời gian thực!
5. Laptop 2 nhắn lại: *"Laptop 2 đã nhận được gói tin Socket an toàn!"*.
6. Toàn bộ tin nhắn được lưu trữ tự động vào bảng CSDL `chat_messages.json`.

### 🟢 Bước 5: Demo Phân Quyền Quản Trị & Cookie Session
1. Thử truy cập thẳng vào `http://<IP_SERVER>:8080/admin.html` khi chưa đăng nhập -> Server tự động trả về `302 Redirect` chuyển hướng về `login.html`.
2. Nhập tài khoản: `admin` / Mật khẩu: `123456`.
3. Đăng nhập thành công -> Server cấp `Cookie: session_id` -> Vào được trang Admin hiển thị danh sách người dùng trong CSDL và nhật ký lịch sử `access_logs`.

---

## 6. BẢNG ĐỐI CHIẾU 100% YÊU CẦU THEO ĐỀ CƯƠNG MÔN HỌC

| STT | Yêu cầu theo đề cương của Thầy | Hiện thực trong mã nguồn | File triển khai |
|:---:|:---|:---|:---|
| **I.1** | Khởi động Server, cấu hình IP/Port, kiểm tra Web Root, ghi log | `HttpServer.java`, `HttpServerGui.java` | `src/server/` |
| **I.2** | Kết nối TCP Socket, đa luồng ThreadPool 50 workers, xử lý độc lập | `ServerSocket`, `threadPool.submit(new ClientHandler(...))` | `HttpServer.java` |
| **I.3** | Phân tích HTTP Method, URL, Version, Header, Body; hỗ trợ GET, POST, HEAD | `HttpRequest.parse()` | `HttpRequest.java` |
| **I.4** | HTTP Status Code: 200, 400, 404, 405, 500, Content-Type, RFC 7230 | `HttpResponse.java`, `HttpStatus.java` | `HttpResponse.java` |
| **I.5** | Quản lý tài nguyên HTML, CSS, JS, hình ảnh, chống Path Traversal | `Files.readAllBytes()`, `MimeTypes.java` | `ClientHandler.java` |
| **I.6** | Các API `/api/time`, `/api/info`, `/api/contact` và **CƠ SỞ DỮ LIỆU** | `DatabaseManager.java` (CRUD contacts, messages, users, logs) | `data/*.json` |
| **II.1** | Client: cấu hình IP, Port, kết nối TCP, kiểm tra trạng thái | `HttpClientApp.testConnection()`, GUI Ping | `HttpClientApp.java` |
| **II.2** | Client: Gửi GET, POST, HEAD, Custom Path | Menu lựa chọn 1-13 & Giao diện GUI Inspector | `HttpClientGui.java` |
| **II.3** | Client: Hiển thị Status Code, Headers, Body, thông báo lỗi | Phân tích dòng phản hồi & Tô màu mã lỗi | `HttpClientGui.java` |
| **II.4** | Client: Kiểm thử các URL `/`, `/about.html`, `/api/time`, `/api/info`, `/api/contact`, `/not-found` | Chức năng `runFullTestSuite()` tự động | `HttpClientApp.java` |
| **III** | Kiểm thử mạng: 2 máy thật, 2 máy ảo, cùng LAN, sai IP, sai Port, nhiều client | Kịch bản mạng LAN & Bridged Adapter | Tài liệu này |
| **IV** | Giao diện giám sát: Trạng thái, IP/Port, số Client, Request table, Console log | Bảng điều khiển Swing không bị che khuất | `HttpServerGui.java` |
