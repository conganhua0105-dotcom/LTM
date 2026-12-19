# ĐỒ ÁN LẬP TRÌNH MẠNG: XÂY DỰNG WEB SERVER HTTP THEO MÔ HÌNH CLIENT – SERVER

Dự án này hiện thực một **Web Server hoàn chỉnh** sử dụng giao thức **HTTP/1.1** trên nền tảng **TCP Socket thuần** theo mô hình **Client – Server**, hỗ trợ cơ chế đa luồng (**Multi-threading / ThreadPool**) để phục vụ đồng thời nhiều Client mà không gây nghẽn. Dự án bao gồm cả máy chủ (**Server**), ứng dụng kiểm thử (**Client Socket**) và giao diện web tĩnh (**Web Dashboard**).

---

## 1. Cấu Trúc Thư Mục Dự Án

```
d:/Hua Cong An/LTM/
├── src/
│   ├── server/                      # Mã nguồn phía Server
│   │   ├── HttpServer.java          # Lớp chính khởi động ServerSocket, quản lý ThreadPool
│   │   ├── HttpServerGui.java       # Giao diện đồ họa Quản trị (Desktop GUI Java Swing)
│   │   ├── ClientHandler.java       # Worker thread xử lý HTTP Request của từng kết nối
│   │   ├── HttpRequest.java         # Parser phân tích cú pháp HTTP Request (RFC 7230)
│   │   ├── HttpResponse.java        # Builder định dạng và gửi HTTP Response chuẩn
│   │   ├── HttpStatus.java          # Enum các mã trạng thái HTTP (200, 201, 302, 400, 401, 404, 500)
│   │   ├── MimeTypes.java           # Quản lý ánh xạ định dạng file sang Content-Type
│   │   ├── SessionManager.java      # Quản lý phiên làm việc & Cookie người dùng
│   │   └── ServerLogListener.java   # Interface lắng nghe sự kiện Server cho GUI
│   └── client/                      # Mã nguồn phía Client
│       └── HttpClientApp.java       # Ứng dụng Client kết nối TCP Socket thuần có menu tương tác
├── www/                             # Thư mục chứa tài nguyên Web tĩnh (Web Root)
│   ├── index.html                   # Trang chủ hiển thị Dashboard kiểm thử trực quan
│   ├── files.html                   # Quản lý & Tải tệp lên/xuống (File Manager)
│   ├── login.html                   # Đăng nhập Quản trị viên (Authentication)
│   ├── admin.html                   # Trang quản trị bảo vệ bằng Session Cookie
│   ├── about.html                   # Trang giới thiệu kiến trúc Client-Server
│   ├── 404.html                     # Trang báo lỗi 404 Not Found tùy biến
│   ├── uploads/                     # Thư mục lưu trữ các tệp tải lên
│   ├── css/
│   │   └── style.css                # CSS thiết kế giao diện hiện đại
│   ├── js/
│   │   └── app.js                   # JavaScript xử lý gửi GET / POST ngầm (Fetch API)
│   └── images/
│       └── logo.svg                 # Ảnh demo định dạng vector/nhị phân
├── bin/                             # Thư mục chứa file bytecode sau khi biên dịch (.class)
├── compile.bat                      # Kịch bản biên dịch toàn bộ dự án
├── run-server.bat                   # Kịch bản khởi chạy Web Server (Console)
├── run-server-gui.bat               # Kịch bản khởi chạy Web Server (Giao diện đồ họa GUI)
├── run-client.bat                   # Kịch bản khởi chạy HTTP Client Socket
├── BAO_CAO_DO_AN_LTM.md             # Báo cáo đồ án hoàn chỉnh chuẩn học thuật
└── README.md                        # Hướng dẫn nhanh dự án
```

---

## 2. Kiến Trúc & Nguyên Lý Hoạt Động (Mô hình Client – Server)

### Sơ Đồ Kiến Trúc

```
        +-------------------------------------------------------+
        |                 CLIENTS TẦNG ỨNG DỤNG                 |
        |  [ Trình duyệt Web ]        [ HttpClientApp (Socket) ]|
        +-------------------------------------------------------+
                         |                       |
                         |  Gửi HTTP Request     |
                         | (GET / POST / HEAD)   |
                         v                       v
        +-------------------------------------------------------+
        |             TẦNG VẬN CHUYỂN: TCP / IP                 |
        |             Kết nối Socket: IP:8080                   |
        +-------------------------------------------------------+
                                    |
                                    v
        +-------------------------------------------------------+
        |                 HTTP WEB SERVER                       |
        |  1. ServerSocket (port 8080) lắng nghe accept()       |
        |  2. ExecutorService (ThreadPool 50 Workers)           |
        |  3. ClientHandler:                                    |
        |     - Parse HttpRequest (Method, Path, Headers, Body) |
        |     - Kiểm tra bảo mật (Chống Path Traversal)         |
        |     - Phân loại tài nguyên (File tĩnh / Dynamic API)   |
        |     - Đóng gói HttpResponse (Status, Headers, Content)|
        |     - Ghi dữ liệu nhị phân/text ra Socket OutputStream|
        |     - Ghi chép nhật ký (Logging) & Đóng Socket        |
        +-------------------------------------------------------+
```

### Các Đặc Điểm Kỹ Thuật Nổi Bật

1. **Xử lý Đa Luồng (Multi-threading):** Sử dụng `java.util.concurrent.ExecutorService` (Fixed ThreadPool 50 luồng) cho phép Server tiếp nhận đồng thời nhiều request mà không bị block I/O.
2. **Tuân thủ Chuẩn HTTP (RFC 2616 / RFC 7230):**
   - Hỗ trợ các phương thức: `GET`, `POST`, `HEAD`.
   - Phản hồi đúng các mã trạng thái: `200 OK`, `201 Created`, `400 Bad Request`, `404 Not Found`, `405 Method Not Allowed`, `500 Internal Server Error`.
   - Đầy đủ HTTP Headers: `Date` (chuẩn RFC 1123), `Server`, `Content-Type`, `Content-Length`, `Connection: close`.
3. **Phục vụ Đa Dạng MIME Types:** Tự động phát hiện và gán đúng Header `Content-Type` cho file HTML, CSS, JavaScript, JSON, SVG, PNG, JPG, Text,...
4. **Xử lý Dữ liệu Nhị phân (Binary Safe):** Đọc và ghi file bằng byte array (`Files.readAllBytes` và `OutputStream.write`), đảm bảo file ảnh, font hay file văn bản không bị lỗi font hoặc hỏng định dạng.
5. **An Toàn & Bảo Mật (Path Traversal Protection):** Kiểm tra chuẩn hóa đường dẫn (`Path.normalize()`) ngăn chặn tấn công truy xuất tệp trái phép ngoài thư mục `www/` (ví dụ `../../Windows/System32`).
6. **Tắt Server An Toàn (Graceful Shutdown):** Tích hợp `ShutdownHook` (khi nhấn `Ctrl + C`) để đóng `ServerSocket` và giải phóng `ThreadPool`.

---

## 3. Hướng Dẫn Biên Dịch & Chạy Ứng Dụng

### Cách 1: Sử dụng các file Script `.bat` (Tiện lợi nhất trên Windows)

1. **Biên dịch:** Nhấp đúp chuột vào file `compile.bat`.
2. **Chạy Server:** Nhấp đúp chuột vào file `run-server.bat`. Server sẽ khởi chạy trên cổng **8080**.
3. **Chạy Client:** Nhấp đúp chuột vào file `run-client.bat` để mở màn hình console tương tác với Server.

---

### Cách 2: Sử dụng Dòng lệnh (Terminal / PowerShell / CMD)

#### Bước 1: Biên dịch mã nguồn Java
```powershell
javac -encoding UTF-8 -d bin src\server\*.java src\client\*.java
```

#### Bước 2: Khởi động Web Server
```powershell
# Chạy với cổng mặc định 8080 và thư mục www
java -cp bin server.HttpServer

# Hoặc truyền cổng tùy ý (ví dụ cổng 9000):
java -cp bin server.HttpServer 9000 www
```

#### Bước 3: Khởi động HTTP Client Socket
Mở một cửa sổ Terminal mới:
```powershell
# Chế độ tương tác Menu
java -cp bin client.HttpClientApp localhost 8080

# Chế độ gửi nhanh 1 lệnh:
java -cp bin client.HttpClientApp localhost 8080 GET /
java -cp bin client.HttpClientApp localhost 8080 GET /api/time
java -cp bin client.HttpClientApp localhost 8080 POST /api/contact '{"name":"Nguyen Van A"}'
```

---

## 4. Các Kịch Bản Kiểm Thử (Testing & Demo)

### Kịch bản 1: Kiểm thử qua Trình duyệt Web (Browser)
Mở trình duyệt (Chrome, Microsoft Edge, Firefox) và truy cập các liên kết:
- **Trang chủ Dashboard:** `http://localhost:8080/`
- **Trang thông tin kiến trúc:** `http://localhost:8080/about.html`
- **API thời gian thực (JSON):** `http://localhost:8080/api/time`
- **API thông tin máy chủ (JSON):** `http://localhost:8080/api/info`
- **Kiểm thử lỗi 404:** `http://localhost:8080/trang-khong-ton-tai`
- **Kiểm thử POST:** Trên trang chủ có sẵn form nhập "Họ tên" và "Thông điệp", khi nhấn gửi sẽ kích hoạt HTTP POST lên Server và nhận kết quả phản hồi `201 Created` ngay lập tức.

---

### Kịch bản 2: Kiểm thử bằng Ứng dụng Client Socket (`HttpClientApp`)
Chương trình cung cấp giao diện Menu trực quan bằng tiếng Việt:
```
========================================================
       HTTP CLIENT (SỬ DỤNG TCP SOCKET THUẦN)
       Kết nối tới Server: localhost:8080
========================================================
  1. GET  /            (Lấy Trang chủ index.html)
  2. GET  /about.html  (Lấy Trang giới thiệu)
  3. GET  /api/time    (Lấy dữ liệu JSON giờ hệ thống)
  4. GET  /api/info    (Lấy thông tin Server)
  5. GET  /not-found   (Kiểm thử mã lỗi 404 Not Found)
  6. HEAD /            (Chỉ lấy HTTP Headers của trang chủ)
  7. POST /api/contact (Gửi dữ liệu JSON lên Server)
  8. Tùy chỉnh (Nhập Method, Path và Body theo ý bạn)
  0. Thoát chương trình
========================================================
```

#### Ví dụ Output khi Client gửi GET `/api/time`:
```http
>>> [ĐÃ GỬI REQUEST]:
GET /api/time HTTP/1.1
Host: localhost:8080
User-Agent: CustomJavaSocketClient/1.0 (LTM-Client)
Accept: */*
Connection: close

<<< [PHẢN HỒI TỪ SERVER]:
-> STATUS LINE: HTTP/1.1 200 OK
   Date: Sat, 26 Sep 2026 12:20:57 GMT
   Server: Java-Custom-WebServer/1.0 (LTM-Client-Server)
   Connection: close
   Content-Type: application/json; charset=UTF-8
   Content-Length: 98
--- [BẮT ĐẦU NỘI DUNG BODY] ---
{
  "status": "success",
  "serverTime": "2026-09-26 19:20:57",
  "timezone": "Asia/Ho_Chi_Minh"
}
<<< Hoàn tất nhận phản hồi trong 54 ms
```

#### Ví dụ Output tại Console Server:
```
[2026-09-26 19:20:44] [REQUEST ] [127.0.0.1:63986] GET /
[2026-09-26 19:20:44] [RESPONSE] [127.0.0.1:63986] 200 OK (4862 bytes, 34 ms)
[2026-09-26 19:20:57] [REQUEST ] [127.0.0.1:63987] GET /api/time
[2026-09-26 19:20:57] [RESPONSE] [127.0.0.1:63987] 200 OK (98 bytes, 4 ms)
[2026-09-26 19:21:32] [REQUEST ] [127.0.0.1:63988] POST /api/contact [Body: 35 bytes]
  ==> [POST DATA RECEIVED]: {"sender":"Student","message":"Test POST socket"}
[2026-09-26 19:21:32] [RESPONSE] [127.0.0.1:63988] 201 Created (210 bytes, 6 ms)
[2026-09-26 19:21:43] [REQUEST ] [127.0.0.1:63989] HEAD /
[2026-09-26 19:21:43] [RESPONSE] [127.0.0.1:63989] 200 OK (4862 bytes, 3 ms)
[2026-09-26 19:21:53] [REQUEST ] [127.0.0.1:52934] GET /trang-khong-ton-tai
[2026-09-26 19:21:53] [RESPONSE] [127.0.0.1:52934] 404 Not Found (994 bytes, 2 ms)
```

---

## 5. Đánh Giá & Kết Luận

- Hệ thống đáp ứng toàn diện yêu cầu xây dựng Web Server theo mô hình **Client – Server** môn Lập trình mạng.
- Sử dụng đúng các công nghệ mạng cốt lõi: **TCP Socket (`ServerSocket`, `Socket`)**, xử lý xâu giao thức HTTP chuẩn, phân luồng đa nhiệm (`ThreadPool`).
- Cung cấp đầy đủ cả hai phía: **Server** lắng nghe phục vụ và **Client** gửi nhận dữ liệu, phục vụ tốt cho việc chạy thử nghiệm, thuyết trình hoặc làm báo cáo đồ án.
