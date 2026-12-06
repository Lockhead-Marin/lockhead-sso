# DANH SÁCH TASK XÂY DỰNG PHÂN HỆ SSO (SYS-01) CHO MRC

| Thuộc tính | Nội dung |
|---|---|
| Tài liệu gốc | MRC-SRS-SSO phiên bản 1.0 ngày 13/10/2026 (`MRC_SRS_SSO_v1.0.md`) |
| Phạm vi | Mọi việc cần làm để đưa SSO vào vận hành chính thức, từ chuẩn bị hạ tầng tới đợt Dọn dẹp |
| Đơn vị ước lượng | Ngày công (1 ngày công = 8 giờ làm việc của một người), đã gồm tự kiểm thử đơn vị và rà soát mã, chưa gồm dự phòng |
| Ngày lập | 13/10/2026 |

## 1. Cách đọc danh sách

Danh sách chia việc thành 11 nhóm (epic): E00 là Bước 0 xử lý rủi ro tài khoản, làm ngay và chung cho cả hai phương án của QĐ-SSO-01; E01 đến E10 là việc xây dựng SSO, mỗi nhóm gồm các task có mã `T-xxx`. Mỗi task đủ nhỏ để một người hoàn thành trong 0,5 đến 5 ngày công, có đầu ra kiểm tra được, liên kết ngược về yêu cầu (FR, INT, NFR, SEC) và màn hình (MH) của SRS, ghi rõ vai trò thực hiện, task phụ thuộc và sprint dự kiến. Ước lượng là ước lượng ban đầu của tư vấn cho một đội có kinh nghiệm Python và React, đã từng làm Keycloak ở mức cơ bản; đội cần ước lượng lại ở buổi lập kế hoạch Sprint 0 sau khi đọc mã CRM.

Các vai trò thực hiện:

- **BA**: Phân tích nghiệp vụ, quản lý dự án (tư vấn).
- **BE**: Lập trình viên Python (iam-sync, CRM).
- **JV**: Kỹ sư Keycloak/Java (realm, SPI).
- **FE**: Lập trình viên giao diện React (theme, iam-console).
- **DO**: DevOps, vận hành.
- **QA**: Kiểm thử viên.

Cột Sprint dùng lịch ở mục 4: S0 là tuần chuẩn bị, S1 đến S4 là bốn sprint hai tuần; "Đợt 3", "Đợt 4" là các mốc chuyển đổi; "Sau (C)" là việc mức Could, nằm ngoài kế hoạch chính; "PA B" là việc chỉ làm nếu MRC chọn Phương án B của QĐ-SSO-01 (không tính vào tổng).

## 2. Danh sách task theo nhóm

### E00. Bước 0 – Xử lý rủi ro tài khoản (làm ngay, chung cho mọi phương án)

| Mã | Task | Đầu ra, tiêu chí hoàn thành | Liên kết SRS | Vai trò | Ngày công | Phụ thuộc | Sprint |
|---|---|---|---|---|---|---|---|
| T-001 | Đổi mật khẩu super_admin CRM, tạo quản trị viên CRM thứ hai | Hai người đương nhiệm có quyền quản trị; biên bản | Mục 14.1, rủi ro A2 | DO | 0,5 | — | Bước 0 |
| T-002 | Thu hồi khoá SSH của người đã nghỉ, gỡ khoá thừa, bỏ đăng nhập root | Danh sách khoá còn hiệu lực đã rà soát | Mục 14.1 | DO | 0,5 | — | Bước 0 |
| T-003 | Xoay vòng khoá tích hợp: Pancake (#339), Meta, OpenRouter, SMTP, Google service account | Khoá mới trong production.env, khoá cũ thu hồi | Mục 14.1 | DO | 1,5 | T-002 | Bước 0 |
| T-004 | Lập danh mục tài khoản SaaS và người đứng tên | Bảng danh mục có chủ sở hữu từng tài khoản | Mục 14.1 | BA | 1 | — | Bước 0 |
| T-005 | Chuyển kho mã CRM, Djobs, Tử vi về GitHub Organization công ty | Tổ chức có 2 quản trị viên; secrets Actions chuyển theo | Ràng buộc 2.6 | DO | 1 | — | Bước 0 |
| T-006 | (Chỉ khi chọn Phương án B của QĐ-SSO-01) Bật TOTP trong CRM cho tài khoản kế toán và quản trị | Đăng nhập CRM có bước TOTP cho nhóm chỉ định; sẽ bỏ khi chuyển sang Keycloak | Mục 14.1 | BE | 4 | T-001 | PA B |

Cộng nhóm E00: **4,5 ngày công** (chưa tính 4 ngày công việc mức Could hoặc Phương án B).

### E01. Chuẩn bị và hạ tầng

| Mã | Task | Đầu ra, tiêu chí hoàn thành | Liên kết SRS | Vai trò | Ngày công | Phụ thuộc | Sprint |
|---|---|---|---|---|---|---|---|
| T-101 | Chốt các quyết định QĐ-SSO-01, 03, 06, 08, 11 với MRC | Biên bản chốt tên miền, máy chủ, nhóm passkey, quản trị viên | QĐ-SSO-* | BA | 1 | — | S0 |
| T-102 | Tạo kho `mrc-iam` trong GitHub Organization công ty | Kho `mrc-iam` (monorepo: realm, theme, spi, iam-sync, iam-console) | Ràng buộc 2.6 | DO | 1 | T-005 | S0 |
| T-103 | Khảo sát mã CRM phần auth, mattermost_sso, user, resignations | Ghi chú kỹ thuật: băm mật khẩu, cơ chế phiên, điểm khoá tài khoản, số tài khoản có email | Mục 14 | BE | 2 | T-102 | S0 |
| T-104 | Dựng máy chủ hoặc project compose cho staging và production | Máy chủ, mạng iam-net, ổ đĩa, tường lửa, người dùng triển khai không phải root | NFR-04 | DO | 2 | T-101 | S0 |
| T-105 | Tên miền, DNS, chứng chỉ, khối Caddy cho sso và sso-uat | Bản ghi DNS tại Mắt Bão, Caddy cấp TLS, chặn /admin theo IP | SEC-SSO-02, 03, Phụ lục A.2 | DO | 1 | T-104 | S0 |
| T-106 | Cấu hình SMTP gửi từ no-reply@miraclegroup.vn (SPF, DKIM, DMARC) | Gửi thử email tới Gmail, Outlook không vào thư rác | PT-SSO-01 | DO | 1 | T-104 | S0 |
| T-107 | Pipeline CI/CD GitHub Actions cho kho mrc-iam | Build theme, SPI, iam-sync, iam-console; kiểm thử; triển khai staging tự động, production có phê duyệt | NFR-09 | DO | 3 | T-102 | S1 |
| T-108 | Sao lưu keycloak-db và cấu hình, đẩy ra ngoài máy chủ có mã hoá | Tác vụ pg_dump 02:00, rclone, cảnh báo lỗi sao lưu | NFR-02, SEC-SSO-10 | DO | 1,5 | T-110 | S1 |
| T-109 | Giám sát: health check từ ngoài, cảnh báo chứng chỉ, tài nguyên, outbox ứ đọng | Cảnh báo qua Mattermost và email | NFR-01, 09 | DO | 1,5 | T-110 | S2 |

Cộng nhóm E01: **14,0 ngày công**.

### E02. Keycloak và cấu hình realm dạng mã

| Mã | Task | Đầu ra, tiêu chí hoàn thành | Liên kết SRS | Vai trò | Ngày công | Phụ thuộc | Sprint |
|---|---|---|---|---|---|---|---|
| T-110 | Triển khai Keycloak 26 và keycloak-db bằng docker compose | Container chạy chế độ production, health, metrics, giới hạn tài nguyên | Mục 3.2, Phụ lục A.1 | DO | 1,5 | T-104 | S1 |
| T-111 | Cấu hình realm `mrc` dạng mã bằng keycloak-config-cli | Realm, User Profile 11 thuộc tính, client scope mrc.profile/org/groups, vai trò thô, nhóm /func | Mục 3.3, 7.2 | JV | 3 | T-110 | S1 |
| T-112 | Luồng xác thực `browser-mrc` có điều kiện theo nhóm và ACR | Passkey bắt buộc cho /func/passkey-required; ánh xạ ACR mrc-pwd/mfa/phr; step-up | FR-SSO-01.06, 02.02, 02.08, 02.09 | JV | 3 | T-111 | S1 |
| T-113 | Cấu hình WebAuthn passwordless, TOTP, OTP email | RP ID, userVerification, chính sách TOTP, OTP email chỉ bổ sung | FR-SSO-02.01–02.07 | JV | 1,5 | T-112 | S1 |
| T-114 | Chính sách mật khẩu, khoá tài khoản, danh sách mật khẩu bị lộ | Argon2id, 12 ký tự, lịch sử 5, khoá 5 lần/15 phút, danh sách mật khẩu lộ (gồm tiếng Việt) | FR-SSO-10.01–10.03 | JV | 1,5 | T-111 | S1 |
| T-115 | Phiên, token, khoá ký, xoay vòng khoá | Thời hạn phiên, refresh xoay vòng, ES256/RS256, quy trình xoay khoá 90 ngày | FR-SSO-05.01–05.03, 13.01–13.04 | JV | 1,5 | T-111 | S1 |
| T-116 | Client mẫu và tài khoản dịch vụ ban đầu | crm-miracle, svc-iam-sync, svc-crm-legacy, svc-crm-hr với quyền tối thiểu | FR-SSO-09.06 | JV | 1 | T-111 | S1 |
| T-117 | IdP ngoài Google Workspace hoặc Microsoft 365 (nếu QĐ-SSO-07 đồng ý) | Liên kết chỉ với người dùng có sẵn, kiểm hd/tid, MFA vẫn áp dụng | FR-SSO-03.01–03.05 | JV | 2 | T-112 | S3 |
| T-118 | Sự kiện Keycloak và sự kiện quản trị bật đầy đủ, lọc trường bí mật | Cấu hình event listener mrc-events cho realm | FR-SSO-12.01, 12.02 | JV | 0,5 | T-131 | S2 |

Cộng nhóm E02: **15,5 ngày công**.

### E03. Theme đăng nhập và cổng tài khoản (Keycloakify)

| Mã | Task | Đầu ra, tiêu chí hoàn thành | Liên kết SRS | Vai trò | Ngày công | Phụ thuộc | Sprint |
|---|---|---|---|---|---|---|---|
| T-120 | Khởi tạo dự án Keycloakify, khung bố cục hai cột, nhận diện MRC, i18n vi/en/km | Theme `mrc` đóng gói JAR, bộ chọn ngôn ngữ, tệp ngôn ngữ | FR-SSO-01.10, NFR-07 | FE | 3 | T-102 | S1 |
| T-121 | Trang đăng nhập, sai mật khẩu, tạm khoá | MH-01, 02, 03 theo đặc tả, đáp ứng 360 px | FR-SSO-01.02–01.05 | FE | 2 | T-120 | S1 |
| T-122 | Trang passkey, TOTP, chọn phương thức khác, thiết bị mới | MH-04, 05, 06, 07 | FR-SSO-02.*, 01.08 | FE | 3 | T-120 | S1 |
| T-123 | Luồng kích hoạt 5 bước | MH-08, 09, 10, 11, 12 với thanh bước dọc | FR-SSO-02.03–02.05, 06.01 | FE | 3,5 | T-122 | S2 |
| T-124 | Luồng quên và đặt lại mật khẩu | MH-13, 14, 15, 16 với kiểm tra mật khẩu trực tiếp | FR-SSO-04.* | FE | 2 | T-120 | S2 |
| T-125 | Trang phiên hết hạn, đã đăng xuất khỏi mọi ứng dụng | MH-17 liệt kê ứng dụng đã nhận đăng xuất | FR-SSO-01.11, 05.07 | FE | 1 | T-120 | S2 |
| T-126 | Cổng tài khoản cá nhân: thông tin và phương thức đăng nhập | MH-18, xác thực lại trong 5 phút cho thao tác nhạy cảm | FR-SSO-11.01–11.04, 11.06 | FE | 3 | T-120 | S2 |
| T-127 | Cổng tài khoản: thiết bị và phiên, lịch sử 30 ngày | MH-19 | FR-SSO-05.05, 11.05 | FE | 2 | T-126 | S2 |
| T-128 | Theme email (kích hoạt, đặt lại, cảnh báo) ba ngôn ngữ | Mẫu HTML và văn bản thuần | INT-SSO-04 | FE | 1,5 | T-120 | S2 |
| T-129 | Bản dịch tiếng Khmer và rà soát với nhân sự Campuchia | Tệp km hoàn chỉnh, biên bản rà soát | NFR-07, TC-SSO-27 | BA | 1 | T-121 | S3 |

Cộng nhóm E03: **22,0 ngày công**.

### E04. Phần mở rộng Keycloak (SPI, Java)

| Mã | Task | Đầu ra, tiêu chí hoàn thành | Liên kết SRS | Vai trò | Ngày công | Phụ thuộc | Sprint |
|---|---|---|---|---|---|---|---|
| T-131 | SPI `mrc-events` ghi sự kiện vào iam.auth_event | EventListenerProvider, ghi bất đồng bộ, lọc bí mật, kiểm thử Testcontainers | FR-SSO-12.01, 12.02 | JV | 3 | T-111, T-141 | S2 |
| T-132 | SPI `legacy-crm` di chuyển mật khẩu khi đăng nhập | Gọi /internal/auth/verify, thời gian chờ 3 giây, lưu băm mới, đếm sai, cờ bật/tắt | FR-SSO-14.03, 14.04, SEC-SSO-06 | JV | 4 | T-112, T-171 | S2 |
| T-133 | RequiredAction `mrc-select-mfa` theo nhóm | Bắt buộc phương thức đạt mức trước khi vào ứng dụng, ân hạn theo chính sách | FR-SSO-02.01, 02.02, 02.11 | JV | 2,5 | T-112 | S2 |
| T-134 | Mã dự phòng 10 mã và xác thực bằng mã dự phòng | Sinh, băm, dùng một lần, tải TXT; nếu dùng tính năng có sẵn của Keycloak 26 thì chỉ cấu hình | FR-SSO-02.05 | JV | 1,5 | T-133 | S2 |
| T-135 | RequiredAction `mrc-migration-confirm` (MH-36) | Hiển thị thông tin từ CRM, xác minh email nếu cần, đặt migration_state, phát sự kiện | FR-SSO-14.05 | JV | 2 | T-132 | S2 |
| T-136 | Trang thiết bị mới và phản hồi Không phải tôi | Nhận diện thiết bị/vị trí mới, ghi nhớ thiết bị, thu hồi phiên khi bấm Không phải tôi | FR-SSO-01.08, 12.06 | JV | 2,5 | T-131 | S3 |

Cộng nhóm E04: **15,5 ngày công**.

### E05. Dịch vụ iam-sync (Python, FastAPI)

| Mã | Task | Đầu ra, tiêu chí hoàn thành | Liên kết SRS | Vai trò | Ngày công | Phụ thuộc | Sprint |
|---|---|---|---|---|---|---|---|
| T-141 | Khung dự án iam-sync, lược đồ iam, Alembic, xác thực bằng token Keycloak | Dự án, CI, 9 bảng mục 7.3, phân quyền theo vai trò iam.* | Mục 7.3, 8.3 | BE | 3 | T-102 | S1 |
| T-142 | Ứng dụng khách API quản trị Keycloak (svc-iam-sync) | Lớp bao: người dùng, nhóm, phiên, client, chính sách; thử lại, nhật ký | Mục 8.1 | BE | 2 | T-141, T-116 | S1 |
| T-143 | Nhận webhook nhân sự CRM và đọc lại bản ghi | POST /webhooks/crm-hr có HMAC, chống trùng, đọc lại qua API CRM | INT-SSO-03, SEC-SSO-07 | BE | 2 | T-141, T-172 | S2 |
| T-144 | Quy tắc vòng đời: tạo, cập nhật, kiêm nhiệm, quay lại | Áp thay đổi vào Keycloak, gửi email kích hoạt, sự kiện iam.user.* | FR-SSO-06.01–06.03, 07.05 | BE | 4 | T-143 | S2 |
| T-145 | Đồng bộ cây tổ chức và nhóm chức năng có thời hạn | Cây /org 5 cấp, đơn vị ngừng hoạt động, nhóm /func hết hạn tự gỡ | FR-SSO-07.* | BE | 2,5 | T-142 | S2 |
| T-146 | Lịch vô hiệu hoá và thực thi nghỉ việc | Lập lịch, xem trước tác động, thực thi 15 phút, kết quả từng bước | FR-SSO-06.04–06.06 | BE | 3 | T-144 | S3 |
| T-147 | Đối chiếu đêm với CRM và báo cáo chênh lệch | Tác vụ 01:30, báo cáo tài khoản mồ côi, thiếu, sai đơn vị | FR-SSO-06.12 | BE | 2 | T-144 | S3 |
| T-148 | Outbox sự kiện CloudEvents và gửi webhook có thử lại | Bảng outbox, subscriber, ký HMAC, thử lại lũy thừa | Mục 8.4 | BE | 2,5 | T-141 | S2 |
| T-149 | Đối chiếu và nhập tài khoản chuyển đổi | Phân loại valid/needs_data/needs_merge/blocked, nhập theo đợt idempotent | FR-SSO-14.01, 14.02 | BE | 3 | T-142, T-172 | S2 |
| T-150 | Theo dõi tiến độ chuyển đổi, nhắc, chuyển AUTH_MODE có phê duyệt | Số liệu MH-35, nhắc 24 giờ/lần, điều kiện Chỉ SSO, quay lui 30 ngày | FR-SSO-14.06–14.08 | BE | 2,5 | T-149, T-153 | S3 |
| T-151 | Quy tắc cảnh báo đăng nhập (6 quy tắc) và GeoIP cục bộ | Chạy mỗi phút, tạo login_alert, gửi Có phải bạn? | FR-SSO-12.03, 12.04 | BE | 3 | T-131 | S3 |
| T-152 | API quản trị cho iam-console (người dùng, nhóm, client, chính sách, sự kiện) | Các điểm cuối mục 8.3, phân trang, Problem Details, OpenAPI | Mục 8.3 | BE | 5 | T-142 | S2–S3 |
| T-153 | Phê duyệt hai người (approval_request) | Tạo, duyệt, từ chối, hết hạn 72 giờ, áp thay đổi sau duyệt | FR-SSO-08.05, 10.05, 14.07 | BE | 2,5 | T-152 | S3 |
| T-154 | Lưu trữ sự kiện: phân vùng tháng, xuất kho lưu trữ, xoá theo hạn | Tác vụ hằng tháng, tệp nén mã hoá | FR-SSO-12.07, mục 7.4 | BE | 1,5 | T-131 | S4 |
| T-155 | Giao diện SCIM 2.0 cho HRM tương lai | /scim/v2/Users, /Groups tối thiểu | FR-SSO-06.13 | BE | 3 | T-144 | Sau (C) |

Cộng nhóm E05: **38,5 ngày công** (chưa tính 3 ngày công việc mức Could hoặc Phương án B).

### E06. Thông báo

| Mã | Task | Đầu ra, tiêu chí hoàn thành | Liên kết SRS | Vai trò | Ngày công | Phụ thuộc | Sprint |
|---|---|---|---|---|---|---|---|
| T-161 | Lớp gửi thông báo trong iam-sync: email SMTP và bot Mattermost | Hàng đợi gửi, mẫu ba ngôn ngữ, giới hạn tần suất | INT-SSO-04 | BE | 2 | T-141, T-106 | S2 |
| T-162 | Danh mục 10 mẫu thông báo và nội dung | Kích hoạt, đặt lại, đổi mật khẩu, phương thức, thiết bị mới, khoá, cảnh báo, nhắc chuyển đổi, nhắc CTV, nhắc bí mật | INT-SSO-04 | BA | 1 | T-161 | S2 |
| T-163 | Đặt lại mật khẩu qua Mattermost cho tài khoản không có email | Gửi liên kết qua tin nhắn trực tiếp | FR-SSO-04.07 | BE | 1 | T-161 | S3 |

Cộng nhóm E06: **4 ngày công**.

### E07. Tích hợp CRM Miracle và Chat Miracle

| Mã | Task | Đầu ra, tiêu chí hoàn thành | Liên kết SRS | Vai trò | Ngày công | Phụ thuộc | Sprint |
|---|---|---|---|---|---|---|---|
| T-171 | CRM: API nội bộ /internal/auth/verify | Chỉ mạng nội bộ, token dịch vụ, giới hạn tần suất, nhật ký | INT-SSO-01.06 | BE | 1,5 | T-103 | S1 |
| T-172 | CRM: API nhân sự nội bộ và webhook hr.* | GET users/org-units, phát webhook có HMAC từ module user, org, resignations | INT-SSO-01.07 | BE | 3 | T-103 | S1 |
| T-173 | Gói thư viện `mrc-oidc` cho Flask (Authlib) | authorize_redirect, callback, verify_logout_token, require_acr, đệm JWKS | Mục 3.4, FR-SSO-13.02 | BE | 3 | T-111 | S1 |
| T-174 | CRM: module features/auth/oidc, cột keycloak_sub, ánh xạ người dùng | Đăng nhập OIDC, liên kết theo crm_user_id rồi sub, từ chối khi không ánh xạ | INT-SSO-01.01, 01.02 | BE | 3 | T-173 | S2 |
| T-175 | CRM: cờ AUTH_MODE legacy/parallel/sso_only và danh sách thí điểm | Trang đăng nhập CRM có nút SSO; chuyển hướng ở sso_only; đổi cờ không triển khai lại | INT-SSO-01.03, 01.09 | BE | 2 | T-174 | S2 |
| T-176 | CRM: back-channel logout và ánh xạ sid → phiên | Điểm cuối, xác minh logout token, huỷ phiên Flask và phiên Mattermost | INT-SSO-01.04, mục 5.2 | BE | 2 | T-174 | S2 |
| T-177 | CRM: require_acr cho chức năng tài chính và quản trị phân quyền | Gắn decorator vào duyệt chi, dòng tiền, COD, TCKT, phân quyền; kiểm thử | INT-SSO-01.05, TC-SSO-24 | BE | 2 | T-174 | S3 |
| T-178 | CRM: nhận iam.user.deactivated, iam.user.migrated; khoá chat | Gọi logic khoá hiện có, khoá Mattermost | INT-SSO-01.08 | BE | 1,5 | T-148, T-174 | S3 |
| T-179 | CRM: PWA, web push và lưu nháp khi phiên hết hạn | Kiểm tra PWA với phiên OIDC, xử lý hết hạn | INT-SSO-01.12 | FE | 1,5 | T-174 | S3 |
| T-180 | CRM: kiểm thử hồi quy toàn bộ và bổ sung kiểm thử auth | 149 + 46 bộ kiểm hiện có đạt; kiểm thử 3 chế độ AUTH_MODE | INT-SSO-01.11 | QA | 2 | T-175, T-176 | S3 |
| T-181 | Khoá super_admin, tạo 2 tài khoản adm- có quyền quản trị CRM | Thực hiện có biên bản | INT-SSO-01.10, FR-SSO-06.11 | DO | 0,5 | T-174 | S3 |
| T-182 | Đợt Dọn dẹp: gỡ API verify, tắt SPI legacy-crm, xoá cột mật khẩu CRM | Di trú CSDL CRM có sao lưu trước | FR-SSO-14.08 | BE | 1 | T-150 | Đợt 4 |
| T-183 | Mattermost giai đoạn 2: OIDC trực tiếp hoặc cấu hình kiểu GitLab | Theo QĐ-SSO-09 | Mục 5.2 | BE | 3 | T-182 | Sau (C) |

Cộng nhóm E07: **23,0 ngày công** (chưa tính 3 ngày công việc mức Could hoặc Phương án B).

### E08. Bảng quản trị iam-console (React)

| Mã | Task | Đầu ra, tiêu chí hoàn thành | Liên kết SRS | Vai trò | Ngày công | Phụ thuộc | Sprint |
|---|---|---|---|---|---|---|---|
| T-191 | Khung iam-console: đăng nhập OIDC (acr mrc-phr), bố cục, menu, phân quyền màn hình | Ứng dụng React + Vite, gọi API iam-sync | Mục 3.2 | FE | 3 | T-152 | S2 |
| T-192 | Danh sách người dùng và tạo thủ công | MH-20, 21 | FR-SSO-06.07, 06.09 | FE | 3 | T-191 | S3 |
| T-193 | Chi tiết người dùng, khoá/buộc đăng xuất, đặt lại MFA | MH-22, 23 | FR-SSO-02.10, 05.06, 06.10 | FE | 3 | T-191 | S3 |
| T-194 | Vòng đời từ Nhân sự: xem trước nghỉ việc và kết quả | MH-24, 25 | FR-SSO-06.04, 06.05 | FE | 2,5 | T-146, T-191 | S3 |
| T-195 | Nhóm và cơ cấu tổ chức | MH-26 | FR-SSO-07.* | FE | 2 | T-145, T-191 | S3 |
| T-196 | Ứng dụng kết nối: danh sách và trình hướng dẫn 3 bước | MH-34, 27, 28, 29 | FR-SSO-08.* | FE | 4 | T-153, T-191 | S3 |
| T-197 | Tài khoản dịch vụ và xoay vòng bí mật | MH-30 | FR-SSO-09.* | FE | 2 | T-196 | S4 |
| T-198 | Chính sách bảo mật và IdP ngoài | MH-31, 32 | FR-SSO-10.*, 03.* | FE | 2,5 | T-153, T-191 | S4 |
| T-199 | Sự kiện đăng nhập và cảnh báo | MH-33 | FR-SSO-12.05 | FE | 2,5 | T-151, T-191 | S3 |
| T-200 | Chuyển đổi từ CRM | MH-35 | FR-SSO-14.06, 14.07 | FE | 2 | T-150, T-191 | S3 |
| T-201 | Màn hình phê duyệt hai người | Hộp việc chờ duyệt cho iam.approver | FR-SSO-08.05, 10.05 | FE | 1,5 | T-153, T-191 | S3 |

Cộng nhóm E08: **28,0 ngày công**.

### E09. Kiểm thử, hiệu năng và bảo mật

| Mã | Task | Đầu ra, tiêu chí hoàn thành | Liên kết SRS | Vai trò | Ngày công | Phụ thuộc | Sprint |
|---|---|---|---|---|---|---|---|
| T-211 | Kế hoạch kiểm thử và dữ liệu thử (bản sao ẩn danh 182 tài khoản) | Kế hoạch, kịch bản TC-SSO-01…27 chi tiết, script ẩn danh | Mục 12 | QA | 2 | T-103 | S1 |
| T-212 | Kiểm thử đầu cuối Playwright cho LU-01…LU-14 | Bộ kiểm thử chạy trên CI | Mục 12.1 | QA | 5 | T-123, T-174 | S2–S4 |
| T-213 | Kiểm thử chuyển đổi trên staging | Nhập hai lần, 20 tài khoản đăng nhập lần đầu, kiểm tra không gọi lại CRM | FR-SSO-14 tiêu chí | QA | 1,5 | T-149, T-132 | S2 |
| T-214 | Kiểm thử tải k6 | 20 đăng nhập/giây, báo cáo p95 | NFR-SSO-03, TC-SSO-25 | QA | 1,5 | T-112 | S3 |
| T-215 | Quét bảo mật tự động OWASP ZAP và rà soát ASVS mức 2 | Báo cáo, xử lý phát hiện | SEC-SSO-01 | QA | 2 | T-121, T-191 | S4 |
| T-216 | Kiểm thử xâm nhập độc lập và xử lý phát hiện | Báo cáo bên thứ ba, xác nhận khắc phục | SEC-SSO-01 | DO | 3 | T-215 | S4 |
| T-217 | Diễn tập khôi phục từ sao lưu | Biên bản RTO thực tế | NFR-SSO-02, TC-SSO-26 | DO | 1 | T-108 | S4 |
| T-218 | Nghiệm thu người dùng (UAT) với CNTT, Kế toán, HCNS, một team kinh doanh | Biên bản UAT | Mục 12.3 | BA | 2 | T-212 | S4 |

Cộng nhóm E09: **18,0 ngày công**.

### E10. Chuyển đổi, đào tạo, vận hành và nghiệm thu

| Mã | Task | Đầu ra, tiêu chí hoàn thành | Liên kết SRS | Vai trò | Ngày công | Phụ thuộc | Sprint |
|---|---|---|---|---|---|---|---|
| T-221 | Quy chế an toàn thông tin về tài khoản, MFA, mất thiết bị; thông báo xử lý dữ liệu cá nhân | Dự thảo quy chế để Ban Giám đốc ban hành | Mục 10.3 | BA | 1,5 | T-101 | S2 |
| T-222 | Tài liệu hướng dẫn người dùng một trang (vi, km) và video 3 phút | Tài liệu và video | Mục 11.2 | BA | 2 | T-123 | S3 |
| T-223 | Runbook vận hành: khôi phục, xoay khoá, xử lý cảnh báo, nâng cấp, quay lui | Bộ runbook trong kho mã | NFR-SSO-02, 09, 11 | DO | 2 | T-108 | S4 |
| T-224 | Đợt 1 Thí điểm: chuẩn bị, hỗ trợ, tổng hợp phản hồi | 14 người dùng SSO, biên bản | Mục 11.1 | BA | 2 | T-175, T-123 | S3 |
| T-225 | Đợt 2 Song song: nhập toàn bộ, truyền thông, trực hỗ trợ 2 tuần, xử lý danh sách lỗi | Đạt điều kiện FR-SSO-14.07 | Mục 11.1 | BA | 4 | T-224 | S4 |
| T-226 | Đợt 3 Chỉ SSO: phê duyệt, chuyển cờ, theo dõi tăng cường | Biên bản chuyển đổi | Mục 11.1 | DO | 1,5 | T-225 | Đợt 3 |
| T-227 | Đào tạo quản trị viên định danh và bàn giao | Buổi đào tạo, quản trị viên tự làm mỗi runbook một lần | Mục 12.3 | BA | 1,5 | T-223 | S4 |
| T-228 | Quản lý dự án, họp sprint, báo cáo tiến độ cho MRC | Báo cáo hai tuần một lần | — | BA | 4 | — | S0–Đợt 4 |
| T-229 | Nghiệm thu phân hệ và đánh giá sau triển khai | Biên bản nghiệm thu, bài học kinh nghiệm | Mục 12.3 | BA | 1 | T-182, T-226 | Đợt 4 |

Cộng nhóm E10: **19,5 ngày công**.

## 3. Tổng hợp nỗ lực

### 3.1. Theo nhóm

| Nhóm | Tên | Số task | Ngày công (kế hoạch chính) | Ngày công ngoài kế hoạch (Could, PA B) |
|---|---|---|---|---|
| E00 | Bước 0 – Xử lý rủi ro tài khoản (làm ngay, chung cho mọi phương án) | 6 | 4,5 | 4 |
| E01 | Chuẩn bị và hạ tầng | 9 | 14 | — |
| E02 | Keycloak và cấu hình realm dạng mã | 9 | 15,5 | — |
| E03 | Theme đăng nhập và cổng tài khoản (Keycloakify) | 10 | 22 | — |
| E04 | Phần mở rộng Keycloak (SPI, Java) | 6 | 15,5 | — |
| E05 | Dịch vụ iam-sync (Python, FastAPI) | 15 | 38,5 | 3 |
| E06 | Thông báo | 3 | 4 | — |
| E07 | Tích hợp CRM Miracle và Chat Miracle | 13 | 23 | 3 |
| E08 | Bảng quản trị iam-console (React) | 11 | 28 | — |
| E09 | Kiểm thử, hiệu năng và bảo mật | 8 | 18 | — |
| E10 | Chuyển đổi, đào tạo, vận hành và nghiệm thu | 9 | 19,5 | — |
| | **Cộng** | **99** | **202,5** | **10** |

### 3.2. Theo vai trò

| Vai trò | Ngày công | Tỉ trọng |
|---|---|---|
| BA – Phân tích nghiệp vụ, quản lý dự án (tư vấn) | 22 | 11% |
| BE – Lập trình viên Python (iam-sync, CRM) | 62,5 | 31% |
| JV – Kỹ sư Keycloak/Java (realm, SPI) | 29,5 | 15% |
| FE – Lập trình viên giao diện React (theme, iam-console) | 50,5 | 25% |
| DO – DevOps, vận hành | 24 | 12% |
| QA – Kiểm thử viên | 14 | 7% |
| **Cộng** | **202,5** | 100% |

Tổng trên đã gồm Bước 0 (E00, 4,5 ngày công), chưa gồm T-006 của Phương án B. Cộng thêm dự phòng 15% cho rủi ro chưa lường hết (mã CRM chưa đọc, Keycloak SPI, bản dịch), tổng nỗ lực ước khoảng **232,5 ngày công**. Nếu MRC chọn phương án lai ở QĐ-SSO-10 (dùng Admin Console gốc của Keycloak cho T-196, T-197, T-198 và một phần T-152, T-153 ở đợt đầu), có thể giảm khoảng 15 đến 20 ngày công nhưng quản trị viên phải thao tác trên giao diện tiếng Anh kỹ thuật và không có kiểm soát hai người cho các thao tác đó.

## 4. Kế hoạch sprint và đội ngũ

Kế hoạch dưới đây theo Phương án A của QĐ-SSO-01 (SRS mục 14.1): Keycloak đưa vào vận hành ngay với CRM Miracle là ứng dụng đầu tiên. Nếu MRC chọn Phương án B, nhóm E00 có thêm T-006, các sprint S0 đến S2 giữ nguyên, còn các task chuyển đổi CRM (T-174 đến T-182, T-224 đến T-226) dời sang GĐ1 (quý I–II/2027) khi có từ hai ứng dụng mới dùng đăng nhập chung.

Kế hoạch giả định một đội gồm 1 BE, 1 JV (có thể là cùng một người có kinh nghiệm Java), 1 FE, 0,5 DO, 0,5 QA và tư vấn BA bán thời gian. Với đội khoảng 4,5 người toàn thời gian, năng lực mỗi sprint hai tuần vào khoảng 45 ngày công, tức khoảng 190 ngày công cho S0 đến S4. Con số này vừa khít với nỗ lực kế hoạch chính nên phần dự phòng 15% không nằm trong bốn sprint: nếu phát sinh, đội dùng khoảng thời gian 21/12/2026 đến 31/12/2026 (trước đợt Chỉ SSO) như một sprint đệm, hoặc MRC chọn phương án lai ở QĐ-SSO-10 để giảm khối lượng giao diện quản trị.

| Sprint | Thời gian | Mục tiêu sprint | Task chính | Kết quả kiểm chứng |
|---|---|---|---|---|
| S0 | 19/10 – 23/10/2026 | Chốt quyết định, quyền mã nguồn, hạ tầng staging | T-101…106 | Staging truy cập được qua HTTPS; biên bản chốt QĐ |
| S1 | 26/10 – 06/11/2026 | Keycloak chạy, realm dạng mã, trang đăng nhập và MFA cơ bản, khung iam-sync, API phía CRM, thư viện mrc-oidc | T-107, 110–116, 120–122, 141–142, 171–173, 211 | Đăng nhập được ứng dụng thử bằng passkey/TOTP trên staging |
| S2 | 09/11 – 20/11/2026 | SPI, vòng đời, chuyển đổi, OIDC trong CRM, kích hoạt, quên mật khẩu, cổng tài khoản | T-118, 123–128, 131–135, 143–145, 148–149, 152, 161–162, 174–176, 191, 213, 221 | Kiểm thử chuyển đổi đạt trên staging; CRM đăng nhập SSO ở chế độ legacy/parallel |
| S3 | 23/11 – 04/12/2026 | Thí điểm 14 người; nghỉ việc, cảnh báo, phê duyệt, phần lớn iam-console | T-117, 129, 136, 146–147, 150–153, 163, 177–181, 192–196, 199–201, 214, 222, 224 | Đợt 1 Thí điểm kết thúc không lỗi chặn |
| S4 | 07/12 – 18/12/2026 | Song song toàn công ty; hoàn thiện quản trị, bảo mật, runbook, UAT | T-109, 154, 197–198, 212, 215–218, 223, 225, 227 | Đạt điều kiện Chỉ SSO; biên bản UAT; báo cáo kiểm thử xâm nhập |
| Đợt 3 | 04/01/2027 | Chuyển CRM sang Chỉ SSO, theo dõi 2 tuần | T-226 | Hai tuần không sự cố mức cao |
| Đợt 4 | 18/01/2027 | Dọn dẹp và nghiệm thu | T-182, 229 | Biên bản nghiệm thu phân hệ |

**Đường găng.** T-005 → T-101 → T-104 → T-110 → T-111 → T-112 → T-132 (SPI di chuyển mật khẩu) → T-149 (nhập tài khoản) → T-213 (kiểm thử chuyển đổi) → T-224 (thí điểm) → T-225 (song song) → T-226 (Chỉ SSO). Song song với nhánh này là nhánh phía CRM: T-103 → T-171, T-172 → T-173 → T-174 → T-175. Bất kỳ chậm trễ nào ở việc lấy quyền kho mã CRM (T-005, T-103) sẽ đẩy lùi toàn bộ lịch, vì vậy đây là việc cần MRC xử lý ngay trong tuần (trùng với khuyến nghị A1 của báo cáo hiện trạng).

## 5. Định nghĩa hoàn thành (Definition of Done)

Một task chỉ được coi là hoàn thành khi đáp ứng đủ các điều kiện sau. Mã đã được rà soát bởi ít nhất một người khác và gộp vào nhánh chính qua pull request. Kiểm thử đơn vị và tích hợp liên quan đạt trên CI; với iam-sync, độ phủ của phần logic thay đổi không thấp hơn 80%. Cấu hình realm thay đổi nằm trong kho mã dưới dạng tệp, không phải thao tác tay. Màn hình khớp đặc tả ở mục 6 của SRS (trường, hành động, quy tắc), hiển thị đúng ở 360 px và 1440 px, có đủ ba tệp ngôn ngữ (bản dịch tiếng Khmer có thể bổ sung ở T-129). Nhật ký không ghi dữ liệu bí mật. Tài liệu kỹ thuật hoặc runbook liên quan được cập nhật. Task đã được triển khai lên staging và người phụ trách kiểm thử xác nhận tiêu chí ở cột "Đầu ra".

## 6. Rủi ro của kế hoạch

| Rủi ro | Ảnh hưởng | Biện pháp |
|---|---|---|
| Chưa lấy được quyền kho mã và quyền triển khai CRM sau khi Leader IT nghỉ | Chặn toàn bộ nhánh tích hợp CRM | Làm ngay T-005 (Bước 0); nếu chậm, đội vẫn làm được E02–E05 và ứng dụng thử, rồi tích hợp CRM sau |
| Đội thiếu kinh nghiệm viết SPI Keycloak | Chậm T-131…T-136 | Ưu tiên dùng tính năng có sẵn của Keycloak 26 (mã dự phòng, passkey có điều kiện); tham khảo dự án keycloak-user-migration; dành thời gian thử nghiệm ở S1 |
| Nhiều tài khoản CRM thiếu email hoặc dùng chung | Kéo dài đợt Song song | Chạy đối chiếu (T-149) sớm ở S2 để HCNS có ba tuần bổ sung dữ liệu |
| Nhân viên không có thiết bị hỗ trợ passkey | Nhóm nhạy cảm không đăng nhập được | Khảo sát thiết bị ở S1, mua khoá FIDO2 (QĐ-SSO-06) |
| Máy chủ hiện có thiếu tài nguyên khi thêm Keycloak | Ảnh hưởng hiệu năng CRM | Đo tài nguyên ở S0; tách máy chủ theo QĐ-SSO-08 |
| Trùng kỳ chốt sổ cuối năm | Kế toán phản đối thay đổi | Kế toán tham gia thí điểm từ S3 để ổn định trước; Chỉ SSO sau Tết Dương lịch |
