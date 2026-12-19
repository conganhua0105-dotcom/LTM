/**
 * WEB SERVER HTTP - CLIENT CONTROLLER
 * Xử lý kiểm thử các Endpoint và hiển thị phân tích gói tin HTTP chuẩn RFC 7230
 * Tích hợp tương tác Cơ sở dữ liệu và phòng Chat mạng
 */

document.addEventListener("DOMContentLoaded", () => {
    const inspectorContent = document.getElementById("inspectorContent");
    const inspectorStatus = document.getElementById("inspectorStatus");
    const latencyBadge = document.getElementById("latencyBadge");
    const contactForm = document.getElementById("contactForm");

    /**
     * Hiển thị cấu trúc gói tin HTTP chuẩn (Request & Response) trên Inspector
     */
    function renderHttpExchange(method, path, reqHeaders, reqBody, status, statusText, resHeaders, resBody, latencyMs) {
        if (!inspectorContent) return;

        // Cập nhật thanh trạng thái phía trên
        if (inspectorStatus) {
            let statusClass = "status-200";
            if (status >= 300 && status < 400) statusClass = "status-302";
            else if (status >= 400) statusClass = "status-404";

            inspectorStatus.innerHTML = `
                <span>KẾT QUẢ:</span>
                <span class="status-code ${statusClass}">${status} ${statusText}</span>
            `;
        }

        if (latencyBadge) {
            latencyBadge.textContent = `${latencyMs} ms`;
        }

        // Định dạng cấu trúc gói tin thô
        let html = '';
        
        // 1. HTTP REQUEST PACKET
        html += `<span class="req-line">>>> CLIENT GỬI HTTP REQUEST (TCP SOCKET):</span>\n`;
        html += `<span style="color:#60a5fa; font-weight:600;">${method} ${path} HTTP/1.1</span>\n`;
        for (const [k, v] of Object.entries(reqHeaders)) {
            html += `<span class="header-key">${k}:</span> <span class="header-val">${v}</span>\n`;
        }
        if (reqBody) {
            html += `\n<span class="body-data">${typeof reqBody === 'object' ? JSON.stringify(reqBody, null, 2) : reqBody}</span>\n`;
        }

        html += `\n<div class="body-sep"></div>\n`;

        // 2. HTTP RESPONSE PACKET
        html += `<span class="req-line"><<< SERVER PHẢN HỒI HTTP RESPONSE:</span>\n`;
        html += `<span style="color:${status < 400 ? '#4ade80' : '#f87171'}; font-weight:600;">HTTP/1.1 ${status} ${statusText}</span>\n`;
        for (const [k, v] of Object.entries(resHeaders)) {
            html += `<span class="header-key">${k}:</span> <span class="header-val">${v}</span>\n`;
        }
        html += `\n<span class="body-data">${resBody}</span>\n`;

        inspectorContent.innerHTML = html;
        inspectorContent.scrollTop = 0;
    }

    /**
     * Test GET /api/time
     */
    window.testApiTime = async function() {
        const start = performance.now();
        const path = "/api/time";
        const method = "GET";
        const reqHeaders = {
            "Host": window.location.host || "localhost:8080",
            "User-Agent": navigator.userAgent.substring(0, 50) + "...",
            "Accept": "application/json",
            "Connection": "close"
        };

        try {
            const res = await fetch(path);
            const latency = Math.round(performance.now() - start);
            const data = await res.json();

            const resHeaders = {
                "Date": new Date().toUTCString(),
                "Server": "Java-Custom-WebServer/2.0 (LTM-Client-Server)",
                "Content-Type": res.headers.get("content-type") || "application/json; charset=UTF-8",
                "Content-Length": JSON.stringify(data).length,
                "Connection": "close"
            };

            renderHttpExchange(method, path, reqHeaders, null, res.status, res.statusText || "OK", resHeaders, JSON.stringify(data, null, 2), latency);
        } catch (err) {
            renderError(method, path, err);
        }
    };

    /**
     * Test GET /api/info
     */
    window.testApiInfo = async function() {
        const start = performance.now();
        const path = "/api/info";
        const method = "GET";
        const reqHeaders = {
            "Host": window.location.host || "localhost:8080",
            "Accept": "application/json",
            "Connection": "close"
        };

        try {
            const res = await fetch(path);
            const latency = Math.round(performance.now() - start);
            const data = await res.json();

            const resHeaders = {
                "Date": new Date().toUTCString(),
                "Server": "Java-Custom-WebServer/2.0 (LTM)",
                "Content-Type": "application/json; charset=UTF-8",
                "Content-Length": JSON.stringify(data).length,
                "Connection": "close"
            };

            renderHttpExchange(method, path, reqHeaders, null, res.status, res.statusText || "OK", resHeaders, JSON.stringify(data, null, 2), latency);
        } catch (err) {
            renderError(method, path, err);
        }
    };

    /**
     * Test GET /api/contacts
     */
    window.testApiContacts = async function() {
        const start = performance.now();
        const path = "/api/contacts";
        const method = "GET";
        const reqHeaders = {
            "Host": window.location.host || "localhost:8080",
            "Accept": "application/json",
            "Connection": "close"
        };

        try {
            const res = await fetch(path);
            const latency = Math.round(performance.now() - start);
            const data = await res.json();

            const resHeaders = {
                "Date": new Date().toUTCString(),
                "Server": "Java-Custom-WebServer/2.0 (LTM)",
                "Content-Type": "application/json; charset=UTF-8",
                "Content-Length": JSON.stringify(data).length,
                "Connection": "close"
            };

            renderHttpExchange(method, path, reqHeaders, null, res.status, res.statusText || "OK", resHeaders, JSON.stringify(data, null, 2), latency);
        } catch (err) {
            renderError(method, path, err);
        }
    };

    /**
     * Test GET /api/messages
     */
    window.testApiMessages = async function() {
        const start = performance.now();
        const path = "/api/messages";
        const method = "GET";
        const reqHeaders = {
            "Host": window.location.host || "localhost:8080",
            "Accept": "application/json",
            "Connection": "close"
        };

        try {
            const res = await fetch(path);
            const latency = Math.round(performance.now() - start);
            const data = await res.json();

            const resHeaders = {
                "Date": new Date().toUTCString(),
                "Server": "Java-Custom-WebServer/2.0 (LTM)",
                "Content-Type": "application/json; charset=UTF-8",
                "Content-Length": JSON.stringify(data).length,
                "Connection": "close"
            };

            renderHttpExchange(method, path, reqHeaders, null, res.status, res.statusText || "OK", resHeaders, JSON.stringify(data, null, 2), latency);
        } catch (err) {
            renderError(method, path, err);
        }
    };

    /**
     * Test HEAD /
     */
    window.testHead = async function() {
        const start = performance.now();
        const path = "/";
        const method = "HEAD";
        const reqHeaders = {
            "Host": window.location.host || "localhost:8080",
            "Connection": "close"
        };

        try {
            const res = await fetch(path, { method: "HEAD" });
            const latency = Math.round(performance.now() - start);

            const resHeaders = {
                "Date": new Date().toUTCString(),
                "Server": "Java-Custom-WebServer/2.0 (LTM)",
                "Content-Type": res.headers.get("content-type") || "text/html; charset=UTF-8",
                "Content-Length": res.headers.get("content-length") || "0",
                "Connection": "close"
            };

            renderHttpExchange(method, path, reqHeaders, null, res.status, res.statusText || "OK", resHeaders, "/* [PHƯƠNG THỨC HEAD: Server chỉ gửi Headers, không có Body dữ liệu] */", latency);
        } catch (err) {
            renderError(method, path, err);
        }
    };

    /**
     * Test 404 Not Found
     */
    window.testNotFound = async function() {
        const start = performance.now();
        const path = "/trang-khong-ton-tai";
        const method = "GET";
        const reqHeaders = {
            "Host": window.location.host || "localhost:8080",
            "Accept": "text/html",
            "Connection": "close"
        };

        try {
            const res = await fetch(path);
            const latency = Math.round(performance.now() - start);
            const text = await res.text();

            const resHeaders = {
                "Date": new Date().toUTCString(),
                "Server": "Java-Custom-WebServer/2.0 (LTM)",
                "Content-Type": "text/html; charset=UTF-8",
                "Content-Length": text.length,
                "Connection": "close"
            };

            renderHttpExchange(method, path, reqHeaders, null, 404, "Not Found", resHeaders, text.substring(0, 300) + "\n... [Nội dung HTML 404 tùy biến]", latency);
        } catch (err) {
            renderError(method, path, err);
        }
    };

    /**
     * Xử lý gửi Form HTTP POST và lưu vào Database
     */
    if (contactForm) {
        contactForm.addEventListener("submit", async (e) => {
            e.preventDefault();
            const name = document.getElementById("nameInput").value.trim();
            const email = document.getElementById("emailInput").value.trim();
            const phone = document.getElementById("phoneInput") ? document.getElementById("phoneInput").value.trim() : "";
            const subject = document.getElementById("subjectInput") ? document.getElementById("subjectInput").value.trim() : "";
            const message = document.getElementById("messageInput").value.trim();

            const payload = {
                name: name,
                email: email,
                phone: phone,
                subject: subject,
                message: message
            };

            const start = performance.now();
            const path = "/api/contact";
            const method = "POST";
            const reqHeaders = {
                "Host": window.location.host || "localhost:8080",
                "Content-Type": "application/json; charset=UTF-8",
                "Content-Length": JSON.stringify(payload).length,
                "Connection": "close"
            };

            try {
                const res = await fetch(path, {
                    method: "POST",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify(payload)
                });

                const latency = Math.round(performance.now() - start);
                const data = await res.json();

                const resHeaders = {
                    "Date": new Date().toUTCString(),
                    "Server": "Java-Custom-WebServer/2.0 (LTM)",
                    "Content-Type": "application/json; charset=UTF-8",
                    "Content-Length": JSON.stringify(data).length,
                    "Connection": "close"
                };

                renderHttpExchange(method, path, reqHeaders, payload, res.status, "Created (Đã Lưu CSDL)", resHeaders, JSON.stringify(data, null, 2), latency);
                contactForm.reset();

                // Cập nhật lại bảng danh sách nếu hàm loadContactsTable có tồn tại
                if (typeof window.loadContactsTable === "function") {
                    window.loadContactsTable();
                }
            } catch (err) {
                renderError(method, path, err);
            }
        });
    }

    window.clearInspector = function() {
        if (inspectorContent) {
            inspectorContent.innerHTML = `<span style="color:#64748b;">// Nhấp vào các nút bên trái để gửi yêu cầu và quan sát cấu trúc gói tin HTTP tại đây...</span>`;
        }
        if (inspectorStatus) {
            inspectorStatus.innerHTML = `<span>KẾT QUẢ:</span> <span class="status-code status-200">SẴN SÀNG</span>`;
        }
        if (latencyBadge) {
            latencyBadge.textContent = "0 ms";
        }
    };

    function renderError(method, path, err) {
        if (!inspectorContent) return;
        inspectorContent.innerHTML = `<span style="color:#f87171;">[LỖI KẾT NỐI TỚI SOCKET SERVER]\n${err.message}\n\nHãy đảm bảo Server Java đang chạy tại port 8080!</span>`;
    }

    // Tự động kiểm thử 1 lệnh ban đầu để có dữ liệu trực quan
    window.testApiTime();
});
