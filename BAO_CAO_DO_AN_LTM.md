# BÁO CÁO BÀI TẬP LỚN / ĐỒ ÁN MÔN HỌC: LẬP TRÌNH MẠNG
## ĐỀ TÀI: XÂY DỰNG WEB SERVER SỬ DỤNG GIAO THỨC HTTP THEO MÔ HÌNH CLIENT – SERVER

* **Học phần:** Lập Trình Mạng (Network Programming)
* **Sinh viên thực hiện:** Nguyễn Hữu An
* **Nền tảng phát triển:** Java Socket (TCP/IP), Java Swing GUI, Web Frontend (HTML5/CSS3/JavaScript)
* **Thư mục dự án:** `D:\Hua Cong An\LTM`

---

# MỤC LỤC

1. [CHƯƠNG 1: GIỚI THIỆU & TỔNG QUAN ĐỀ TÀI](#chương-1-giới-thiệu--tổng-quan-đề-tài)
2. [CHƯƠNG 2: CƠ SỞ LÝ THUYẾT MẠNG MÁY TÍNH](#chương-2-cơ-sở-lý-thuyết-mạng-máy-tính)
3. [CHƯƠNG 3: PHÂN TÍCH & THIẾT KẾ HỆ THỐNG](#chương-3-phân-tích--thiết-kế-hệ-thống)
4. [CHƯƠNG 4: HIỆN THỰC & CÀI ĐẶT MÃ NGUỒN](#chương-4-hiện-thực--cài-đặt-mã-nguồn)
5. [CHƯƠNG 5: KỊCH BẢN THỬ NGHIỆM & KẾT QUẢ](#chương-5-kịch-bản-thử-nghiệm--kết-quả)
6. [CHƯƠNG 6: KẾT LUẬN & HƯỚNG PHÁT TRIỂN](#chương-6-kết-luận--hướng-phát-triển)

---

# CHƯƠNG 1: GIỚI THIỆU & TỔNG QUAN ĐỀ TÀI

### 1.1. Đặt vấn đề
Trong kỷ nguyên số, World Wide Web (WWW) đã trở thành hạ tầng thông tin không thể thiếu. Mọi ứng dụng hiện đại từ mạng xã hội, thương mại điện tử đến các dịch vụ đám mây đều vận hành dựa trên nền tảng của giao thức HTTP và mô hình Client – Server.

Tuy nhiên, các lập trình viên hiện nay thường chỉ tiếp cận các Web Server ở tầng cao thông qua các framework dựng sẵn (như Spring Boot, Node.js Express, Python Flask/Django) mà không nắm rõ cơ chế vận hành bên dưới tầng giao vận (Transport Layer) và cách các dòng byte được đóng gói, truyền nhận và phân giải ra sao. Việc tự tay xây dựng một Web Server từ con số 0 bằng Socket thuần là phương pháp hiệu quả nhất để làm chủ bản chất kiến trúc mạng.

### 1.2. Mục tiêu đề tài
* **Về mặt lý thuyết:** Nắm vững cơ chế hoạt động của ngăn xếp giao thức TCP/IP, quá trình bắt tay 3 bước, cấu trúc bức điện HTTP/1.1 (RFC 7230) và kỹ thuật lập trình đa luồng (Multi-threading).
* **Về mặt kỹ thuật:** Hiện thực một máy chủ Web hoàn chỉnh hỗ trợ:
  * Lắng nghe và tiếp nhận kết nối qua cổng TCP bằng `ServerSocket`.
  * Phục vụ đồng thời nhiều Client bằng mô hình ThreadPool (50 luồng).
  * Xử lý các phương thức HTTP tiêu chuẩn: `GET`, `POST`, `HEAD`, `DELETE`.
  * Phục vụ tài nguyên tĩnh đa dạng MIME Types (HTML, CSS, JS, Ảnh SVG/PNG/JPG/ICO, Văn bản, PDF).
  * Xử lý dữ liệu form và JSON gửi lên máy chủ (kèm xử lý an toàn mã hóa UTF-8 tiếng Việt).
  * Tính năng nâng cao: Quản lý tải tệp lên/xuống (File Upload & Download).
  * Tính năng bảo mật: Xác thực tài khoản quản trị (Authentication) qua cơ chế HTTP Session Cookie và chống tấn công duyệt thư mục trái phép (Directory Traversal).
  * Cung cấp 2 hình thức quản trị: Màn hình Console và Giao diện đồ họa (GUI Java Swing).
  * Xây dựng chương trình Client kiểm thử bằng Socket thuần độc lập với trình duyệt.

---

# CHƯƠNG 2: CƠ SỞ LÝ THUYẾT MẠNG MÁY TÍNH

### 2.1. Mô hình Client – Server
Mô hình Khách – Chủ (Client – Server) là kiến trúc mạng phân tán phân chia nhiệm vụ giữa hai thực thể:
* **Client (Bên yêu cầu):** Khởi tạo kết nối, định dạng bức thư theo chuẩn quy định và gửi yêu cầu (Request).
* **Server (Bên phục vụ):** Mở cổng dịch vụ lắng nghe liên tục, tiếp nhận yêu cầu, xử lý và gửi phản hồi (Response) tương ứng.

### 2.2. Tầng Giao vận (Transport Layer) & Giao thức TCP/IP
* **Địa chỉ IP & Port:** Mỗi máy tính được định danh bởi địa chỉ IP (ví dụ `127.0.0.1` - Localhost). Mỗi ứng dụng trên máy mở một số hiệu cổng (Port) duy nhất để phân biệt tiến trình (trong đồ án này sử dụng Port mặc định `8080`).
* **Socket:** Là điểm cuối (Endpoint) của kênh truyền thông hai chiều giữa 2 tiến trình trên mạng, được xác định bởi cặp `(IP, Port)`.
* **Giao thức TCP (Transmission Control Protocol):** Đảm bảo truyền dữ liệu tin cậy, không mất mát và đúng thứ tự thông qua cơ chế **Bắt tay 3 bước (3-Way Handshake)**:
  1. *SYN:* Client gửi gói tin yêu cầu đồng bộ kết nối tới Server.
  2. *SYN-ACK:* Server phản hồi chấp thuận và đồng bộ ngược lại.
  3. *ACK:* Client xác nhận hoàn tất thiết lập kết nối, kênh truyền TCP chính thức sẵn sàng.

### 2.3. Tầng Ứng dụng & Giao thức HTTP/1.1 (RFC 7230)
Giao thức HTTP là giao thức trao đổi văn bản thuần (Text-based) không trạng thái (Stateless):

#### Cấu trúc HTTP Request:
```http
METHOD /path/resource HTTP/1.1\r\n
Host: localhost:8080\r\n
User-Agent: Mozilla/5.0 ...\r\n
Content-Type: application/json\r\n
Content-Length: 42\r\n
\r\n
{"sender":"An","content":"Xin chào"}
```

#### Cấu trúc HTTP Response:
```http
HTTP/1.1 200 OK\r\n
Date: Sat, 26 Sep 2026 12:00:00 GMT\r\n
Server: Java-Custom-WebServer/1.0\r\n
Content-Type: text/html; charset=UTF-8\r\n
Content-Length: 4862\r\n
Connection: close\r\n
\r\n
<!DOCTYPE html><html>...</html>
```

#### Bảng mã trạng thái HTTP chuẩn được hiện thực trong đồ án:
* **`200 OK`:** Xử lý thành công và gửi kèm nội dung tài nguyên.
* **`201 Created`:** Đã tạo mới tài nguyên (khi gửi POST dữ liệu hoặc Upload file thành công).
* **`302 Found`:** Chuyển hướng người dùng (Redirect tới trang Login khi chưa xác thực).
* **`400 Bad Request`:** Yêu cầu sai cú pháp hoặc vi phạm bảo mật đường dẫn.
* **`401 Unauthorized`:** Chưa xác thực thông tin đăng nhập.
* **`404 Not Found`:** Tài nguyên hoặc tệp tin yêu cầu không tồn tại trong thư mục máy chủ.
* **`405 Method Not Allowed`:** Phương thức HTTP không được hỗ trợ.
* **`500 Internal Server Error`:** Lỗi phát sinh trong quá trình xử lý nội bộ của máy chủ.

### 2.4. Lập trình đa luồng (ThreadPool Concurrency)
Nếu máy chủ hoạt động đơn luồng (Single-thread), khi có một Client tải tệp có dung lượng lớn, tất cả các Client khác sẽ bị rơi vào trạng thái nghẽn I/O. Đồ án sử dụng `java.util.concurrent.ExecutorService` để duy trì một hồ bơi luồng (ThreadPool) gồm 50 công nhân chạy nền, cho phép xử lý đồng thời hàng chục Client song song mà không làm chậm hệ thống.

---

# CHƯƠNG 3: PHÂN TÍCH & THIẾT KẾ HỆ THỐNG

### 3.1. Sơ đồ Kiến trúc Tổng thể (Architecture Diagram)

```mermaid
flowchart TD
    ClientBrowser["Trình Duyệt Web (Chrome / Edge)"]
    ClientApp["Ứng Dụng HttpClientApp (TCP Socket)"]
    
    subgraph Network["Tầng Vận Chuyển TCP/IP"]
        SocketChannel["Kênh Socket (Port 8080)"]
    end
    
    subgraph WebServerEngine["Lõi Web Server (Java)"]
        SS["ServerSocket.accept()"]
        TP["ThreadPool (50 Worker Threads)"]
        CH["ClientHandler (Xử lý từng kết nối)"]
        Parser["HttpRequest Parser"]
        Sec["Security Filter (Anti-Path Traversal)"]
        Router["Bộ Định Tuyến (Routing Engine)"]
        Resp["HttpResponse Builder"]
        SessionMgr["SessionManager (Cookie Auth)"]
    end

    subgraph Storage["Kho Dữ Liệu & Web Root"]
        StaticFiles["www/ (HTML, CSS, JS, Ảnh)"]
        Uploads["www/uploads/ (Tệp tin tải lên)"]
    end

    subgraph Management["Bảng Quản Trị"]
        GUI["HttpServerGui (Java Swing Desktop)"]
        Console["Console Log Terminal"]
    end

    ClientBrowser --> SocketChannel
    ClientApp --> SocketChannel
    SocketChannel --> SS
    SS --> TP
    TP --> CH
    CH --> Parser
    Parser --> Sec
    Sec --> Router
    Router --> SessionMgr
    Router --> StaticFiles
    Router --> Uploads
    Router --> Resp
    Resp --> SocketChannel
    CH -.-> GUI
    CH -.-> Console
```

### 3.2. Sơ đồ tuần tự xử lý một HTTP Request (Sequence Diagram)

```mermaid
sequenceDiagram
    autonumber
    actor User as Client (Trình duyệt)
    participant Server as HttpServer (Port 8080)
    participant Thread as ClientHandler (Worker)
    participant Storage as Ổ đĩa (www/)

    User->>Server: Kết nối TCP (3-way handshake)
    Server->>Thread: Giao Socket cho luồng công nhân
    User->>Thread: Gửi bức điện HTTP Request (GET /files.html)
    Thread->>Thread: Parse Request, kiểm tra bảo mật (Anti Traversal)
    Thread->>Storage: Đọc nội dung file files.html
    Storage-->>Thread: Trả về mảng byte dữ liệu
    Thread->>Thread: Đóng gói HttpResponse (200 OK + Content-Type)
    Thread->>User: Gửi trả dòng byte HTTP Response qua Socket
    Thread->>Thread: Ghi log, giải phóng kết nối socket.close()
```

### 3.3. Sơ đồ lớp chi tiết (Class Diagram UML)

```mermaid
classDiagram
    class HttpServer {
        -int port
        -File webRoot
        -ServerSocket serverSocket
        -ExecutorService threadPool
        -boolean isRunning
        +start() void
        +stop() void
    }

    class ClientHandler {
        -Socket clientSocket
        -File webRoot
        -ServerLogListener logListener
        +run() void
        -processRequest(HttpRequest) HttpResponse
        -handleGetOrHead(HttpRequest) HttpResponse
        -handlePost(HttpRequest) HttpResponse
        -handleDelete(HttpRequest) HttpResponse
    }

    class HttpRequest {
        -String method
        -String path
        -Map headers
        -byte[] bodyBytes
        -String body
        +parse(InputStream) HttpRequest
        +getCookie(String) String
        +getBodyBytes() byte[]
    }

    class HttpResponse {
        -HttpStatus status
        -Map headers
        -byte[] body
        +send(OutputStream, boolean) void
        +setCookie(String, String, String, boolean) HttpResponse
        +ok(byte[], String) HttpResponse
        +created(String, String) HttpResponse
        +notFound(String) HttpResponse
        +unauthorized(String) HttpResponse
    }

    class SessionManager {
        -Map activeSessions
        +createSession(String) String
        +isValid(String) boolean
        +invalidate(String) void
    }

    class HttpServerGui {
        -JTable requestTable
        -JTextArea consoleArea
        +startServer() void
        +stopServer() void
    }

    HttpServer "1" *-- "many" ClientHandler
    ClientHandler ..> HttpRequest : Parse
    ClientHandler ..> HttpResponse : Build
    ClientHandler ..> SessionManager : Authenticate
    HttpServerGui ..|> ServerLogListener : Implements
    ClientHandler ..> ServerLogListener : Notify
```

---

# CHƯƠNG 4: HIỆN THỰC & CÀI ĐẶT MÃ NGUỒN

### 4.1. Cấu trúc thư mục mã nguồn
```
d:/Hua Cong An/LTM/
├── src/
│   ├── server/                      # Phía Server
│   │   ├── HttpServer.java          # Lớp khởi tạo ServerSocket & ThreadPool
│   │   ├── ClientHandler.java       # Worker luồng xử lý yêu cầu và nghiệp vụ
│   │   ├── HttpRequest.java         # Parser phân tích cú pháp Request
│   │   ├── HttpResponse.java        # Builder tạo gói tin phản hồi chuẩn
│   │   ├── HttpStatus.java          # Enum các mã trạng thái HTTP
│   │   ├── MimeTypes.java           # Phân loại Content-Type
│   │   ├── SessionManager.java      # Quản lý Cookie & Session đăng nhập
│   │   ├── ServerLogListener.java   # Interface giao tiếp với GUI
│   │   └── HttpServerGui.java       # Giao diện đồ họa Desktop Java Swing
│   └── client/                      # Phía Client Socket
│       └── HttpClientApp.java       # Ứng dụng Client Socket tương tác menu
├── www/                             # Tài nguyên Web tĩnh
│   ├── index.html                   # Dashboard chính
│   ├── files.html                   # Quản lý & Upload tệp tin
│   ├── login.html                   # Đăng nhập quản trị
│   ├── admin.html                   # Trang quản trị bảo mật (Session)
│   ├── about.html                   # Trang kiến trúc mạng
│   ├── 404.html                     # Trang báo lỗi 404
│   ├── css/style.css                # Giao diện responsive
│   ├── js/app.js                    # Fetch API & JavaScript
│   └── uploads/                     # Thư mục lưu file do người dùng upload
├── compile.bat                      # File biên dịch tự động
├── run-server.bat                   # Chạy Server Console
├── run-server-gui.bat               # Chạy Server GUI đồ họa
└── run-client.bat                   # Chạy Client Socket
```

### 4.2. Giải quyết bài toán byte nhị phân & Tiếng Việt UTF-8
Trong quá trình phát triển, một lỗi phổ biến là việc nhầm lẫn giữa **số ký tự** và **số byte**. Tiêu đề `Content-Length` của HTTP đo bằng **byte nhị phân**. Một ký tự tiếng Việt như `à`, `á`, `ế` chiếm từ 2 đến 3 bytes trong bảng mã UTF-8. 

Nếu dùng `BufferedReader.read(char[])`, máy chủ sẽ thiếu ký tự và rơi vào trạng thái chờ vô tận (hang). Lớp `HttpRequest` đã được hiện thực theo giải pháp:
1. Đọc phần Header bằng luồng byte cho đến khi phát hiện chuỗi ngắt `\r\n\r\n`.
2. Trích xuất giá trị `Content-Length`.
3. Đọc chính xác đúng số lượng `Content-Length` bytes nhị phân từ Socket bằng `InputStream.read(byte[], offset, len)`.
4. Sau khi đã thu thập trọn vẹn mảng byte mới tiến hành giải mã UTF-8. Giải pháp này đảm bảo xử lý hoàn hảo cả văn bản tiếng Việt có dấu lẫn các tệp tin nhị phân (Ảnh, PDF, ZIP).

### 4.3. Phòng chống tấn công Directory Traversal
Kẻ tấn công có thể cố tình gửi đường dẫn: `GET /../../Windows/win.ini HTTP/1.1` nhằm vượt ra khỏi thư mục web tĩnh để đánh cắp tệp tin nhạy cảm. Máy chủ giải quyết bằng kỹ thuật chuẩn hóa đường dẫn:
```java
Path normalizedWebRoot = webRoot.toPath().toAbsolutePath().normalize();
Path targetPath = Paths.get(webRoot.getAbsolutePath(), path.replace('/', File.separatorChar)).normalize();
if (!targetPath.startsWith(normalizedWebRoot)) {
    return HttpResponse.badRequest("Truy cập bị từ chối: Đường dẫn tài nguyên không hợp lệ!");
}
```

---

# CHƯƠNG 5: KỊCH BẢN THỬ NGHIỆM & KẾT QUẢ

### 5.1. Môi trường thử nghiệm
* Hệ điều hành: Windows 11 Pro 64-bit
* Java Runtime: OpenJDK 25 LTS (Temurin)
* Trình duyệt kiểm thử: Google Chrome 120+, Microsoft Edge

### 5.2. Bảng kết quả các kịch bản kiểm thử thực tế

| STT | Kịch bản thử nghiệm | Phương thức / URL | Dữ liệu đầu vào | Mã trạng thái kỳ vọng | Kết quả thực tế | Đánh giá |
| :---: | :--- | :---: | :--- | :---: | :---: | :---: |
| 1 | Tải trang chủ tĩnh | `GET /` | Không | `200 OK` | Hiển thị đầy đủ HTML/CSS/JS | **ĐẠT** |
| 2 | Lấy dữ liệu API thời gian | `GET /api/time` | Không | `200 OK` | Trả về JSON thời gian thực | **ĐẠT** |
| 3 | Gửi Form dữ liệu tiếng Việt | `POST /api/submit` | `{"sender":"An","content":"Xin chào"}` | `201 Created` | Tiếp nhận tức thì (4ms), không bị treo | **ĐẠT** |
| 4 | Tải tệp lên máy chủ | `POST /api/upload` | File ảnh / PDF nhị phân | `201 Created` | Lưu chính xác vào thư mục `www/uploads/` | **ĐẠT** |
| 5 | Danh sách tệp & Tải tệp | `GET /api/files` | Không | `200 OK` | Liệt kê bảng file, tải về tệp toàn vẹn | **ĐẠT** |
| 6 | Đăng nhập Quản trị hợp lệ | `POST /api/login` | `admin` / `123456` | `200 OK` | Cấp Cookie `session_id`, vào được `/admin.html` | **ĐẠT** |
| 7 | Đăng nhập sai mật khẩu | `POST /api/login` | `admin` / `sai_pass` | `401 Unauthorized` | Báo lỗi đăng nhập thất bại | **ĐẠT** |
| 8 | Truy cập trang cấm chưa login | `GET /admin.html` | Chưa có Cookie | `302 Found` | Tự động chuyển hướng về `/login.html` | **ĐẠT** |
| 9 | Yêu cầu trang không tồn tại | `GET /khong-co-that` | Không | `404 Not Found` | Trả về giao diện trang lỗi 404 thiết kế riêng | **ĐẠT** |
| 10 | Kiểm thử Client Socket thuần | `HttpClientApp` | Lệnh Menu 1 - 7 | `200`, `201`, `404` | Nhận trọn vẹn Header & Body qua Socket | **ĐẠT** |
| 11 | Giám sát trên giao diện GUI | `HttpServerGui` | Bật / Tắt Server | Bảng Requests | Cập nhật thời gian thực từng request, IP, ms | **ĐẠT** |

---

# CHƯƠNG 6: KẾT LUẬN & HƯỚNG PHÁT TRIỂN

### 6.1. Những kết quả đạt được
1. Hiện thực thành công một Web Server hoàn chỉnh từ nền tảng Socket TCP thuần của Java, tuân thủ đúng chuẩn giao thức HTTP/1.1 (RFC 7230).
2. Xử lý đồng thời đa luồng mượt mà thông qua cơ chế ThreadPool, loại bỏ hoàn toàn hiện tượng nghẽn I/O.
3. Hỗ trợ toàn diện các tính năng của một web server thực thụ: phục vụ tệp tĩnh đa MIME Types, tải lên và tải xuống tệp tin, xác thực người dùng bằng Cookie và Session, hệ thống chống tấn công thư mục an toàn.
4. Cung cấp cả 2 phương thức điều khiển: Console Terminal và Giao diện đồ họa máy tính (GUI Java Swing) trực quan, có bảng thống kê thời gian thực.
5. Cung cấp chương trình Client kiểm thử độc lập giúp minh chứng rõ nét mô hình Client – Server ở cả 2 tầng Transport (TCP) và Application (HTTP).

### 6.2. Hướng phát triển trong tương lai
* Tích hợp tầng bảo mật **HTTPS (TLS/SSL)** sử dụng thư viện `javax.net.ssl.SSLServerSocket` để mã hóa dòng tin trên đường truyền.
* Nâng cấp lên chuẩn **HTTP/2** (ghép kênh Multiplexing trên cùng một kết nối TCP).
* Bổ sung tính năng nén dữ liệu truyền thông tự động bằng thuật toán **GZIP**.
* Triển khai bộ nhớ đệm máy chủ (**Cache**) để tăng tốc độ phân phối các tệp tĩnh thường xuyên được truy cập.
