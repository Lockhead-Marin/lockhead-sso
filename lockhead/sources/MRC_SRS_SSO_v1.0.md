# ĐẶC TẢ YÊU CẦU PHẦN MỀM (SRS)
# PHÂN HỆ SYS-01 – CỔNG ĐỊNH DANH VÀ ĐĂNG NHẬP MỘT LẦN (SSO) CỦA MRC

| Thuộc tính | Nội dung |
|---|---|
| Mã tài liệu | MRC-SRS-SSO |
| Phiên bản | 1.0 (dự thảo để rà soát) |
| Ngày lập | 13/10/2026 |
| Phân hệ | SYS-01 Cổng định danh và đăng nhập một lần, tiền tố mã `SSO` |
| Tài liệu gốc | Thiết kế 10 hệ thống dùng chung, bản 1.1 ngày 12/10/2026: Quyển 1 chương V (chức năng SSO-F01…F13), Quyển 2 chương về SYS-01 (33 màn hình SSO-MH-01…33, 13 luồng SSO-LU-01…13) |
| Đầu vào hiện trạng | Báo cáo phân tích hiện trạng CNTT MRC ngày 12/10/2026 (hồ sơ bàn giao IT, CRM Miracle) |
| Tài liệu kèm theo | Thư mục `giao-dien/` (36 giao diện mẫu và sơ đồ kiến trúc), tệp `MRC_SSO_Danh-sach-task.md` (danh sách task, ước lượng, kế hoạch sprint) |
| Trạng thái | Chờ MRC và đội phát triển rà soát; các quyết định cần chốt nằm ở mục 14 |
| Đồng bộ | Tham số phiên (30 phút không hoạt động, tối đa 10 giờ), thời hạn lưu nhật ký (13 tháng tra cứu, 5 năm lưu trữ) và hệ mã QĐ-SSO-01…06 thống nhất với tài liệu thiết kế SYS-01 bản tách ngày 13/10/2026 |

---

## Mục lục

1. Giới thiệu
2. Mô tả tổng quan
3. Kiến trúc giải pháp
4. Yêu cầu chức năng
5. Yêu cầu tích hợp với hệ thống hiện có
6. Yêu cầu giao diện người dùng (36 màn hình, 14 luồng)
7. Mô hình dữ liệu
8. Giao diện lập trình (API), token và sự kiện
9. Yêu cầu phi chức năng
10. An toàn thông tin và tuân thủ
11. Kế hoạch chuyển đổi và triển khai
12. Kiểm thử và tiêu chí nghiệm thu
13. Ma trận truy vết
14. Vấn đề mở và quyết định cần chốt
- Phụ lục A. Cấu hình mẫu
- Phụ lục B. Bảng thuật ngữ

---

## 1. Giới thiệu

### 1.1. Mục đích của tài liệu

Tài liệu này đặc tả đầy đủ các yêu cầu để đội phát triển xây dựng, cấu hình, tích hợp và đưa vào vận hành phân hệ đầu tiên của chương trình chuyển đổi số MRC, đó là Cổng định danh và đăng nhập một lần (SYS-01, gọi tắt là SSO). Bộ thiết kế hệ thống dùng chung đã xác định SSO làm gì ở mức chức năng; tài liệu này đi thêm một bước, chi tiết hoá từng chức năng thành các yêu cầu có mã số, có tiêu chí nghiệm thu đo được, có đặc tả màn hình đến từng trường, có mô hình dữ liệu, giao diện lập trình và kế hoạch chuyển đổi, đủ để lập trình viên bắt tay vào làm và kiểm thử viên viết được kịch bản kiểm thử mà không phải hỏi lại.

Một điểm quan trọng là tài liệu được viết sau khi có hồ sơ bàn giao của phòng IT MRC. Hồ sơ cho thấy MRC không phải là doanh nghiệp "chưa có gì": hệ thống CRM Miracle tự phát triển đang phục vụ khoảng 180 tài khoản, đã có đăng nhập, phân quyền theo cây tổ chức và đăng nhập một lần sang Chat Miracle (Mattermost). Vì vậy SRS này không mô tả một cổng định danh xây trên nền trống, mà mô tả cách **đưa Keycloak vào làm nguồn định danh duy nhất và chuyển dần đăng nhập của CRM Miracle sang đó mà không làm gián đoạn công việc của nhân viên**. Những chỗ khác biệt so với thiết kế gốc được ghi rõ ở mục 2.3.

### 1.2. Đối tượng đọc

Tài liệu phục vụ bốn nhóm người đọc. Ban Giám đốc MRC đọc mục 1, 2, 11 và 14 để nắm phạm vi, lộ trình và các quyết định cần chốt. Đội phát triển và vận hành (Phòng CNTT MRC hoặc đơn vị thi công) đọc toàn bộ, đặc biệt mục 3 đến 9 và tệp danh sách task. Kiểm thử viên dùng các tiêu chí nghiệm thu ở mục 4, kịch bản ở mục 12 và đặc tả màn hình ở mục 6. Bộ phận Hành chính – Nhân sự và Kế toán đọc mục 4.6, 5.3 và 11 vì họ là người trực tiếp chịu tác động của quy trình vào làm, nghỉ việc và yêu cầu passkey.

### 1.3. Phạm vi sản phẩm

Trong phạm vi của SRS này, phân hệ SSO bao gồm:

- **Một máy chủ định danh Keycloak** với realm `mrc` dành cho nhân viên, cộng tác viên và tài khoản dịch vụ, cung cấp OpenID Connect (OIDC), OAuth 2.0 và SAML 2.0 cho mọi ứng dụng nội bộ.
- **Trang đăng nhập và các trang tự phục vụ** (đăng nhập, xác thực hai lớp, kích hoạt, quên mật khẩu, cổng tài khoản cá nhân) theo nhận diện MRC, giao diện tiếng Việt, có tiếng Anh và tiếng Khmer cho nhân sự tại Campuchia.
- **Bảng quản trị định danh** cho Phòng CNTT: người dùng, nhóm và cơ cấu tổ chức, vòng đời từ nhân sự, ứng dụng kết nối, tài khoản dịch vụ, chính sách, IdP ngoài, sự kiện đăng nhập và màn hình chuyển đổi từ CRM.
- **Dịch vụ iam-sync** tự phát triển bằng Python (FastAPI) để đồng bộ vòng đời tài khoản từ phân hệ Nhân sự của CRM Miracle, điều phối đợt chuyển đổi, lập lịch vô hiệu hoá, phát sự kiện `iam.*` và cung cấp API tiện ích.
- **Các phần mở rộng Keycloak (SPI)**: bộ lắng nghe sự kiện đẩy nhật ký, trình xác thực di chuyển mật khẩu từ CRM, bước bắt buộc chọn phương thức MFA và mã dự phòng.
- **Tích hợp ứng dụng đầu tiên**: CRM Miracle (client `crm-miracle`) và Chat Miracle (Mattermost), kèm mẫu tích hợp và thư viện dùng lại cho các ứng dụng sau (bảng điều hành CEO, Grafana, phần mềm kế toán).

Ngoài phạm vi: quyết định người dùng được làm gì trong từng ứng dụng (thuộc SYS-02 Cổng phân quyền; trong giai đoạn này CRM Miracle tiếp tục dùng RBAC của chính nó), định danh khách hàng mua hàng (realm riêng, GĐ3), hệ thống thông báo tập trung SYS-03 và nhật ký kiểm toán bất biến SYS-08 ở dạng đầy đủ (SRS này chỉ yêu cầu bản tinh gọn đủ dùng, mục 5.5).

### 1.4. Quy ước mã trong tài liệu

Tài liệu dùng lại toàn bộ mã của bộ thiết kế để bảo đảm truy vết hai chiều, và bổ sung các mã yêu cầu chi tiết như bảng dưới.

| Mã | Ý nghĩa | Ví dụ |
|---|---|---|
| `SSO-Fxx` | Chức năng, kế thừa Quyển 1 (F01…F13); F14 bổ sung trong SRS | SSO-F02 Xác thực đa yếu tố |
| `FR-SSO-xx.yy` | Yêu cầu chức năng chi tiết thứ yy của chức năng xx | FR-SSO-02.03 |
| `SSO-MH-NN` | Màn hình, kế thừa Quyển 2 (01…33); 34–36 bổ sung trong SRS | SSO-MH-36 |
| `SSO-LU-NN` | Luồng màn hình, kế thừa Quyển 2 (01…13); LU-14 bổ sung | SSO-LU-14 |
| `INT-SSO-xx` | Yêu cầu tích hợp với hệ thống hiện có | INT-SSO-01 CRM Miracle |
| `NFR-SSO-xx` | Yêu cầu phi chức năng | NFR-SSO-03 Hiệu năng |
| `SEC-SSO-xx` | Yêu cầu an toàn thông tin | SEC-SSO-05 |
| `TC-SSO-xx` | Kịch bản kiểm thử nghiệm thu | TC-SSO-12 |
| `QĐ-SSO-xx` | Quyết định cần MRC chốt | QĐ-SSO-03 |
| `T-xxx` | Task triển khai trong tệp danh sách task | T-205 |

Mức ưu tiên dùng phương pháp MoSCoW: **M** (Must, bắt buộc có trước khi vận hành chính thức), **S** (Should, nên có trong phạm vi lần này), **C** (Could, có thể lùi sang đợt sau nếu thiếu nguồn lực), **W** (Won't, ghi nhận nhưng không làm trong lần này).

### 1.5. Tài liệu tham chiếu

1. MRC – Thiết kế các hệ thống dùng chung, Quyển 1: Thuyết minh và đặc tả chức năng, bản 1.1 (12/10/2026), chương V SYS-01.
2. MRC – Thiết kế các hệ thống dùng chung, Quyển 2: Đặc tả giao diện, bản 1.1 (12/10/2026), phần SYS-01.
3. MRC – Phân tích hiện trạng hệ thống CNTT (12/10/2026) và phụ lục bàn giao IT ngày 07/10/2026.
4. MRC – Đối chiếu kiến trúc với giải pháp mã nguồn mở (12/10/2026).
5. OpenID Connect Core 1.0, OIDC Back-Channel Logout 1.0, OAuth 2.0 Security Best Current Practice (RFC 9700), PKCE (RFC 7636), Token Exchange (RFC 8693), SCIM 2.0 (RFC 7643/7644), WebAuthn Level 2.
6. NIST SP 800-63B (chính sách mật khẩu và mức đảm bảo xác thực); OWASP ASVS 4.0 mức 2.
7. Nghị định 13/2023/NĐ-CP về bảo vệ dữ liệu cá nhân; Luật An ninh mạng 2018; quy định lưu trữ chứng từ kế toán (Luật Kế toán 2015).
8. Tài liệu Keycloak 26.x (Server Administration, Server Developer – SPI), Keycloakify.

---

## 2. Mô tả tổng quan

### 2.1. Bối cảnh hiện trạng liên quan đến định danh

Theo hồ sơ bàn giao, toàn bộ việc đăng nhập nội bộ của MRC hiện nằm trong module `auth` của CRM Miracle (ứng dụng Flask, PostgreSQL 16, chạy bằng docker compose trên máy chủ 157.66.26.130, đứng sau Caddy). CRM lưu tài khoản, vai trò, quyền và cây tổ chức trong khoảng mười bảng `users`, `roles`, `permissions`, `role_*`, `user_*`, `org_*`, `password_*`, `audit_*`; quyền được kiểm tra bằng decorator `require_permission(code, scope=…)` với khoảng 650 lượt dùng. Module `mattermost_sso` cho phép người dùng đã đăng nhập CRM vào thẳng Chat Miracle, đồng thời khoá tài khoản chat khi cần. Module `user` lập tài khoản cho nhân viên thử việc, còn module `resignations` xử lý nghỉ việc qua ba cấp duyệt và khoá tài khoản.

Cách làm này chạy được, nhưng có năm điểm yếu trực tiếp dẫn tới yêu cầu xây SSO. Thứ nhất, không có xác thực đa yếu tố, trong khi CRM chứa các chức năng tài chính nhạy cảm như duyệt chi năm bước, dòng tiền, đối soát COD và chốt sổ. Thứ hai, chỉ có một tài khoản `super_admin` dùng chung và người giữ vừa nghỉ việc. Thứ ba, mọi ứng dụng mới (bảng điều hành CEO, phần mềm kế toán, công cụ dữ liệu) sẽ phải tự làm đăng nhập riêng hoặc dựa vào CRM, khiến CRM trở thành điểm nghẽn. Thứ tư, không có nhật ký đăng nhập tập trung để phát hiện bất thường. Thứ năm, việc khoá tài khoản khi nghỉ việc phụ thuộc vào thao tác trong từng hệ thống.

### 2.2. Tầm nhìn sản phẩm

Sau khi hoàn thành, mỗi nhân viên MRC có đúng một tài khoản, đăng nhập một lần tại địa chỉ `sso.miraclegroup.vn` và từ đó vào được CRM Miracle, Chat Miracle và mọi ứng dụng mới mà không phải nhập lại mật khẩu. 100% tài khoản có xác thực hai lớp; người làm kế toán, quản trị hệ thống và Ban Giám đốc bắt buộc dùng passkey, là loại xác thực không bị lừa lấy mã. Khi Bộ phận Nhân sự ghi nhận một người nghỉ việc trong CRM, quyền truy cập của người đó vào mọi ứng dụng chấm dứt trong vòng 15 phút kể từ thời điểm hiệu lực. Phòng CNTT có một nơi duy nhất để xem ai đăng nhập vào đâu, lúc nào, từ thiết bị nào và xử lý cảnh báo.

Về mặt kiến trúc, SSO là nền móng để các phân hệ sau (SYS-02 phân quyền, SYS-09 cổng làm việc, SYS-10 bảng điều hành CEO, phân hệ kế toán) không phải giải lại bài toán "ai đang thao tác". Đây là lý do SSO được chọn làm phân hệ đầu tiên dù chưa trực tiếp tạo ra báo cáo cho CEO.

### 2.3. Điều chỉnh so với bộ thiết kế gốc

Bộ thiết kế hệ thống dùng chung được lập trên giả định doanh nghiệp xây mới, có HRM riêng, chạy Kubernetes và có đội vận hành bốn đến sáu người. Hiện trạng thật khác ở nhiều điểm, nên SRS điều chỉnh như sau, nhưng giữ nguyên mã chức năng và mã màn hình để không phá truy vết.

| Nội dung | Thiết kế gốc (Q1, Q2) | Điều chỉnh trong SRS | Lý do |
|---|---|---|---|
| Hạ tầng | Keycloak tối thiểu 2 bản sao trên Kubernetes, PostgreSQL được quản lý, Infinispan phân tán | Keycloak 1 bản chạy bằng docker compose trên máy chủ hiện có, CSDL PostgreSQL riêng; thiết kế sẵn để thêm bản sao thứ hai | Đội IT 2–3 người, chưa có Kubernetes; quy mô 180 người dùng không cần cụm |
| Nguồn sự thật nhân sự | HRM gửi sự kiện SCIM 2.0 | Phân hệ Nhân sự của CRM Miracle (module `user`, `org`, `resignations`) là nguồn; iam-sync đọc thay đổi qua webhook và API nội bộ của CRM; giao diện SCIM giữ lại cho HRM tương lai | MRC chưa có HRM riêng; CRM đã quản lý vào làm, thử việc, nghỉ việc |
| Ứng dụng kết nối đầu tiên | ERP kế toán, OMS, WMS, cổng làm việc | CRM Miracle, Chat Miracle; sau đó bảng điều hành CEO, Grafana, phần mềm kế toán | Đây là các ứng dụng đang có hoặc sắp có thật |
| Phân quyền trong ứng dụng | SYS-02 quyết định | CRM giữ RBAC hiện có; token chỉ mang danh tính và nhóm thô | SYS-02 chưa xây; không làm xáo trộn 650 điểm kiểm tra quyền |
| Hàng đợi sự kiện | Kafka | Bảng outbox trong CSDL iam + webhook có ký HMAC tới bên tiêu thụ; chuyển Kafka khi có SYS-04 | Không thêm Kafka chỉ cho một phân hệ |
| Nhật ký và cảnh báo | SYS-08 đầy đủ | Bảng sự kiện trong CSDL iam, quy tắc cảnh báo chạy trong iam-sync, đẩy Loki nếu có | SYS-08 chưa xây |
| Thông báo | SYS-03 | SMTP hiện có (Zoho) và bot Mattermost qua một lớp gửi trong iam-sync | SYS-03 chưa xây |
| IdP ngoài | Google Workspace hoặc Microsoft 365 bắt buộc có ở GĐ0 | Tuỳ chọn, phụ thuộc QĐ-SSO-07 | Chưa xác nhận MRC dùng email doanh nghiệp nào |
| Chuyển đổi tài khoản cũ | Không có | Thêm chức năng SSO-F14, màn hình SSO-MH-35, 36 và luồng SSO-LU-14 | 180 tài khoản CRM đang dùng hằng ngày |
| Danh mục ứng dụng | Không có màn hình danh sách | Thêm SSO-MH-34 | Cần điểm vào và theo dõi trạng thái tích hợp |
| Tên miền | `mrc.vn` (minh hoạ) | `miraclegroup.vn` (tên miền thật của CRM), tên máy chủ định danh đề xuất `sso.miraclegroup.vn` | Chờ xác nhận ở QĐ-SSO-03 |
| Ngôn ngữ | Tiếng Việt, tiếng Anh | Thêm tiếng Khmer cho trang đăng nhập và trang tự phục vụ | CRM đang có giao diện tiếng Khmer cho nhân sự Campuchia |

Về trình tự triển khai, tài liệu thiết kế SYS-01 bản tách (13/10/2026) đề xuất ở QĐ-SSO-01 làm Bước 0 (xử lý tài khoản đặc quyền, bật MFA trong CRM) rồi chỉ đưa Keycloak vào vận hành khi có từ hai ứng dụng mới. SRS giữ Bước 0, nhưng khuyến nghị đưa Keycloak vào vận hành ngay với CRM Miracle là ứng dụng đầu tiên, vì người dùng đã chọn SSO là phân hệ xây trước và CRM là nơi duy nhất hiện chứa chức năng tài chính cần passkey. Hai phương án và lý do được trình bày ở mục 14.1 để MRC quyết định; yêu cầu và màn hình trong SRS áp dụng cho cả hai, chỉ lịch thay đổi.

Trong các giao diện mẫu, khái niệm "HRM" và nhãn "Nguồn: HRM" được hiểu là nguồn dữ liệu nhân sự; ở giai đoạn này nguồn đó chính là phân hệ Nhân sự của CRM Miracle. Các nhân vật mẫu (Lê Thu Hà, Trần Bảo Ngọc, Đỗ Khánh Linh…) và số liệu trên giao diện là minh hoạ.

### 2.4. Người dùng và vai trò

| Vai trò | Mô tả | Số lượng ước tính | Mức xác thực yêu cầu |
|---|---|---|---|
| Nhân viên | Người dùng nội bộ có hồ sơ trong Nhân sự CRM | ~165 | MFA tối thiểu TOTP (`mrc-mfa`) |
| Nhân viên nhóm nhạy cảm | Kế toán, thủ quỹ, người duyệt chi, Ban Giám đốc, quản trị hệ thống | ~19 | Passkey bắt buộc (`mrc-phr`) |
| Cộng tác viên, thời vụ | Có thời hạn; gồm CTV Campuchia, khối OUTSOURCE | ~15 | Như nhân viên; tài khoản có ngày hết hạn tối đa 180 ngày |
| Quản trị định danh (`iam.admin`) | Phòng CNTT, tối thiểu hai người đương nhiệm, dùng tài khoản đặc quyền riêng tiền tố `adm-` | 2–3 | Passkey hoặc khoá bảo mật FIDO2 |
| Người duyệt thay đổi (`iam.approver`) | Người thứ hai phê duyệt thay đổi production (chính sách, client) | 1–2 | Passkey |
| Người kiểm tra (`iam.auditor`) | Xem cấu hình, sự kiện, báo cáo; không sửa | 1–2 | Passkey |
| Bộ phận Hành chính – Nhân sự | Gián tiếp: thao tác vào làm, chuyển đơn vị, nghỉ việc trong CRM sinh sự kiện cho iam-sync | 2–3 | Như nhân viên |
| Ứng dụng kết nối | CRM Miracle, Chat Miracle và các ứng dụng sau | 2 → 6 | Không áp dụng |
| Tài khoản dịch vụ | Hệ thống gọi API của hệ thống khác | 3 → 10 | Client credentials hoặc `private_key_jwt` |

### 2.5. Môi trường vận hành

Môi trường production chạy trên máy chủ hiện có 157.66.26.130 (Ubuntu, docker compose, Caddy 2 chạy bằng systemd đảm nhiệm TLS) hoặc một máy chủ ảo riêng cùng trung tâm dữ liệu nếu MRC chọn tách (QĐ-SSO-08). Cần thêm môi trường staging (có thể là một máy ảo nhỏ hoặc một project compose riêng trên cùng máy với realm `mrc-staging`) và môi trường phát triển chạy trên máy lập trình viên bằng docker compose. Trình duyệt hỗ trợ: Chrome, Edge, Safari, Firefox hai phiên bản lớn gần nhất; điện thoại Android 10 trở lên và iOS 16 trở lên. Passkey yêu cầu thiết bị hỗ trợ WebAuthn (Windows Hello, Touch ID, Face ID, Android có khoá màn hình, hoặc khoá bảo mật USB/NFC).

### 2.6. Ràng buộc thiết kế và triển khai

1. Dùng Keycloak bản cộng đồng (giấy phép Apache 2.0), phiên bản 26.x LTS; không sửa mã nguồn lõi, chỉ mở rộng qua SPI và theme.
2. Phần tự phát triển dùng Python 3.12 (khớp kỹ năng đội hiện có), FastAPI cho iam-sync, Java 21 cho SPI Keycloak, React thông qua Keycloakify cho theme đăng nhập.
3. Chỉ chấp nhận luồng Authorization Code kèm PKCE (S256) cho người dùng; cấm luồng Implicit và Resource Owner Password Credentials.
4. Ứng dụng web phải tích hợp theo mẫu BFF: trình duyệt không giữ access token.
5. Không làm thay đổi cơ chế phân quyền của CRM Miracle trong phạm vi này.
6. Mọi thay đổi cấu hình realm được quản lý dưới dạng mã (tệp cấu hình trong kho git công ty, áp bằng công cụ keycloak-config-cli), không chỉnh tay trên production trừ thao tác vận hành có ghi nhật ký.
7. Mã nguồn đặt trong GitHub Organization của công ty, không đặt ở tài khoản cá nhân (rủi ro A1 của báo cáo hiện trạng).

### 2.7. Giả định và phụ thuộc

| Mã | Giả định hoặc phụ thuộc | Ảnh hưởng nếu sai |
|---|---|---|
| GĐ-SSO-01 | Hầu hết nhân viên có email công ty dạng `@miraclegroup.vn` hoặc ít nhất một email đã xác minh trong hồ sơ CRM | Nếu không, luồng quên mật khẩu chuyển sang xác minh qua tin nhắn Mattermost và HCNS hỗ trợ (FR-SSO-04.07) |
| GĐ-SSO-02 | Đội IT MRC kiểm soát được kho mã CRM Miracle và quyền triển khai sau bàn giao | Không sửa được CRM thì không tích hợp được INT-SSO-01 |
| GĐ-SSO-03 | Mật khẩu trong bảng `users` của CRM được băm bằng thuật toán chuẩn (werkzeug pbkdf2 hoặc scrypt) | Trình xác thực di chuyển vẫn hoạt động vì xác minh qua API của CRM, không đọc bản băm |
| GĐ-SSO-04 | Máy chủ có đủ tài nguyên cho thêm khoảng 1,5 GB RAM và 1 vCPU | Nếu không, tách Keycloak sang máy chủ riêng (QĐ-SSO-08) |
| GĐ-SSO-05 | Nhân sự nhóm passkey có máy tính hoặc điện thoại hỗ trợ WebAuthn; MRC mua khoá bảo mật dự phòng cho quản trị viên | Thiếu thiết bị thì phải mua khoá FIDO2 (khoảng 25–40 USD/chiếc) |
| PT-SSO-01 | SMTP hiện có của CRM gửi được email từ địa chỉ `no-reply@miraclegroup.vn` | Cần cấu hình SPF, DKIM cho tên miền |

---

## 3. Kiến trúc giải pháp

### 3.1. Sơ đồ triển khai

![KT-01 Kiến trúc triển khai Cổng định danh trên hạ tầng hiện có](giao-dien/KT-01_kien-truc-trien-khai.jpg)

Hình trên cho thấy các thành phần mới (màu xanh lam và tím) đặt cạnh CRM Miracle và Mattermost trên cùng máy chủ. Caddy tiếp nhận mọi kết nối HTTPS và chuyển `sso.miraclegroup.vn` vào container Keycloak; đường dẫn quản trị `/admin` chỉ mở cho dải IP văn phòng hoặc VPN. Keycloak lưu cấu hình, người dùng và phiên trong CSDL riêng `keycloak-db`. Dịch vụ iam-sync nói chuyện với Keycloak qua API quản trị bằng một tài khoản dịch vụ, đọc thay đổi nhân sự từ CRM và gửi sự kiện `iam.*` về các ứng dụng. CRM Miracle trở thành một client OIDC, còn Chat Miracle ở giai đoạn 1 vẫn tin tưởng CRM như hiện nay, nên không phải sửa Mattermost ngay.

### 3.2. Thành phần và công nghệ

| Thành phần | Công nghệ, phiên bản | Trách nhiệm | Tự xây hay có sẵn |
|---|---|---|---|
| Máy chủ định danh | Keycloak 26.x (Quarkus), chạy container chính thức `quay.io/keycloak/keycloak` | OIDC, SAML, phiên, MFA, passkey, IdP ngoài, API quản trị | Có sẵn, cấu hình |
| CSDL định danh | PostgreSQL 16 container `keycloak-db` | Lưu realm, người dùng, phiên bền; lược đồ `iam` cho iam-sync | Có sẵn |
| Theme đăng nhập | Keycloakify 11 + React 18, đóng gói thành tệp JAR theme `mrc` | Trang đăng nhập, MFA, kích hoạt, quên mật khẩu, thông báo lỗi theo nhận diện MRC, ba ngôn ngữ | Tự xây |
| Cổng tài khoản cá nhân | Theme account của Keycloak tuỳ biến (Keycloakify) | Màn hình SSO-MH-18, 19 | Tự xây phần giao diện |
| Bảng quản trị IAM | Ứng dụng web React nhỏ (`iam-console`) gọi API của iam-sync; Admin Console gốc của Keycloak chỉ dùng cho kỹ thuật | Màn hình SSO-MH-20…35 theo nghiệp vụ MRC, kiểm soát hai người | Tự xây (QĐ-SSO-10 về phương án dùng Admin Console gốc) |
| iam-sync | Python 3.12, FastAPI, SQLAlchemy 2, APScheduler, httpx | Đồng bộ vòng đời, chuyển đổi, lịch vô hiệu hoá, outbox sự kiện, quy tắc cảnh báo, API tiện ích, gửi thông báo | Tự xây |
| SPI `mrc-events` | Java 21, Keycloak EventListenerProvider | Ghi mọi sự kiện đăng nhập và quản trị vào bảng `iam.auth_event` | Tự xây (~300 dòng) |
| SPI `legacy-crm` | Java 21, Keycloak UserStorageProvider/Authenticator | Xác minh mật khẩu cũ với CRM một lần và lưu bản băm mới (di chuyển khi đăng nhập) | Tự xây, tham khảo dự án mã nguồn mở keycloak-user-migration |
| SPI `mrc-mfa` | Java 21, RequiredAction và Authenticator | Bước chọn phương thức MFA theo nhóm, mã dự phòng 10 mã, xác nhận chuyển đổi (SSO-MH-36) | Tự xây |
| Thư viện tích hợp | Python: Authlib cho Flask; mẫu cấu hình cho Mattermost, Grafana | Giúp ứng dụng tích hợp theo mẫu BFF thống nhất | Tự xây gói `mrc-oidc` |
| Cấu hình dưới dạng mã | keycloak-config-cli, tệp YAML trong kho `mrc-iam` | Tái lập realm ở mọi môi trường | Có sẵn |

### 3.3. Thiết kế realm `mrc`

Realm `mrc` chứa toàn bộ định danh nội bộ. Các tham số cốt lõi:

- **Tên đăng nhập**: giữ nguyên tên đăng nhập của CRM (ví dụ `linh.dk`), không phân biệt hoa thường; cho phép đăng nhập bằng email. Trường `email` là duy nhất trong realm.
- **Thuộc tính người dùng bổ sung** (User Profile của Keycloak): `employee_id` (mã nhân viên, khoá liên kết với Nhân sự CRM), `crm_user_id`, `org_unit_code`, `job_title`, `account_type` (`employee`, `contractor`, `privileged`, `service`), `expires_at`, `source` (`crm_hr`, `manual`), `sponsor_employee_id` (người bảo lãnh của cộng tác viên), `migration_state` (`pending`, `migrated`, `not_applicable`), `locale`. Các thuộc tính có nguồn từ Nhân sự CRM được khai báo chỉ quản trị viên và iam-sync được sửa, người dùng chỉ được xem.
- **Nhóm**: cây `/org/...` phản ánh cơ cấu tổ chức 5 cấp của CRM (khối, phòng, team…) do iam-sync quản lý; nhóm chức năng `/func/...` (ví dụ `/func/passkey-required`, `/func/finance-approvers`, `/func/oncall`) do quản trị viên quản lý.
- **Vai trò realm (thô)**: `staff`, `contractor`, `iam.admin`, `iam.approver`, `iam.auditor`. Vai trò nghiệp vụ chi tiết không nằm ở đây.
- **Client scope** dùng chung: `mrc.profile` (họ tên, mã nhân viên, đơn vị, chức danh), `mrc.org` (mã đơn vị, đường dẫn cây tổ chức), `mrc.groups` (nhóm thô).
- **Mức xác thực (ACR)**: `mrc-pwd` (chỉ mật khẩu, chỉ dùng nội bộ cho bước trung gian), `mrc-mfa` (mật khẩu + TOTP hoặc OTP email), `mrc-phr` (passkey hoặc khoá bảo mật FIDO2, chống lừa đảo). Ánh xạ ACR sang mức xác thực (Level of Authentication) cấu hình theo cơ chế step-up của Keycloak.
- **Luồng xác thực trình duyệt `browser-mrc`**: (1) Cookie phiên SSO; (2) Biểu mẫu tên đăng nhập và mật khẩu, có nhánh `legacy-crm` cho tài khoản `migration_state = pending`; (3) Có điều kiện theo nhóm: thành viên `/func/passkey-required` hoặc ứng dụng yêu cầu `mrc-phr` thì chỉ hiện WebAuthn passwordless; còn lại cho phép TOTP, WebAuthn hoặc OTP email (OTP email chỉ là phương án bổ sung); (4) Bước bắt buộc `mrc-select-mfa` nếu chưa có phương thức đạt yêu cầu; (5) Bước `mrc-recovery-codes` sau đăng ký lần đầu.
- **Thời gian phiên** (thống nhất với tài liệu thiết kế SYS-01 bản tách và Quyển 2): phiên SSO trên web hết hạn sau 30 phút không hoạt động, thời gian sống tối đa 10 giờ; "ghi nhớ thiết bị" 30 ngày chỉ cho nhóm không bắt buộc passkey; access token 5 phút; refresh token xoay vòng, nhàn rỗi 30 phút, tối đa 10 giờ; ứng dụng nhạy cảm yêu cầu xác thực lại sau 30 phút kể từ lần xác thực gần nhất (`max_age=1800`).
- **Khoá ký**: ES256 (ưu tiên) và RS256 cho ứng dụng cũ chỉ hỗ trợ RSA; xoay vòng 90 ngày, công bố trước 24 giờ, giữ khoá cũ thêm 24 giờ.

### 3.4. Mẫu tích hợp ứng dụng web (BFF)

Mọi ứng dụng web có máy chủ (CRM Miracle, bảng điều hành CEO, các ứng dụng mới) tích hợp theo cùng một khuôn:

1. Trình duyệt mở ứng dụng; nếu chưa có cookie phiên của ứng dụng, máy chủ ứng dụng sinh `state`, `nonce`, `code_verifier`, lưu vào phiên tạm và chuyển hướng tới `/realms/mrc/protocol/openid-connect/auth` kèm `code_challenge` (S256) và nếu cần `acr_values=mrc-phr`.
2. Keycloak xác thực người dùng (mục 4), rồi chuyển hướng về `redirect_uri` kèm `code` và `state`.
3. Máy chủ ứng dụng kiểm tra `state`, đổi `code` lấy token tại `/token` bằng bí mật client hoặc `private_key_jwt`, kiểm tra chữ ký ID token, `iss`, `aud`, `nonce`, `acr`.
4. Máy chủ ứng dụng tìm người dùng nội bộ theo `sub` (lần đầu thì theo `crm_user_id` hoặc `employee_id`, sau đó lưu `sub`), tạo phiên của ứng dụng và cấp cookie `HttpOnly; Secure; SameSite=Lax`. Access token và refresh token chỉ lưu phía máy chủ.
5. Khi người dùng đăng xuất ở ứng dụng, ứng dụng xoá phiên cục bộ và chuyển hướng tới `/logout` của Keycloak kèm `id_token_hint`; Keycloak gửi logout token tới địa chỉ back-channel của mọi ứng dụng khác mà phiên đã dùng.
6. Khi người dùng vào chức năng nhạy cảm (ví dụ duyệt chi trong CRM) mà phiên chưa đạt `mrc-phr`, ứng dụng chuyển hướng lại `/auth` với `acr_values=mrc-phr` và `max_age=1800` để xác thực tăng cường (step-up).

### 3.5. Môi trường và tên miền

| Môi trường | Tên miền đề xuất | Realm | Dữ liệu | Ghi chú |
|---|---|---|---|---|
| Phát triển | `localhost:8443` | `mrc-dev` | Dữ liệu giả lập | docker compose trên máy lập trình viên |
| Staging/UAT | `sso-uat.miraclegroup.vn` | `mrc` | Bản sao đã ẩn danh của 182 tài khoản | Dùng cho kiểm thử chuyển đổi và nghiệm thu |
| Production | `sso.miraclegroup.vn` | `mrc` | Thật | Chỉ triển khai qua pipeline có phê duyệt |


---

## 4. Yêu cầu chức năng

Mục này chi tiết hoá 13 chức năng SSO-F01…F13 của Quyển 1 và chức năng bổ sung SSO-F14. Với mỗi chức năng, phần mô tả giải thích chức năng giải quyết việc gì, bảng yêu cầu liệt kê các yêu cầu chi tiết có mã để lập trình và kiểm thử, và phần tiêu chí nghiệm thu nêu điều kiện đo được để coi chức năng là hoàn thành. Luồng xử lý chính và luồng ngoại lệ đầy đủ đã có trong Quyển 1 chương V; SRS không chép lại mà chỉ bổ sung những điểm cần chi tiết hơn hoặc thay đổi theo hiện trạng.

### Tổng hợp chức năng

| Mã | Chức năng | Ưu tiên | Đợt | Màn hình chính | Thành phần thực hiện |
|---|---|---|---|---|---|
| SSO-F01 | Đăng nhập một lần | M | Thí điểm | MH-01, 02, 03, 07, 17 | Keycloak, theme |
| SSO-F02 | Xác thực đa yếu tố | M | Thí điểm | MH-04, 05, 06, 09–12 | Keycloak, SPI `mrc-mfa`, theme |
| SSO-F03 | Liên kết IdP ngoài | S (phụ thuộc QĐ-SSO-07) | Song song | MH-01, 32 | Keycloak |
| SSO-F04 | Quên và đặt lại mật khẩu | M | Thí điểm | MH-13–16 | Keycloak, theme, iam-sync (thông báo) |
| SSO-F05 | Quản lý phiên, đăng xuất toàn cục | M | Thí điểm | MH-17, 19, 23 | Keycloak, ứng dụng |
| SSO-F06 | Vòng đời người dùng | M | Song song | MH-20–25 | iam-sync, iam-console |
| SSO-F07 | Nhóm và cơ cấu tổ chức | M | Song song | MH-26 | iam-sync, iam-console |
| SSO-F08 | Đăng ký ứng dụng kết nối | M | Thí điểm | MH-27–29, 34 | iam-console, Keycloak |
| SSO-F09 | Tài khoản dịch vụ | M | Thí điểm | MH-30 | iam-console, Keycloak |
| SSO-F10 | Chính sách mật khẩu, MFA, khoá tài khoản | M | Thí điểm | MH-31 | Keycloak, iam-console |
| SSO-F11 | Cổng tài khoản cá nhân | M | Song song | MH-18, 19 | Theme account |
| SSO-F12 | Nhật ký và cảnh báo đăng nhập | M (nhật ký), S (cảnh báo) | Song song | MH-07, 33 | SPI `mrc-events`, iam-sync |
| SSO-F13 | Phát hành token và JWKS | M | Thí điểm | MH-28, 29 | Keycloak |
| SSO-F14 | Chuyển đổi tài khoản từ CRM Miracle (bổ sung) | M | Thí điểm → Chỉ SSO | MH-35, 36 | SPI `legacy-crm`, iam-sync, CRM |

### 4.1. SSO-F01 Đăng nhập một lần

Chức năng cho phép người dùng xác thực một lần tại Cổng định danh và dùng chung phiên đó cho mọi ứng dụng đã kết nối. Đây là chức năng người dùng chạm vào nhiều nhất nên yêu cầu tập trung vào ba điều: an toàn (không lộ thông tin tài khoản, chống dò mật khẩu), rõ ràng (người dùng biết mình đang đăng nhập vào ứng dụng nào và làm gì khi sai) và liền mạch (ứng dụng thứ hai không hỏi lại).

| Mã | Yêu cầu | Ưu tiên | Màn hình |
|---|---|---|---|
| FR-SSO-01.01 | Hệ thống chỉ chấp nhận yêu cầu `/auth` có `response_type=code`, `code_challenge_method=S256` và `redirect_uri` khớp chính xác (so sánh chuỗi đầy đủ) với danh sách đã đăng ký của client; sai thì hiển thị trang lỗi, không chuyển hướng. | M | — |
| FR-SSO-01.02 | Trang đăng nhập hiển thị tên ứng dụng yêu cầu đăng nhập lấy từ tên hiển thị của client. | M | MH-01 |
| FR-SSO-01.03 | Ô định danh chấp nhận tên đăng nhập hoặc email, tự bỏ khoảng trắng, không phân biệt hoa thường, tối đa 100 ký tự. | M | MH-01 |
| FR-SSO-01.04 | Khi sai mật khẩu, hệ thống hiển thị thông báo chung "Tên đăng nhập hoặc mật khẩu không đúng", không tiết lộ tài khoản có tồn tại; chỉ hiện số lần thử còn lại khi còn từ 2 lần trở xuống. Thời gian phản hồi của trường hợp tài khoản không tồn tại và sai mật khẩu chênh nhau không quá 50 ms (trung vị). | M | MH-02 |
| FR-SSO-01.05 | Khi vượt ngưỡng sai theo SSO-F10, hiển thị trang tạm khoá kèm thời điểm mở khoá và gửi email cảnh báo cho chủ tài khoản. | M | MH-03 |
| FR-SSO-01.06 | Nếu trình duyệt đã có phiên SSO hợp lệ đạt mức ACR ứng dụng yêu cầu, hệ thống chuyển thẳng về ứng dụng mà không hiển thị trang đăng nhập. | M | — |
| FR-SSO-01.07 | Mã uỷ quyền dùng một lần, hết hạn sau 60 giây; dùng lại mã đã dùng phải bị từ chối và sinh sự kiện `CODE_TO_TOKEN_ERROR` mức nghi vấn. | M | — |
| FR-SSO-01.08 | Khi đăng nhập từ thiết bị hoặc vị trí lần đầu xuất hiện, hiển thị trang cảnh báo thiết bị mới để người dùng xác nhận "Đúng là tôi" hoặc "Không phải tôi"; luôn gửi email thông báo. | S | MH-07 |
| FR-SSO-01.09 | Hỗ trợ tham số `max_age` và `prompt=login` để ứng dụng nhạy cảm yêu cầu xác thực lại. | M | — |
| FR-SSO-01.10 | Trang đăng nhập có bộ chọn ngôn ngữ Tiếng Việt, English, ភាសាខ្មែរ; giữ nguyên tham số yêu cầu khi đổi ngôn ngữ. | S | MH-01 |
| FR-SSO-01.11 | Trang "phiên hết hạn" và "đã đăng xuất khỏi mọi ứng dụng" có nút đăng nhập lại về ứng dụng gần nhất. | M | MH-17 |

**Tiêu chí nghiệm thu.** Người dùng đã đăng nhập CRM Miracle mở bảng điều hành CEO (hoặc ứng dụng thử nghiệm thứ hai) trong cùng trình duyệt thì vào được ngay, không thấy trang đăng nhập. Kiểm thử tự động gửi 200 yêu cầu với `redirect_uri` sai lệch (thêm đường dẫn, đổi giao thức, ký tự đại diện) đều bị từ chối. Kiểm thử đo thời gian xác nhận FR-SSO-01.04. Kịch bản TC-SSO-01 đến TC-SSO-04 ở mục 12 đạt.

### 4.2. SSO-F02 Xác thực đa yếu tố

Chức năng bảo đảm người đăng nhập đúng là chủ tài khoản kể cả khi mật khẩu bị lộ. Điểm đặc thù của MRC là nhóm có quyền tài chính và quản trị phải dùng passkey, vì đây là phương thức duy nhất chống được trang đăng nhập giả mạo: passkey gắn với tên miền `sso.miraclegroup.vn`, trình duyệt sẽ không ký cho trang giả.

| Mã | Yêu cầu | Ưu tiên | Màn hình |
|---|---|---|---|
| FR-SSO-02.01 | Mọi tài khoản tương tác phải có ít nhất một phương thức MFA chính (passkey hoặc TOTP). OTP email chỉ là phương thức bổ sung, không thể là phương thức duy nhất. | M | MH-09 |
| FR-SSO-02.02 | Thành viên nhóm `/func/passkey-required` (gồm Kế toán, thủ quỹ, người duyệt chi, Ban Giám đốc, quản trị hệ thống) chỉ được xác thực bằng passkey hoặc khoá bảo mật FIDO2; không hiện TOTP và OTP email. | M | MH-04, 06 |
| FR-SSO-02.03 | Đăng ký passkey dùng WebAuthn với `userVerification=required`, `residentKey=preferred`, RP ID là `sso.miraclegroup.vn`; cho phép đặt tên thiết bị; tối đa 10 passkey mỗi người. | M | MH-10 |
| FR-SSO-02.04 | Đăng ký TOTP hiển thị mã QR và khoá dạng chữ, thuật toán SHA-1, 6 chữ số, chu kỳ 30 giây; yêu cầu nhập đúng mã đầu tiên mới lưu. | M | MH-11 |
| FR-SSO-02.05 | Sau lần đăng ký MFA đầu tiên, hệ thống sinh 10 mã dự phòng dùng một lần (10 ký tự, nhóm 5-5), hiển thị một lần, cho tải tệp TXT hoặc in; lưu dạng băm. | M | MH-12 |
| FR-SSO-02.06 | Mã TOTP chấp nhận lệch ±1 bước; mỗi mã chỉ dùng một lần trong cửa sổ hợp lệ. | M | MH-05 |
| FR-SSO-02.07 | Sai MFA 5 lần liên tiếp thì khoá bước MFA 15 phút và gửi cảnh báo cho chủ tài khoản. | M | MH-05 |
| FR-SSO-02.08 | Màn hình "Dùng phương thức khác" chỉ liệt kê các phương thức có độ mạnh bằng hoặc cao hơn mức bắt buộc của người dùng. | M | MH-06 |
| FR-SSO-02.09 | Phiên ghi nhận `acr` và `amr` thực tế (`pwd`, `otp`, `hwk`, `swk`) để ứng dụng kiểm tra. | M | — |
| FR-SSO-02.10 | Quản trị viên đặt lại MFA cho người dùng chỉ sau khi nhập lý do và mã phiếu yêu cầu; thao tác ghi nhật ký và gửi email cho người dùng. | M | MH-22 |
| FR-SSO-02.11 | Chính sách MFA mới chặt hơn có thời gian ân hạn tối đa 7 ngày, trừ nhóm passkey (không ân hạn). | S | MH-31 |

**Tiêu chí nghiệm thu.** Tài khoản thuộc nhóm Kế toán không thể hoàn tất đăng nhập bằng TOTP hay OTP email trong mọi đường đi (kể cả "Dùng phương thức khác" và IdP ngoài). Trang đăng nhập giả mạo dựng trên tên miền khác không lấy được chữ ký passkey (kiểm thử bằng tên miền thử nghiệm). 100% tài khoản production có MFA đăng ký sau đợt Chỉ SSO.

### 4.3. SSO-F03 Liên kết IdP ngoài

Chức năng cho phép đăng nhập bằng Google Workspace hoặc Microsoft 365 của công ty. Ở MRC, chức năng chỉ triển khai nếu QĐ-SSO-07 xác nhận công ty dùng một trong hai dịch vụ cho email; nếu MRC dùng Zoho Mail thì có thể liên kết Zoho qua OIDC cùng cách làm.

| Mã | Yêu cầu | Ưu tiên | Màn hình |
|---|---|---|---|
| FR-SSO-03.01 | Cấu hình IdP ngoài theo OIDC với khoá ký lấy từ địa chỉ discovery; chỉ chấp nhận `email_verified = true` và tên miền thuộc danh sách cho phép (`hd` với Google, `tid` với Microsoft). | S | MH-32 |
| FR-SSO-03.02 | Chỉ liên kết với người dùng đã tồn tại có email trùng khớp; không tự tạo tài khoản mới. | M (khi bật) | MH-32 |
| FR-SSO-03.03 | Sau khi đăng nhập bằng IdP ngoài, vẫn áp chính sách MFA của MRC; với nhóm passkey vẫn yêu cầu passkey. | M (khi bật) | — |
| FR-SSO-03.04 | Không ghi đè họ tên, đơn vị từ IdP ngoài; dữ liệu hồ sơ chỉ lấy từ Nhân sự CRM. | M (khi bật) | MH-32 |
| FR-SSO-03.05 | Có nút "Kiểm tra kết nối" thử discovery, khoá và một lượt đăng nhập mẫu. | S | MH-32 |

**Tiêu chí nghiệm thu.** Email ngoài tên miền cho phép bị từ chối với thông báo hướng dẫn; tài khoản Google hợp lệ liên kết đúng người dùng; khi IdP ngoài không phản hồi, người dùng vẫn đăng nhập được bằng mật khẩu.

### 4.4. SSO-F04 Quên và đặt lại mật khẩu tự phục vụ

| Mã | Yêu cầu | Ưu tiên | Màn hình |
|---|---|---|---|
| FR-SSO-04.01 | Trang quên mật khẩu luôn hiển thị một thông báo chung bất kể tài khoản có tồn tại. | M | MH-13, 14 |
| FR-SSO-04.02 | Liên kết đặt lại chứa mã ngẫu nhiên tối thiểu 128 bit, dùng một lần, hết hạn sau 15 phút, gửi tới email đã xác minh của tài khoản. | M | MH-14 |
| FR-SSO-04.03 | Khi mở liên kết, nếu người dùng đã đăng ký MFA thì phải qua bước MFA trước khi đặt mật khẩu mới. | M | MH-15 |
| FR-SSO-04.04 | Mật khẩu mới kiểm tra theo chính sách SSO-F10 và hiển thị trực tiếp các điều kiện đạt hoặc chưa đạt. | M | MH-15 |
| FR-SSO-04.05 | Đặt lại thành công thì thu hồi mọi phiên, gửi email xác nhận; liên kết hết hạn hoặc đã dùng thì hiển thị trang có nút yêu cầu liên kết mới. | M | MH-16 |
| FR-SSO-04.06 | Giới hạn 3 yêu cầu mỗi giờ cho một tài khoản và 20 yêu cầu mỗi giờ cho một địa chỉ IP. | M | — |
| FR-SSO-04.07 | Với tài khoản không có email (GĐ-SSO-01), liên kết đặt lại được gửi qua tin nhắn trực tiếp của bot Mattermost tới tài khoản chat đã liên kết; nếu không có cả hai, hiển thị hướng dẫn liên hệ HCNS/CNTT. | S | MH-14 |

**Tiêu chí nghiệm thu.** Không thể phân biệt tài khoản tồn tại hay không qua nội dung, thời gian phản hồi hoặc mã HTTP; liên kết thứ hai được yêu cầu làm vô hiệu liên kết thứ nhất; sau đặt lại, phiên ở CRM bị chấm dứt trong tối đa 5 phút.

### 4.5. SSO-F05 Quản lý phiên và đăng xuất toàn cục

| Mã | Yêu cầu | Ưu tiên | Màn hình |
|---|---|---|---|
| FR-SSO-05.01 | Phiên SSO trên web hết hạn sau 30 phút không hoạt động và tồn tại tối đa 10 giờ; người dùng đang thao tác liên tục ở ứng dụng được gia hạn phiên qua refresh token (nhàn rỗi 30 phút, tối đa 10 giờ); tham số cấu hình được theo realm. | M | MH-17 |
| FR-SSO-05.02 | Đăng xuất ở bất kỳ ứng dụng nào huỷ phiên SSO và gửi logout token có chữ ký tới địa chỉ back-channel của mọi ứng dụng phiên đã dùng; thử lại tối đa 3 lần cách nhau 10, 30, 90 giây. | M | MH-17 |
| FR-SSO-05.03 | Refresh token xoay vòng; phát hiện dùng lại refresh token cũ thì thu hồi toàn bộ phiên đó và sinh sự kiện mức cao. | M | — |
| FR-SSO-05.04 | Khoá, vô hiệu hoá, đổi mật khẩu, đặt lại MFA đều thu hồi ngay mọi phiên của người dùng. | M | MH-23 |
| FR-SSO-05.05 | Người dùng thấy danh sách phiên của mình (ứng dụng, trình duyệt, hệ điều hành, IP rút gọn, vị trí ước tính, thời điểm) và thu hồi từng phiên hoặc tất cả trừ phiên hiện tại. | M | MH-19 |
| FR-SSO-05.06 | Quản trị viên buộc đăng xuất một người dùng khỏi mọi phiên kèm lý do. | M | MH-23 |
| FR-SSO-05.07 | Trang "Bạn đã đăng xuất khỏi mọi ứng dụng" liệt kê các ứng dụng đã nhận thông báo đăng xuất thành công. | S | MH-17 |

**Tiêu chí nghiệm thu.** Sau khi quản trị viên khoá tài khoản, mọi yêu cầu tới CRM của người dùng đó bị từ chối trong tối đa 5 phút (trường hợp back-channel lỗi) và ngay lập tức khi back-channel thành công.

### 4.6. SSO-F06 Quản lý vòng đời người dùng

Ở MRC, Bộ phận Hành chính – Nhân sự đang thao tác vào làm, thử việc, chuyển team và nghỉ việc trong CRM Miracle. Vì vậy iam-sync lấy CRM làm nguồn sự thật nhân sự: CRM phát webhook khi hồ sơ thay đổi, iam-sync đọc lại bản ghi đầy đủ qua API nội bộ, so sánh với Keycloak và áp thay đổi. Mỗi đêm iam-sync đối chiếu toàn bộ để bắt các thay đổi lỡ webhook.

| Mã | Yêu cầu | Ưu tiên | Màn hình |
|---|---|---|---|
| FR-SSO-06.01 | Khi CRM ghi nhận nhân viên mới (kể cả thử việc), iam-sync tạo tài khoản trạng thái "chờ kích hoạt" trong vòng 5 phút, gán nhóm theo đơn vị, đặt `expires_at` nếu hợp đồng có thời hạn, gửi email kích hoạt với mật khẩu tạm thời hết hạn sau 72 giờ. | M | MH-08, 20 |
| FR-SSO-06.02 | Khoá liên kết là `employee_id`; nếu trùng email với tài khoản khác thì không tạo mà đưa vào hàng lỗi đồng bộ và báo quản trị viên. | M | MH-20 |
| FR-SSO-06.03 | Khi CRM đổi đơn vị, chức danh, iam-sync cập nhật thuộc tính và nhóm trong vòng 5 phút, phát `iam.user.updated`. | M | MH-22 |
| FR-SSO-06.04 | Khi module nghỉ việc của CRM hoàn tất duyệt với ngày hiệu lực, iam-sync lập lịch vô hiệu hoá vào 18:00 ngày làm việc cuối (hoặc ngay nếu đánh dấu "chấm dứt ngay"); quản trị viên xem trước tác động và có thể xác nhận thực hiện ngay. | M | MH-24 |
| FR-SSO-06.05 | Tại thời điểm hiệu lực: vô hiệu hoá tài khoản, thu hồi mọi phiên và token, gỡ liên kết IdP ngoài, phát `iam.user.deactivated`; hiển thị kết quả từng bước. Chỉ tiêu: hoàn tất trong 15 phút kể từ thời điểm hiệu lực. | M | MH-25 |
| FR-SSO-06.06 | Tài khoản vô hiệu hoá giữ 90 ngày rồi chuyển "lưu trữ"; không xoá vật lý để bảo toàn truy vết. | M | MH-25 |
| FR-SSO-06.07 | Quản trị viên tạo thủ công tài khoản cộng tác viên không có trong CRM với người bảo lãnh bắt buộc và ngày hết hạn không quá 180 ngày; hệ thống nhắc người bảo lãnh trước hạn 14 ngày. | M | MH-21 |
| FR-SSO-06.08 | Trường đồng bộ từ Nhân sự CRM là chỉ đọc trong Cổng định danh và trong cổng tài khoản cá nhân. | M | MH-22, 18 |
| FR-SSO-06.09 | Danh sách người dùng có tìm kiếm, lọc theo đơn vị, nguồn, trạng thái, MFA; xuất CSV. | M | MH-20 |
| FR-SSO-06.10 | Quản trị viên khoá hoặc mở khoá tài khoản kèm lý do; khoá do vi phạm bảo mật yêu cầu đặt lại mật khẩu và MFA khi mở. | M | MH-23 |
| FR-SSO-06.11 | Tài khoản đặc quyền quản trị là tài khoản riêng, tiền tố `adm-`, gắn cùng `employee_id`, không dùng cho email hay công việc thường ngày. | M | MH-21 |
| FR-SSO-06.12 | Đối chiếu toàn bộ hằng đêm lúc 01:30, báo cáo chênh lệch (tài khoản mồ côi, thiếu tài khoản, sai đơn vị) tới quản trị viên. | M | MH-20 |
| FR-SSO-06.13 | Giao diện SCIM 2.0 (`/scim/v2/Users`, `/Groups`) được giữ để tiếp nhận HRM chuyên dụng sau này. | C | — |

**Tiêu chí nghiệm thu.** Kịch bản nghỉ việc TC-SSO-15: HCNS hoàn tất nghỉ việc với hiệu lực "ngay" trong CRM, sau tối đa 15 phút người đó không đăng nhập được CRM và Chat Miracle, phiên đang mở bị chấm dứt. Báo cáo đối chiếu đêm đầu tiên sau đợt song song có 0 tài khoản mồ côi.

### 4.7. SSO-F07 Nhóm và cơ cấu tổ chức

| Mã | Yêu cầu | Ưu tiên | Màn hình |
|---|---|---|---|
| FR-SSO-07.01 | iam-sync đồng bộ cây tổ chức 5 cấp từ CRM (mã đơn vị, tên, đơn vị cha, trưởng đơn vị) thành cây nhóm `/org/...`; đồng bộ khi có thay đổi và đối chiếu hằng đêm. | M | MH-26 |
| FR-SSO-07.02 | Nhóm theo cơ cấu không sửa tay được trong Cổng định danh; chỉ nhóm chức năng `/func/...` được sửa. | M | MH-26 |
| FR-SSO-07.03 | Thành viên nhóm chức năng có thể có thời hạn; hết hạn tự gỡ. | S | MH-26 |
| FR-SSO-07.04 | Đơn vị bị giải thể còn thành viên được đánh dấu "ngừng hoạt động", không xoá cho tới khi hết thành viên. | M | MH-26 |
| FR-SSO-07.05 | Hỗ trợ nhân viên kiêm nhiệm nhiều team (CRM cho phép): một nhóm chính và các nhóm phụ, thuộc tính `org_unit_code` lấy đơn vị chính. | M | MH-22 |
| FR-SSO-07.06 | Mọi thay đổi nhóm phát `iam.group.changed`. | M | — |

### 4.8. SSO-F08 Đăng ký ứng dụng kết nối

| Mã | Yêu cầu | Ưu tiên | Màn hình |
|---|---|---|---|
| FR-SSO-08.01 | Danh sách ứng dụng hiển thị loại, môi trường, ACR tối thiểu, tình trạng back-channel, số phiên, trạng thái. | M | MH-34 |
| FR-SSO-08.02 | Trình hướng dẫn 3 bước: thông tin chung (tên, client ID không đổi được, loại, môi trường, chủ sở hữu nghiệp vụ và kỹ thuật, ACR tối thiểu); cấu hình đăng nhập (redirect URI, post-logout URI, web origin, back-channel logout URL, scope, thời hạn token, phương thức xác thực client); bí mật hiển thị một lần. | M | MH-27–29 |
| FR-SSO-08.03 | Từ chối redirect URI có ký tự đại diện hoặc dùng HTTP ở production; cho phép `http://localhost` chỉ ở môi trường phát triển. | M | MH-28 |
| FR-SSO-08.04 | Cấu hình mặc định an toàn: Authorization Code + PKCE bắt buộc, cấm Implicit và Password grant, refresh token xoay vòng, kiểm tra `aud`. | M | MH-28 |
| FR-SSO-08.05 | Tạo hoặc sửa client production phải được người có vai trò `iam.approver` (khác người tạo) phê duyệt mới có hiệu lực. | M | MH-29, 34 |
| FR-SSO-08.06 | Hỗ trợ đăng ký client SAML 2.0 bằng URL hoặc tệp metadata cho phần mềm mua ngoài. | S | MH-34 |
| FR-SSO-08.07 | Kiểm tra sức khoẻ địa chỉ back-channel mỗi 15 phút, hiển thị kết quả gần nhất. | S | MH-34 |
| FR-SSO-08.08 | Phát `iam.client.created` khi tạo client mới. | M | — |

### 4.9. SSO-F09 Tài khoản dịch vụ

| Mã | Yêu cầu | Ưu tiên | Màn hình |
|---|---|---|---|
| FR-SSO-09.01 | Tạo tài khoản dịch vụ (client chỉ bật Client Credentials) với chủ sở hữu nghiệp vụ và kỹ thuật là người dùng đang hoạt động, mô tả mục đích, danh sách IP được phép. | M | MH-30 |
| FR-SSO-09.02 | Hỗ trợ `client_secret_basic` và `private_key_jwt`; khuyến nghị `private_key_jwt` cho iam-sync và tích hợp tài chính. | M | MH-30 |
| FR-SSO-09.03 | Bí mật có hạn 180 ngày; nhắc chủ sở hữu trước 14 ngày; xoay vòng có thời gian chồng lấn 1–72 giờ hoặc thu hồi ngay. | M | MH-30 |
| FR-SSO-09.04 | Tài khoản dịch vụ không đăng nhập giao diện được, không có refresh token, access token 5 phút. | M | MH-30 |
| FR-SSO-09.05 | Khi chủ sở hữu nghỉ việc, tài khoản dịch vụ được đưa vào hàng chờ chuyển chủ sở hữu, không tự vô hiệu hoá để tránh gián đoạn. | M | MH-24 |
| FR-SSO-09.06 | Tài khoản dịch vụ tối thiểu ở đợt đầu: `svc-iam-sync` (gọi API quản trị Keycloak, quyền giới hạn `manage-users`, `view-realm`, `manage-clients` có kiểm soát), `svc-crm-legacy` (Keycloak gọi API xác minh mật khẩu của CRM), `svc-crm-hr` (iam-sync đọc API nhân sự CRM). | M | MH-30 |

### 4.10. SSO-F10 Chính sách mật khẩu, MFA và khoá tài khoản

| Mã | Yêu cầu | Ưu tiên | Màn hình |
|---|---|---|---|
| FR-SSO-10.01 | Mật khẩu tối thiểu 12 ký tự, tối đa 128; không chứa tên đăng nhập, email, họ tên; không thuộc danh sách mật khẩu đã bị lộ (danh sách nạp sẵn khoảng 100.000 mật khẩu phổ biến và danh sách tiếng Việt thường gặp); không trùng 5 mật khẩu gần nhất; không bắt đổi định kỳ. | M | MH-31 |
| FR-SSO-10.02 | Băm mật khẩu bằng Argon2id (Keycloak 26 mặc định) hoặc PBKDF2-SHA512 tối thiểu 210.000 vòng. | M | — |
| FR-SSO-10.03 | Khoá tạm: sai 5 lần trong 15 phút thì khoá 15 phút theo cặp tài khoản và IP; tái phạm trong 24 giờ thì khoá đến khi quản trị viên mở. | M | MH-31 |
| FR-SSO-10.04 | Cấu hình yêu cầu MFA theo nhóm và ACR tối thiểu theo ứng dụng. | M | MH-31 |
| FR-SSO-10.05 | Thay đổi chính sách ở production cần người thứ hai phê duyệt; lưu phiên bản chính sách và nhật ký thay đổi. | M | MH-31 |

### 4.11. SSO-F11 Cổng tài khoản cá nhân

| Mã | Yêu cầu | Ưu tiên | Màn hình |
|---|---|---|---|
| FR-SSO-11.01 | Người dùng xem thông tin tài khoản; trường đồng bộ từ Nhân sự CRM chỉ đọc, có biểu tượng khoá và hướng dẫn đề nghị HCNS sửa. | M | MH-18 |
| FR-SSO-11.02 | Đổi mật khẩu, thêm, đổi tên, gỡ passkey; đăng ký lại TOTP; tạo lại mã dự phòng; bật hoặc tắt OTP email (nhóm không bắt buộc passkey). | M | MH-18 |
| FR-SSO-11.03 | Không cho gỡ phương thức đạt yêu cầu cuối cùng. | M | MH-18 |
| FR-SSO-11.04 | Thao tác thay đổi phương thức xác thực yêu cầu đã xác thực trong vòng 5 phút trước đó, nếu không thì yêu cầu xác thực lại. | M | MH-18 |
| FR-SSO-11.05 | Xem thiết bị và phiên, thu hồi phiên (FR-SSO-05.05); xem lịch sử hoạt động bảo mật 30 ngày. | M | MH-19 |
| FR-SSO-11.06 | Chọn ngôn ngữ và múi giờ hiển thị. | S | MH-18 |

### 4.12. SSO-F12 Nhật ký và cảnh báo đăng nhập

| Mã | Yêu cầu | Ưu tiên | Màn hình |
|---|---|---|---|
| FR-SSO-12.01 | SPI `mrc-events` ghi mọi sự kiện người dùng (LOGIN, LOGIN_ERROR, LOGOUT, CODE_TO_TOKEN, REFRESH_TOKEN_ERROR, UPDATE_PASSWORD, UPDATE_CREDENTIAL, REMOVE_CREDENTIAL, RESET_PASSWORD, IDENTITY_PROVIDER_LINK…) và sự kiện quản trị vào bảng `iam.auth_event` trong vòng 5 giây, kèm thời điểm, người dùng, client, IP, user agent, kết quả, lỗi. | M | MH-33 |
| FR-SSO-12.02 | Không ghi mật khẩu, mã OTP, token, mã uỷ quyền vào nhật ký. | M | — |
| FR-SSO-12.03 | Quy tắc cảnh báo chạy mỗi phút trong iam-sync: (a) đăng nhập từ quốc gia ngoài danh sách thường dùng (Việt Nam, Campuchia); (b) di chuyển bất khả thi (hai đăng nhập cách nhau trên 500 km trong dưới 1 giờ); (c) từ 10 tài khoản sai mật khẩu từ cùng IP trong 10 phút; (d) đăng nhập tài khoản `adm-` ngoài 07:00–21:00; (e) MFA thất bại lặp lại sau khi mật khẩu đúng; (f) dùng lại refresh token. | S | MH-33 |
| FR-SSO-12.04 | Khi có cảnh báo, gửi email "Có phải bạn?" cho chủ tài khoản (với a, b, e) và tin nhắn Mattermost tới kênh trực bảo mật của CNTT. | S | MH-07, 33 |
| FR-SSO-12.05 | Quản trị viên lọc sự kiện theo người dùng, IP, loại, ứng dụng, mức rủi ro, thời gian; xem chi tiết cảnh báo; xử lý: đánh dấu an toàn, khoá và buộc đăng xuất, buộc đặt lại mật khẩu. | M | MH-33, 23 |
| FR-SSO-12.06 | Người dùng bấm "Không phải tôi" thì thu hồi mọi phiên và yêu cầu đặt lại mật khẩu ở lần đăng nhập sau. | M | MH-07 |
| FR-SSO-12.07 | Lưu sự kiện 13 tháng trong bảng tra cứu; định kỳ hằng tháng xuất sang kho lưu trữ (tệp nén, mã hoá, đẩy ra ngoài máy chủ) giữ 5 năm. | M | — |

### 4.13. SSO-F13 Phát hành token và JWKS

| Mã | Yêu cầu | Ưu tiên | Màn hình |
|---|---|---|---|
| FR-SSO-13.01 | Access token là JWT ký ES256 (RS256 cho client chỉ hỗ trợ RSA), hạn 5 phút, gồm `iss`, `sub`, `aud`, `exp`, `iat`, `jti`, `azp`, `acr`, `amr`, `sid`, `employee_id`, `org_unit_code`, `groups` (nhóm thô). Cấu trúc chi tiết ở mục 8.2. | M | MH-28 |
| FR-SSO-13.02 | Công bố JWKS tại `/realms/mrc/protocol/openid-connect/certs`; thư viện `mrc-oidc` đệm khoá 10 phút, tải lại khi gặp `kid` lạ. | M | MH-29 |
| FR-SSO-13.03 | Xoay vòng khoá ký 90 ngày, công bố trước 24 giờ, giữ khoá cũ thêm 24 giờ; có quy trình xoay khẩn khi nghi lộ. | M | — |
| FR-SSO-13.04 | Hỗ trợ introspection và revocation cho client confidential. | M | — |
| FR-SSO-13.05 | Hỗ trợ token exchange để một dịch vụ gọi dịch vụ khác thay mặt người dùng (dùng khi có SYS-02, SYS-10). | C | — |
| FR-SSO-13.06 | Không đưa số điện thoại, ngày sinh, lương hay quyền chi tiết vào token. | M | — |

### 4.14. SSO-F14 Chuyển đổi tài khoản từ CRM Miracle (bổ sung)

Đây là chức năng mới không có trong Quyển 1, sinh ra từ hiện trạng: 182 tài khoản đang dùng CRM hằng ngày với mật khẩu lưu trong CRM. Phương án được chọn là **di chuyển khi đăng nhập** (migrate on login): iam-sync nhập trước hồ sơ người dùng vào Keycloak nhưng không có mật khẩu; ở lần đăng nhập đầu tiên, Keycloak gửi tên đăng nhập và mật khẩu người dùng vừa nhập tới API xác minh nội bộ của CRM qua kênh có xác thực; nếu đúng, Keycloak băm và lưu mật khẩu theo chính sách của mình, từ đó không hỏi CRM nữa. Cách này giúp nhân viên không phải đặt lại mật khẩu đồng loạt, không cần email cho mọi người và không phải đọc trực tiếp bản băm của CRM.

| Mã | Yêu cầu | Ưu tiên | Màn hình |
|---|---|---|---|
| FR-SSO-14.01 | iam-sync đọc danh sách tài khoản CRM đang hoạt động qua API nội bộ, đối chiếu và phân loại: hợp lệ, cần bổ sung (thiếu email, thiếu ngày hết hạn CTV), cần gộp (trùng email), chặn chuyển (tài khoản dùng chung, `super_admin`). | M | MH-35 |
| FR-SSO-14.02 | Tài khoản hợp lệ được nhập vào realm với `migration_state = pending`, `crm_user_id`, không có mật khẩu; nhập theo đợt (thí điểm theo danh sách nhóm, sau đó toàn bộ). Thao tác nhập có thể chạy lại mà không tạo trùng (idempotent). | M | MH-35 |
| FR-SSO-14.03 | SPI `legacy-crm`: khi người dùng `pending` nhập mật khẩu, gọi `POST /internal/auth/verify` của CRM bằng tài khoản dịch vụ `svc-crm-legacy` qua mạng nội bộ docker; thời gian chờ 3 giây; đúng thì lưu mật khẩu vào Keycloak; sai thì xử lý như sai mật khẩu thông thường (đếm vào ngưỡng khoá). | M | MH-01 |
| FR-SSO-14.04 | Mật khẩu cũ không đạt chính sách mới (dưới 12 ký tự hoặc thuộc danh sách lộ) vẫn được chấp nhận để vào lần đầu, nhưng hệ thống bắt buộc đặt mật khẩu mới ngay sau đó. | M | MH-08 |
| FR-SSO-14.05 | Sau khi xác minh, hiển thị màn hình xác nhận tài khoản đã chuyển, đặt `migration_state = migrated`, phát `iam.user.migrated` (CRM ghi `keycloak_sub` vào bảng users), sau đó bắt buộc đăng ký MFA. | M | MH-36 |
| FR-SSO-14.06 | Bảng điều khiển chuyển đổi hiển thị tiến độ, danh sách cần xử lý, người chưa đăng nhập SSO theo team; gửi nhắc qua Mattermost và email, tối đa một lần mỗi 24 giờ cho mỗi người. | M | MH-35 |
| FR-SSO-14.07 | Nút "Chuyển CRM sang Chỉ SSO" chỉ bật khi đạt điều kiện (≥ 95% người dùng hoạt động 30 ngày đã đăng nhập SSO, 100% nhóm passkey có passkey, 0 lỗi chặn) và cần người thứ hai phê duyệt. | M | MH-35 |
| FR-SSO-14.08 | Trong 30 ngày sau khi chuyển Chỉ SSO có thể quay lại chế độ Song song (có phê duyệt); hết 30 ngày, SPI `legacy-crm` bị tắt, API xác minh của CRM bị gỡ và cột mật khẩu của CRM được xoá (đợt Dọn dẹp). | M | MH-35 |
| FR-SSO-14.09 | Người dùng `pending` chưa từng đăng nhập SSO khi CRM đã ở Chỉ SSO sẽ dùng luồng quên mật khẩu hoặc được quản trị viên cấp mật khẩu tạm thời (luồng kích hoạt LU-05). | M | MH-13, 08 |

**Tiêu chí nghiệm thu.** Trên staging với bản sao ẩn danh 182 tài khoản: chạy nhập hai lần không sinh trùng; 20 tài khoản thử đăng nhập lần đầu bằng mật khẩu CRM đều chuyển được và lần thứ hai không phát sinh lời gọi tới CRM (kiểm tra nhật ký API CRM); tài khoản `ketoan.chung` và `admin` không được nhập.

---

## 5. Yêu cầu tích hợp với hệ thống hiện có

### 5.1. INT-SSO-01 CRM Miracle

CRM Miracle là ứng dụng đầu tiên và quan trọng nhất. Mục tiêu tích hợp là thay phần xác thực của CRM bằng Cổng định danh, trong khi giữ nguyên toàn bộ phân quyền, phạm vi cây tổ chức và dữ liệu nghiệp vụ.

| Mã | Yêu cầu đối với CRM Miracle | Ưu tiên |
|---|---|---|
| INT-SSO-01.01 | Thêm module `features/auth/oidc` dùng thư viện Authlib (qua gói `mrc-oidc`) thực hiện luồng BFF ở mục 3.4; đăng ký client `crm-miracle` loại web có máy chủ, xác thực client bằng `private_key_jwt` hoặc bí mật. | M |
| INT-SSO-01.02 | Thêm cột `users.keycloak_sub` (duy nhất, cho phép rỗng) và `users.auth_source`; lần đầu đăng nhập OIDC, ánh xạ người dùng theo claim `crm_user_id`, sau đó theo `sub`. Người dùng không ánh xạ được thì từ chối và ghi nhật ký. | M |
| INT-SSO-01.03 | Thêm cờ cấu hình `AUTH_MODE` với ba giá trị: `legacy` (như hiện nay), `parallel` (trang đăng nhập CRM có nút "Đăng nhập bằng tài khoản MRC" và form cũ vẫn dùng được), `sso_only` (mọi yêu cầu chưa đăng nhập chuyển thẳng tới Keycloak; form cũ trả về chuyển hướng). Đổi cờ không cần triển khai lại mã. | M |
| INT-SSO-01.04 | Thêm điểm cuối `POST /auth/oidc/backchannel-logout` nhận logout token, xác minh chữ ký và `sid`, huỷ phiên Flask tương ứng (lưu ánh xạ `sid` → phiên). | M |
| INT-SSO-01.05 | Với các chức năng tài chính (duyệt chi, dòng tiền, đối soát COD, chốt sổ TCKT) và màn hình quản trị phân quyền, decorator mới `require_acr("mrc-phr", max_age=1800)` bắt buộc xác thực tăng cường. | M |
| INT-SSO-01.06 | Thêm API nội bộ `POST /internal/auth/verify` (chỉ nghe trên mạng docker nội bộ, xác thực bằng token của `svc-crm-legacy`, giới hạn 10 yêu cầu/giây) trả về `{valid, crm_user_id}`; có giới hạn sai theo tài khoản; gỡ bỏ ở đợt Dọn dẹp. | M |
| INT-SSO-01.07 | Thêm API nội bộ cho iam-sync đọc nhân sự: `GET /internal/hr/users?updated_since=`, `GET /internal/hr/users/{id}`, `GET /internal/hr/org-units`; và phát webhook `hr.user.changed`, `hr.org.changed`, `hr.resignation.effective` tới iam-sync (ký HMAC-SHA256). | M |
| INT-SSO-01.08 | Nhận webhook `iam.user.deactivated` từ iam-sync để khoá tài khoản CRM cục bộ (gọi lại logic khoá hiện có của module `resignations`), và `iam.user.migrated` để ghi `keycloak_sub`. | M |
| INT-SSO-01.09 | Chức năng đổi mật khẩu, quên mật khẩu, tạo mật khẩu cho nhân viên thử việc của CRM chuyển sang liên kết tới Cổng định danh khi `AUTH_MODE` khác `legacy`. | M |
| INT-SSO-01.10 | Tài khoản `super_admin` cũ bị khoá sau khi hai tài khoản `adm-` được gán vai trò quản trị CRM; không xoá để giữ vết. | M |
| INT-SSO-01.11 | Bộ kiểm thử hiện có (149 tệp Python, 46 tệp JS) phải tiếp tục đạt; bổ sung kiểm thử cho ba chế độ `AUTH_MODE` và back-channel logout. | M |
| INT-SSO-01.12 | Ứng dụng PWA và web push của CRM tiếp tục hoạt động: phiên Flask do OIDC tạo có thời hạn tương đương phiên cũ; khi refresh token hết hạn, PWA chuyển hướng tới đăng nhập lại mà không mất dữ liệu đang soạn (lưu nháp phía client). | S |

### 5.2. INT-SSO-02 Chat Miracle (Mattermost)

Hiện nay Mattermost đăng nhập một lần bằng tài khoản CRM thông qua module `mattermost_sso`. SRS chọn tích hợp hai giai đoạn để không phải đụng tới Mattermost trong đợt đầu.

- **Giai đoạn 1 (trong phạm vi, M):** giữ nguyên chuỗi tin cậy hiện có. Người dùng đăng nhập CRM qua Keycloak, CRM tiếp tục cấp phiên Mattermost như cũ. Bổ sung: khi CRM nhận back-channel logout hoặc `iam.user.deactivated`, CRM gọi API Mattermost thu hồi phiên chat của người dùng (module `mattermost_sso` đã có chức năng khoá tài khoản chat). Kết quả là người dùng có trải nghiệm một lần đăng nhập và nghỉ việc thì mất quyền chat.
- **Giai đoạn 2 (C, sau đợt Chỉ SSO):** Mattermost kết nối trực tiếp tới Keycloak. Nếu MRC có giấy phép Mattermost Professional trở lên thì dùng OpenID Connect gốc; nếu dùng bản Team Edition thì cấu hình đăng nhập kiểu GitLab trỏ tới Keycloak, kèm một điểm cuối nhỏ trong iam-sync trả hồ sơ người dùng theo định dạng `/api/v4/user` mà Mattermost mong đợi (cách làm phổ biến trong cộng đồng). Quyết định ở QĐ-SSO-09.

### 5.3. INT-SSO-03 Nhân sự CRM → iam-sync (thay luồng LDL-15)

Luồng LDL-15 "HRM → IAM" của kiến trúc dữ liệu được hiện thực ở giai đoạn này bằng nguồn là Nhân sự CRM. Các sự kiện và ánh xạ:

| Sự kiện nguồn trong CRM | Webhook | Hành động của iam-sync | Sự kiện phát ra |
|---|---|---|---|
| Lập tài khoản nhân viên mới hoặc thử việc (module `user`, `onboarding_service`) | `hr.user.changed` (op = create) | Tạo người dùng chờ kích hoạt, gán nhóm, gửi email kích hoạt | `iam.user.created` |
| Sửa họ tên, email, đơn vị, chức danh, kiêm nhiệm | `hr.user.changed` (op = update) | Cập nhật thuộc tính, nhóm chính và phụ | `iam.user.updated`, `iam.group.changed` |
| Quyết định nghỉ việc được duyệt đủ 3 cấp (module `resignations`) | `hr.resignation.effective` (kèm ngày, cờ chấm dứt ngay) | Lập lịch vô hiệu hoá, hiện ở MH-24 | `iam.user.deactivation_scheduled` |
| Đến thời điểm hiệu lực | — (lịch trong iam-sync) | Vô hiệu hoá, thu hồi phiên | `iam.user.deactivated` |
| Thay đổi cây tổ chức | `hr.org.changed` | Cập nhật cây nhóm `/org` | `iam.group.changed` |
| Quay lại làm việc | `hr.user.changed` (op = reactivate) | Mở lại tài khoản lưu trữ, bắt buộc kích hoạt lại | `iam.user.reactivated` |

Webhook có thể mất, nên iam-sync luôn đọc lại bản ghi đầy đủ qua API thay vì tin nội dung webhook, và chạy đối chiếu toàn bộ hằng đêm (FR-SSO-06.12).

### 5.4. INT-SSO-04 Thông báo

Trong khi chưa có SYS-03, iam-sync có một lớp gửi thông báo với hai kênh: email qua SMTP hiện có của CRM (tài khoản gửi `no-reply@miraclegroup.vn`, cấu hình SPF, DKIM, DMARC) và tin nhắn trực tiếp qua bot Mattermost. Mẫu nội dung lưu trong kho mã, ba ngôn ngữ. Danh mục thông báo: kích hoạt tài khoản, đặt lại mật khẩu, xác nhận đổi mật khẩu, thêm hoặc gỡ phương thức xác thực, đăng nhập thiết bị mới, tạm khoá, cảnh báo "Có phải bạn?", nhắc chuyển đổi, nhắc người bảo lãnh CTV, nhắc xoay vòng bí mật. Keycloak dùng SMTP trực tiếp cho các email thuộc luồng của nó (đặt lại mật khẩu, xác minh email), với theme email `mrc`.

### 5.5. INT-SSO-05 Nhật ký (SYS-08 tinh gọn)

Sự kiện ghi vào `iam.auth_event` (mục 7.3). Nếu Phòng CNTT dựng Grafana và Loki (đề xuất của báo cáo hiện trạng), iam-sync đẩy thêm sự kiện dạng JSON vào Loki để xem chung với nhật ký hệ thống. Khi SYS-08 đầy đủ ra đời, chỉ cần thêm bộ chuyển tiếp, không đổi SPI.

### 5.6. INT-SSO-06 Các ứng dụng tiếp theo

Mỗi ứng dụng mới phải tích hợp theo mẫu ở mục 3.4 và có trong danh mục SSO-MH-34 trước khi đưa vào production. Yêu cầu cụ thể đã biết:

| Ứng dụng | Giao thức | ACR | Ghi chú |
|---|---|---|---|
| Bảng điều hành CEO (SYS-10, "Dữ liệu & Điều hành") | OIDC, BFF | `mrc-phr` | Nhóm được phép: Ban Giám đốc, trưởng bộ phận |
| Grafana giám sát | OIDC generic (tính năng có sẵn của Grafana) | `mrc-phr` | Ánh xạ nhóm `/func/ops` thành vai trò Admin của Grafana |
| Phần mềm kế toán (chờ chọn sản phẩm) | SAML 2.0 hoặc OIDC tuỳ sản phẩm | `mrc-phr` | Là tiêu chí khi chọn phần mềm: phải hỗ trợ SSO doanh nghiệp |
| n8n / công cụ tự động hoá (SYS-06) | OIDC (tuỳ bản quyền) | `mrc-mfa` | GĐ sau |

---

## 6. Yêu cầu giao diện người dùng

Mục này đặc tả 36 màn hình của phân hệ SSO, gồm 33 màn hình kế thừa Quyển 2 (đã chỉnh tên miền, tên ứng dụng và dữ liệu mẫu cho khớp hiện trạng CRM Miracle) và 3 màn hình bổ sung trong SRS (SSO-MH-34 danh sách ứng dụng kết nối, SSO-MH-35 bảng điều khiển chuyển đổi từ CRM, SSO-MH-36 xác nhận tài khoản đã chuyển). Mỗi màn hình có ảnh giao diện mẫu, mục đích, điều kiện vào, bảng trường dữ liệu, bảng hành động, quy tắc và màn hình tiếp theo. Ảnh nằm trong thư mục `giao-dien/` cùng cấp với tài liệu này.

### 6.1. Nguyên tắc giao diện chung

Các trang người dùng cuối (đăng nhập, xác thực hai lớp, kích hoạt, khôi phục, cổng tài khoản) được dựng bằng theme Keycloakify, bố cục hai cột trên máy tính (cột trái giới thiệu, cột phải biểu mẫu rộng 420–460 px) và một cột trên điện thoại (từ 360 px). Trang quản trị dùng bố cục khung chung của MRC: thanh trên cùng, menu trái theo ba nhóm Định danh, Ứng dụng, Bảo mật, vùng nội dung có đường dẫn (breadcrumb), tiêu đề, thẻ thống kê, bộ lọc và bảng.

Các quy tắc áp dụng cho mọi màn hình: (1) thông báo lỗi xác thực không tiết lộ tài khoản có tồn tại hay không; (2) mọi thao tác phá huỷ hoặc ảnh hưởng người khác (khoá, buộc đăng xuất, thu hồi bí mật, vô hiệu hoá) dùng hộp thoại xác nhận có ô lý do bắt buộc; (3) bí mật chỉ hiển thị một lần, có nút sao chép, không bao giờ hiển thị lại; (4) trường đồng bộ từ Nhân sự CRM có biểu tượng khoá và là chỉ đọc; (5) giao diện đạt mức tương phản WCAG 2.1 AA, điều hướng được bằng bàn phím, ô nhập có nhãn; (6) văn bản giao diện quản lý bằng tệp ngôn ngữ (vi, en, km), không viết cứng trong mã; (7) ngày giờ hiển thị dạng dd/mm/yyyy HH:mm theo múi giờ người dùng, số dùng dấu chấm phân cách hàng nghìn.

### 6.2. Danh mục luồng màn hình

| Mã luồng | Tên luồng | Các bước (màn hình) | Mô tả |
|---|---|---|---|
| SSO-LU-01 | Đăng nhập một lần bằng passkey (tài khoản Kế toán) | SSO-MH-01 → SSO-MH-04 → SSO-MH-07 | Nhân viên thuộc nhóm bắt buộc MFA chống lừa đảo (ví dụ Trần Bảo Ngọc – Kế toán công nợ) mở ứng dụng CRM Miracle khi chưa có phiên SSO. Sau bước mật khẩu, hệ thống chỉ chấp nhận passkey hoặc khoá bảo mật FIDO2; nếu thiết bị hoặc vị trí lần đầu xuất hiện, người dùng xác nhận tại trang cảnh báo thiết bị mới và chủ tài khoản luôn nhận email cảnh báo. Kết quả là phiên SSO với token mang acr = mrc-phr, người dùng được đưa về đúng ứng dụng đã yêu cầu. |
| SSO-LU-02 | Đăng nhập bằng TOTP và chọn phương thức thay thế | SSO-MH-01 → SSO-MH-05 → SSO-MH-06 | Nhân viên ngoài nhóm Kế toán/Quản trị (ví dụ Vũ Hoàng Nam – Nhân viên CSKH) đăng nhập Cổng làm việc bằng mật khẩu và mã TOTP từ điện thoại. Khi không dùng được ứng dụng xác thực, người dùng chọn phương thức khác đã đăng ký (OTP email, mã dự phòng); danh sách luôn bị giới hạn theo chính sách nhóm. Kết quả là phiên SSO hợp lệ hoặc hướng dẫn liên hệ CNTT khi không còn phương thức nào. |
| SSO-LU-03 | Đăng nhập sai mật khẩu và tạm khoá | SSO-MH-01 → SSO-MH-02 → SSO-MH-03 | Khi người dùng nhập sai thông tin đăng nhập, hệ thống báo lỗi chung không cho biết tài khoản có tồn tại hay không và cho biết số lần thử còn lại. Đến lần sai thứ 5 liên tiếp, đăng nhập bằng định danh đó bị tạm khoá 15 phút với đồng hồ đếm ngược, mã tham chiếu cho CNTT và lối thoát đặt lại mật khẩu. Hành vi này giống hệt nhau với định danh không tồn tại. |
| SSO-LU-04 | Quên và tự đặt lại mật khẩu | SSO-MH-13 → SSO-MH-14 → SSO-MH-15 → SSO-MH-16 | Người dùng quên mật khẩu hoặc đang bị tạm khoá (Vũ Hoàng Nam) tự yêu cầu liên kết đặt lại qua email công ty mà không cần chờ CNTT. Liên kết dùng một lần, hết hạn sau 15 phút và chỉ liên kết mới nhất có hiệu lực; phản hồi luôn trung tính để không lộ tài khoản. Khi đặt mật khẩu mới thành công, mọi phiên cũ bị đăng xuất, tạm khoá được gỡ nhưng MFA giữ nguyên; liên kết quá hạn hoặc đã dùng dẫn tới trạng thái lỗi có nút yêu cầu liên kết mới. |
| SSO-LU-05 | Kích hoạt tài khoản lần đầu | SSO-MH-08 → SSO-MH-09 → SSO-MH-10 → SSO-MH-11 → SSO-MH-12 | Nhân viên được HRM cấp tài khoản qua SCIM (ví dụ Phạm Quốc Huy – Thủ kho HN01 trong đợt triển khai SSO giai đoạn 0) đăng nhập lần đầu bằng mật khẩu tạm thời. Người dùng phải lần lượt đặt mật khẩu mới, chọn và đăng ký phương thức MFA (passkey, TOTP) và lưu mã dự phòng; không bước nào được bỏ qua và nhóm Kế toán/Quản trị bị buộc dùng passkey. Kết quả là tài khoản chuyển sang trạng thái Hoạt động và người dùng vào Cổng làm việc. |
| SSO-LU-06 | Tự quản lý tài khoản, thiết bị và đăng xuất toàn cục | SSO-MH-18 → SSO-MH-19 → SSO-MH-17 | Người dùng (Trần Bảo Ngọc) tự xem thông tin định danh lấy từ HRM, quản lý mật khẩu, passkey, mã dự phòng và liên kết Google tại sso.miraclegroup.vn/account. Tại trang Thiết bị & phiên, người dùng thu hồi phiên quên đăng xuất trên máy dùng chung hoặc đăng xuất mọi nơi; phiên cũng tự kết thúc sau 30 phút không hoạt động. Màn hình kết thúc phiên cho biết lý do và danh sách ứng dụng đã nhận thông báo đăng xuất. |
| SSO-LU-07 | Quản lý người dùng và tạo tài khoản thủ công | SSO-MH-20 → SSO-MH-21 → SSO-MH-22 | Quản trị định danh (Lê Thu Hà) tra cứu người dùng, trạng thái và mức MFA trên danh sách tổng. Nhân viên chính thức chỉ đến từ HRM; tài khoản thủ công chỉ dành cho người ngoài HRM như cộng tác viên, bắt buộc người bảo lãnh, ngày hết hạn và căn cứ. Hồ sơ chi tiết thể hiện dữ liệu HRM ở dạng khoá, nhóm, vai trò liên kết từ Cổng phân quyền và các thao tác quản trị. |
| SSO-LU-08 | Xử lý cảnh báo đăng nhập bất thường | SSO-MH-33 → SSO-MH-23 | Quy tắc phát hiện bất thường tạo cảnh báo mức Cao khi tài khoản Đỗ Khánh Linh có mật khẩu đúng nhưng MFA thất bại lặp lại từ Singapore trong lúc đang có phiên hợp lệ ở Hà Nội. Quản trị xem diễn biến trên màn hình sự kiện đăng nhập rồi mở hộp thoại khoá tài khoản và buộc đăng xuất với lý do bắt buộc. Kết quả là mọi phiên bị thu hồi, tài khoản bị khoá cho tới khi người dùng đặt lại mật khẩu và đăng ký lại MFA. |
| SSO-LU-09 | Thu hồi truy cập khi nghỉ việc theo HRM | SSO-MH-24 → SSO-MH-25 | Khi HRM ghi nhận nghỉ việc (sự kiện SCIM, luồng LDL-15), IAM tự lập kế hoạch thu hồi tại thời điểm kết thúc ngày làm việc cuối và cho quản trị xem trước toàn bộ tác động: phiên, quyền ở Cổng phân quyền, việc dở dang, tệp và tài sản cần bàn giao. Quản trị xác nhận hoặc thực hiện ngay khi cho nghỉ đột xuất; nếu không xác nhận, hệ thống vẫn tự thực hiện đúng giờ. Màn hình kết quả liệt kê từng tác vụ, cảnh báo tác vụ chưa phản hồi và giữ hồ sơ ở trạng thái vô hiệu. |
| SSO-LU-10 | Đồng bộ nhóm và cơ cấu tổ chức | SSO-MH-26 | Cây phòng ban của hai pháp nhân MRC-HN và MRC-HCM được đồng bộ từ HRM (dữ liệu chủ DLC-04) và chỉ đọc tại IAM. Quản trị tạo thêm nhóm chức năng có quy tắc thành viên tự động, ví dụ mọi thành viên Phòng Kế toán thuộc grp-passkey-required. Thuộc tính phòng ban, pháp nhân được đưa vào token để ứng dụng và Cổng phân quyền sử dụng. |
| SSO-LU-11 | Đăng ký ứng dụng kết nối (client OIDC) | SSO-MH-34 → SSO-MH-27 → SSO-MH-28 → SSO-MH-29 | Quản trị đăng ký một ứng dụng nghiệp vụ mới (Đối soát sàn & ĐVVC, môi trường UAT) theo ba bước: khai báo thông tin và mức xác thực tối thiểu, cấu hình redirect URI, phạm vi và luồng Authorization Code + PKCE, rồi nhận client secret. Hệ thống chặn cấu hình không an toàn như ký tự đại diện trong redirect URI, luồng Implicit hay Password. Client secret chỉ hiển thị một lần và phải được lưu vào kho bí mật trước khi hoàn tất. |
| SSO-LU-12 | Quản lý tài khoản dịch vụ và xoay vòng bí mật | SSO-MH-30 | Các tích hợp hệ thống với hệ thống (hoá đơn điện tử, thông báo, nền tảng dữ liệu, SCIM từ HRM) dùng tài khoản dịch vụ với luồng Client Credentials, mỗi tài khoản có chủ sở hữu là người. Khi bí mật sắp hết hạn, chủ sở hữu hoặc quản trị xoay vòng có thời gian chồng lấn để ứng dụng cập nhật không gián đoạn, hoặc thu hồi ngay khi nghi lộ. Bí mật mới chỉ hiển thị một lần. |
| SSO-LU-13 | Thiết lập chính sách bảo mật và nhà cung cấp định danh ngoài | SSO-MH-31 → SSO-MH-32 | Quản trị đề xuất chính sách mật khẩu, MFA theo nhóm, ngưỡng khoá tài khoản và thời hạn phiên; thay đổi chỉ hiệu lực khi người thứ hai có vai trò iam.security_approver duyệt. Quản trị cấu hình đăng nhập liên kết Google Workspace giới hạn tên miền miraclegroup.vn, chỉ liên kết người dùng sẵn có và không ghi đè dữ liệu HRM. Các tham số này chi phối toàn bộ màn hình đăng nhập, kích hoạt và đặt lại mật khẩu. |
| SSO-LU-14 | Chuyển đổi đăng nhập CRM Miracle sang Cổng định danh | SSO-MH-35 → SSO-MH-01 → SSO-MH-36 → SSO-MH-09 → SSO-MH-12 | Quản trị định danh (Lê Thu Hà) nhập 182 tài khoản CRM Miracle vào realm mrc, xử lý các tài khoản dùng chung, thiếu email hoặc trùng lặp, rồi mở chế độ đăng nhập song song. Mỗi nhân viên ở lần đăng nhập đầu tiên dùng tên đăng nhập và mật khẩu CRM hiện tại; hệ thống xác minh mật khẩu với CRM đúng một lần, lưu bản băm mới trong Keycloak, cho người dùng xác nhận thông tin và bắt buộc đăng ký xác thực hai lớp. Khi đạt ngưỡng, quản trị viên chuyển CRM sang chế độ Chỉ SSO và form đăng nhập cũ bị tắt. |

### 6.3. Danh mục màn hình

| Mã | Tên màn hình | Chức năng | Thuộc luồng | Người dùng |
|---|---|---|---|---|
| [SSO-MH-01](#sso-mh-01) | Đăng nhập | SSO-F01, SSO-F03 | SSO-LU-01, SSO-LU-02, SSO-LU-03, SSO-LU-14 | Mọi nhân viên và cộng tác viên có tài khoản MRC (ví dụ Trần Bảo Ngọc – Kế toán công nợ) |
| [SSO-MH-02](#sso-mh-02) | Đăng nhập sai mật khẩu | SSO-F01, SSO-F10 | SSO-LU-03 | Người dùng nhập sai thông tin đăng nhập (ví dụ Vũ Hoàng Nam – Nhân viên CSKH) |
| [SSO-MH-03](#sso-mh-03) | Tài khoản bị khoá tạm thời | SSO-F10, SSO-F04 | SSO-LU-03 | Người dùng vừa nhập sai 5 lần liên tiếp (Vũ Hoàng Nam) |
| [SSO-MH-04](#sso-mh-04) | Xác thực bằng passkey | SSO-F02, SSO-F01 | SSO-LU-01 | Người dùng thuộc nhóm bắt buộc passkey: Kế toán, Quản trị hệ thống (ví dụ Trần Bảo Ngọc) |
| [SSO-MH-05](#sso-mh-05) | Nhập mã TOTP | SSO-F02 | SSO-LU-02 | Người dùng dùng TOTP làm phương thức chính, ngoài nhóm Kế toán/Quản trị (ví dụ Vũ Hoàng Nam) |
| [SSO-MH-06](#sso-mh-06) | Chọn phương thức xác thực khác | SSO-F02 | SSO-LU-02 | Người dùng không dùng được phương thức mặc định (Vũ Hoàng Nam) |
| [SSO-MH-07](#sso-mh-07) | Cảnh báo đăng nhập từ thiết bị/vị trí mới | SSO-F12, SSO-F05 | SSO-LU-01 | Người dùng vừa xác thực thành công trên thiết bị chưa ghi nhớ (Trần Bảo Ngọc) |
| [SSO-MH-08](#sso-mh-08) | Đăng nhập lần đầu – đổi mật khẩu bắt buộc | SSO-F10, SSO-F06 | SSO-LU-05 | Nhân viên đăng nhập lần đầu sau khi được HRM cấp tài khoản (ví dụ Phạm Quốc Huy – Thủ kho HN01) |
| [SSO-MH-09](#sso-mh-09) | Đăng ký MFA bước 1 – chọn phương thức | SSO-F02 | SSO-LU-05, SSO-LU-14 | Người dùng đang kích hoạt tài khoản (Phạm Quốc Huy) |
| [SSO-MH-10](#sso-mh-10) | Đăng ký passkey | SSO-F02 | SSO-LU-05 | Người dùng đang kích hoạt tài khoản (Phạm Quốc Huy) |
| [SSO-MH-11](#sso-mh-11) | Đăng ký TOTP – quét QR | SSO-F02 | SSO-LU-05 | Người dùng đang kích hoạt tài khoản (Phạm Quốc Huy) |
| [SSO-MH-12](#sso-mh-12) | Lưu mã dự phòng – hoàn tất | SSO-F02, SSO-F06 | SSO-LU-05, SSO-LU-14 | Người dùng đang kích hoạt tài khoản (Phạm Quốc Huy) |
| [SSO-MH-13](#sso-mh-13) | Quên mật khẩu – nhập email | SSO-F04 | SSO-LU-04 | Người dùng quên mật khẩu hoặc đang bị tạm khoá (Vũ Hoàng Nam) |
| [SSO-MH-14](#sso-mh-14) | Đã gửi liên kết đặt lại mật khẩu | SSO-F04 | SSO-LU-04 | Người dùng vừa yêu cầu đặt lại mật khẩu (Vũ Hoàng Nam) |
| [SSO-MH-15](#sso-mh-15) | Đặt mật khẩu mới | SSO-F04, SSO-F10 | SSO-LU-04 | Chủ tài khoản mở liên kết đặt lại hợp lệ (Vũ Hoàng Nam) |
| [SSO-MH-16](#sso-mh-16) | Đặt lại thành công / liên kết hết hạn | SSO-F04, SSO-F05 | SSO-LU-04 | Người dùng trong luồng đặt lại mật khẩu (Vũ Hoàng Nam) |
| [SSO-MH-17](#sso-mh-17) | Phiên hết hạn / đã đăng xuất khỏi mọi ứng dụng | SSO-F05 | SSO-LU-06 | Mọi người dùng (ví dụ Trần Bảo Ngọc) |
| [SSO-MH-18](#sso-mh-18) | Cổng tài khoản cá nhân – thông tin & phương thức đăng nhập | SSO-F11, SSO-F02 | SSO-LU-06 | Mọi người dùng tự quản lý tài khoản (Trần Bảo Ngọc) |
| [SSO-MH-19](#sso-mh-19) | Thiết bị và phiên đang hoạt động (thu hồi) | SSO-F11, SSO-F05 | SSO-LU-06 | Người dùng tự quản lý phiên (Trần Bảo Ngọc) |
| [SSO-MH-20](#sso-mh-20) | Danh sách người dùng | SSO-F06 | SSO-LU-07 | Quản trị định danh (Lê Thu Hà – Phòng CNTT) |
| [SSO-MH-21](#sso-mh-21) | Tạo người dùng thủ công (cộng tác viên) | SSO-F06 | SSO-LU-07 | Quản trị định danh (Lê Thu Hà) |
| [SSO-MH-22](#sso-mh-22) | Chi tiết người dùng | SSO-F06, SSO-F07 | SSO-LU-07 | Quản trị định danh (Lê Thu Hà); bộ phận hỗ trợ CNTT chỉ xem |
| [SSO-MH-23](#sso-mh-23) | Hộp thoại khoá tài khoản / buộc đăng xuất | SSO-F06, SSO-F05 | SSO-LU-08 | Quản trị định danh (Lê Thu Hà) |
| [SSO-MH-24](#sso-mh-24) | Nghỉ việc từ HRM – xem trước tác động và xác nhận | SSO-F06, SSO-F05 | SSO-LU-09 | Quản trị định danh (Lê Thu Hà); hệ thống tự động |
| [SSO-MH-25](#sso-mh-25) | Nghỉ việc – kết quả thực hiện | SSO-F06, SSO-F05 | SSO-LU-09 | Quản trị định danh (Lê Thu Hà); quản lý trực tiếp và Phòng Nhân sự nhận báo cáo |
| [SSO-MH-26](#sso-mh-26) | Nhóm & cơ cấu tổ chức | SSO-F07 | SSO-LU-10 | Quản trị định danh (Lê Thu Hà) |
| [SSO-MH-27](#sso-mh-27) | Đăng ký ứng dụng kết nối – bước 1 thông tin | SSO-F08 | SSO-LU-11 | Quản trị định danh (Lê Thu Hà) |
| [SSO-MH-28](#sso-mh-28) | Đăng ký ứng dụng kết nối – bước 2 redirect URI, phạm vi, luồng | SSO-F08, SSO-F13 | SSO-LU-11 | Quản trị định danh (Lê Thu Hà) |
| [SSO-MH-29](#sso-mh-29) | Đăng ký ứng dụng kết nối – bước 3 client secret hiển thị một lần | SSO-F08, SSO-F13 | SSO-LU-11 | Quản trị định danh (Lê Thu Hà) |
| [SSO-MH-30](#sso-mh-30) | Tài khoản dịch vụ và xoay vòng bí mật | SSO-F09 | SSO-LU-12 | Quản trị định danh (Lê Thu Hà); chủ sở hữu tài khoản dịch vụ |
| [SSO-MH-31](#sso-mh-31) | Chính sách mật khẩu, MFA và khoá tài khoản | SSO-F10 | SSO-LU-13 | Quản trị định danh (đề xuất); người duyệt có vai trò iam.security_approver |
| [SSO-MH-32](#sso-mh-32) | Cấu hình IdP ngoài Google Workspace | SSO-F03 | SSO-LU-13 | Quản trị định danh (Lê Thu Hà) |
| [SSO-MH-33](#sso-mh-33) | Sự kiện đăng nhập & cảnh báo | SSO-F12 | SSO-LU-08 | Quản trị định danh, an ninh thông tin (Lê Thu Hà) |
| [SSO-MH-34](#sso-mh-34) | Danh sách ứng dụng kết nối | SSO-F08, SSO-F13 | SSO-LU-11 | Quản trị định danh (Lê Thu Hà, Phòng CNTT) |
| [SSO-MH-35](#sso-mh-35) | Chuyển đổi tài khoản từ CRM Miracle | SSO-F14, SSO-F06 | SSO-LU-14 | Quản trị định danh (Lê Thu Hà); Kế toán trưởng và HCNS xem báo cáo |
| [SSO-MH-36](#sso-mh-36) | Xác nhận tài khoản đã chuyển (đăng nhập lần đầu sau chuyển đổi) | SSO-F14, SSO-F02 | SSO-LU-14 | Nhân viên đang dùng CRM Miracle (ví dụ Đỗ Khánh Linh, Team 3) |

### 6.4. Đặc tả chi tiết từng màn hình

#### 6.4.1. Nhóm đăng nhập và xác thực hai lớp

<a id="sso-mh-01"></a>

##### SSO-MH-01 Đăng nhập

![SSO-MH-01 Đăng nhập](giao-dien/SSO-MH-01.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F01, SSO-F03 |
| Thuộc luồng | SSO-LU-01, SSO-LU-02, SSO-LU-03, SSO-LU-14 |
| Người dùng | Mọi nhân viên và cộng tác viên có tài khoản MRC (ví dụ Trần Bảo Ngọc – Kế toán công nợ) |
| Điều kiện vào | Người dùng mở một ứng dụng nghiệp vụ (ví dụ CRM Miracle) khi chưa có phiên SSO hợp lệ; ứng dụng chuyển hướng trình duyệt tới sso.miraclegroup.vn với yêu cầu Authorization Code + PKCE. Cũng có thể vào từ Cổng làm việc hoặc từ nút “Đăng nhập lại” ở các màn hình kết thúc phiên. |
| Màn hình tiếp theo | SSO-MH-04 (passkey) hoặc SSO-MH-05 (TOTP) khi đúng; SSO-MH-02 khi sai; SSO-MH-08 với tài khoản đăng nhập lần đầu. |

**Mục đích.** Trang đăng nhập dùng chung theo giao diện MRC của Keycloak, là bước đầu của mọi luồng đăng nhập một lần qua OpenID Connect. Người dùng nhập tên đăng nhập và mật khẩu hoặc chọn đăng nhập bằng tài khoản Google Workspace/Microsoft 365 của công ty; sau bước này hệ thống luôn chuyển sang bước xác thực hai lớp.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Nhãn ứng dụng yêu cầu đăng nhập | Nhãn chỉ đọc | — | Lấy từ tên hiển thị của client OIDC trong yêu cầu (client_id); giúp người dùng biết mình đang đăng nhập vào ứng dụng nào. |
| 2 | Tên đăng nhập hoặc email công ty | Ô nhập văn bản | Có | Chấp nhận tên đăng nhập (vd. ngoc.tb) hoặc email @miraclegroup.vn; tự bỏ khoảng trắng đầu/cuối, không phân biệt hoa thường; tối đa 100 ký tự. |
| 3 | Mật khẩu | Ô nhập mật khẩu có nút hiện/ẩn | Có | Không giới hạn ký tự đặc biệt; chỉ truyền qua HTTPS tới sso.miraclegroup.vn; không hiển thị lại sau khi gửi. |
| 4 | Ghi nhớ tên đăng nhập | Ô đánh dấu | Không | Chỉ lưu tên đăng nhập trong cookie trình duyệt 30 ngày; không kéo dài phiên và không bỏ qua MFA. Mặc định không chọn. |
| 5 | Quên mật khẩu? | Liên kết | — | Mở SSO-MH-13, điền sẵn định danh đã nhập nếu có. |
| 6 | Google Workspace / Microsoft 365 | Nút đăng nhập liên kết | — | Chỉ hiển thị IdP đang bật tại SSO-MH-32; chỉ chấp nhận tài khoản thuộc tên miền miraclegroup.vn đã có người dùng IAM tương ứng. |
| 7 | Thông báo chính sách MFA | Hộp thông tin | — | Nội dung cố định: mọi tài khoản phải xác thực hai lớp; tài khoản Kế toán và Quản trị hệ thống bắt buộc passkey. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Đăng nhập | Kiểm tra định danh và mật khẩu (so khớp bản băm, thời gian phản hồi đồng nhất) và trạng thái khoá. Đúng: chuyển bước MFA theo chính sách nhóm (SSO-MH-04 với Kế toán/Quản trị, SSO-MH-05 với người dùng TOTP); tài khoản chưa kích hoạt chuyển SSO-MH-08. Sai: hiển thị SSO-MH-02. Đạt ngưỡng sai: SSO-MH-03. |
| Đăng nhập bằng Google Workspace / Microsoft 365 | Chuyển hướng sang IdP; khi quay lại kiểm tra hd = miraclegroup.vn, email đã xác minh và khớp người dùng đang hoạt động, sau đó vẫn chuyển sang bước MFA của MRC. Không khớp: báo lỗi chung, không tạo tài khoản mới. |
| Quên mật khẩu? | Mở SSO-MH-13. |
| Đổi ngôn ngữ | Chuyển giao diện Tiếng Việt/English, giữ nguyên yêu cầu đăng nhập đang xử lý. |

**Quy tắc**

- Thông báo lỗi không bao giờ cho biết tên đăng nhập có tồn tại hay không; thời gian phản hồi với định danh không tồn tại được làm tương đương định danh thật.
- Mật khẩu chỉ được nhập tại tên miền sso.miraclegroup.vn; ứng dụng nghiệp vụ không được nhận hay lưu mật khẩu người dùng (luồng Password grant bị cấm).
- Sau bước thứ nhất luôn có bước xác thực hai lớp; không có cấu hình “chỉ mật khẩu” cho bất kỳ nhóm người dùng nào.
- Mọi lần đăng nhập thành công hay thất bại đều ghi sự kiện (LOGIN, LOGIN_ERROR) kèm IP, thiết bị, ứng dụng, hiển thị tại SSO-MH-33 và đẩy sang Nhật ký kiểm toán (SYS-08).

<a id="sso-mh-02"></a>

##### SSO-MH-02 Đăng nhập sai mật khẩu

![SSO-MH-02 Đăng nhập sai mật khẩu](giao-dien/SSO-MH-02.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F01, SSO-F10 |
| Thuộc luồng | SSO-LU-03 |
| Người dùng | Người dùng nhập sai thông tin đăng nhập (ví dụ Vũ Hoàng Nam – Nhân viên CSKH) |
| Điều kiện vào | Từ SSO-MH-01 khi tổ hợp định danh – mật khẩu không hợp lệ và bộ đếm sai liên tiếp của định danh chưa đạt 5. |
| Màn hình tiếp theo | SSO-MH-04/05 khi nhập đúng; SSO-MH-03 khi sai lần thứ 5; SSO-MH-13 khi chọn quên mật khẩu. |

**Mục đích.** Trạng thái lỗi của trang đăng nhập sau khi bước thứ nhất thất bại. Màn hình cho biết đã sai và còn bao nhiêu lần thử trước khi bị tạm khoá, gợi ý đặt lại mật khẩu, nhưng không tiết lộ tài khoản có tồn tại hay không.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Thông báo lỗi | Hộp cảnh báo đỏ | — | Nội dung cố định “Tên đăng nhập hoặc mật khẩu không đúng” kèm số lần thử còn lại (5 trừ số lần sai liên tiếp); không phân biệt sai tên hay sai mật khẩu. |
| 2 | Tên đăng nhập hoặc email công ty | Ô nhập văn bản | Có | Giữ nguyên giá trị đã nhập để người dùng sửa. |
| 3 | Mật khẩu | Ô nhập mật khẩu | Có | Bị xoá trắng sau mỗi lần sai, viền đỏ. |
| 4 | Cảnh báo Caps Lock | Nhãn trạng thái | — | Hiện khi trình duyệt phát hiện phím Caps Lock đang bật. |
| 5 | Quên mật khẩu? | Liên kết (nhấn mạnh) | — | Mở SSO-MH-13. |
| 6 | Ghi chú bảo mật | Văn bản | — | Giải thích hệ thống không cho biết trường nào sai và không xác nhận tài khoản tồn tại. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Đăng nhập | Thử lại; mỗi lần sai tăng bộ đếm; lần sai thứ 5 chuyển SSO-MH-03; nhập đúng thì chuyển bước MFA như SSO-MH-01 và đặt bộ đếm về 0. |
| Quên mật khẩu? | Chuyển SSO-MH-13 với định danh điền sẵn. |
| Đăng nhập bằng Google Workspace / Microsoft 365 | Như SSO-MH-01; bộ đếm sai mật khẩu không áp dụng cho đăng nhập liên kết nhưng tài khoản đang bị khoá vẫn bị chặn. |

**Quy tắc**

- Bộ đếm sai được tính theo chuỗi định danh đã nhập, kể cả khi định danh không tồn tại; vì vậy số lần còn lại và trạng thái khoá hiển thị giống hệt nhau giữa tài khoản thật và không có thật.
- Bộ đếm đặt lại khi đăng nhập đúng, khi đặt lại mật khẩu thành công hoặc sau 12 giờ không phát sinh lần sai mới (theo SSO-MH-31).
- Lý do thất bại chi tiết (sai mật khẩu hay định danh không tồn tại) chỉ được ghi trong sự kiện LOGIN_ERROR và chỉ quản trị xem được tại SSO-MH-33.

<a id="sso-mh-03"></a>

##### SSO-MH-03 Tài khoản bị khoá tạm thời

![SSO-MH-03 Tài khoản bị khoá tạm thời](giao-dien/SSO-MH-03.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F10, SSO-F04 |
| Thuộc luồng | SSO-LU-03 |
| Người dùng | Người dùng vừa nhập sai 5 lần liên tiếp (Vũ Hoàng Nam) |
| Điều kiện vào | Lần sai thứ 5 liên tiếp tại SSO-MH-02, hoặc người dùng thử đăng nhập lại trong thời gian đang khoá. |
| Màn hình tiếp theo | SSO-MH-13 (đặt lại mật khẩu) hoặc SSO-MH-01 sau khi hết thời gian khoá. |

**Mục đích.** Thông báo đăng nhập bằng định danh này bị tạm khoá 15 phút sau 5 lần sai liên tiếp, có đồng hồ đếm ngược và thời điểm mở lại. Màn hình đưa ra hai lối thoát: đặt lại mật khẩu qua email hoặc liên hệ CNTT kèm mã tham chiếu.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Định danh bị khoá | Nhãn | — | Hiển thị đúng chuỗi người dùng đã nhập (nam.vh@miraclegroup.vn); không xác nhận tài khoản tồn tại. |
| 2 | Đồng hồ đếm ngược | Bộ đếm phút:giây và thanh tiến độ | — | Tính từ thời điểm khoá cộng 15 phút (08:32 → 08:47); cập nhật mỗi giây; về 0 thì bật lại nút Đăng nhập. |
| 3 | Thời điểm mở lại | Nhãn | — | Giờ:phút và ngày, múi giờ GMT+7. |
| 4 | Đăng nhập (khả dụng sau …) | Nút bị vô hiệu | — | Chỉ bật khi hết thời gian khoá. |
| 5 | Đặt lại mật khẩu qua email | Nút chính | — | Mở SSO-MH-13 với định danh điền sẵn. |
| 6 | Mã tham chiếu | Mã chỉ đọc | — | Dạng LK-hhmm-xxxx, ánh xạ tới sự kiện khoá trong SSO-MH-33 để CNTT tra cứu. |
| 7 | Thông tin hỗ trợ CNTT | Khung thông tin | — | Máy lẻ 108, it@miraclegroup.vn, Zalo OA “MRC IT”; cảnh báo khả năng có người đang dò mật khẩu. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Đặt lại mật khẩu qua email | Chuyển SSO-MH-13; đặt lại thành công sẽ gỡ tạm khoá ngay (SSO-MH-16, trạng thái A). |
| Đăng nhập | Khi hết thời gian khoá, quay lại SSO-MH-01 với bộ đếm về 0. |
| Liên hệ CNTT | CNTT tra cứu theo mã tham chiếu; có thể mở khoá sớm tại SSO-MH-22 sau khi xác minh danh tính qua điện thoại. |

**Quy tắc**

- Ngưỡng 5 lần sai liên tiếp thì khoá 15 phút; nếu bị khoá tạm 3 lần trong 24 giờ, tài khoản bị khoá cho tới khi CNTT mở (theo SSO-MH-31).
- Màn hình hiển thị như nhau với định danh không tồn tại; email thông báo khoá chỉ gửi khi tài khoản thật sự tồn tại.
- Trong thời gian khoá, mọi cách đăng nhập của tài khoản (mật khẩu, Google, Microsoft 365) đều bị chặn; tự đặt lại mật khẩu qua email vẫn được phép.
- Sự kiện khoá tạo bản ghi rủi ro mức Trung bình tại SSO-MH-33 và cập nhật trạng thái “Khoá tạm đến hh:mm” tại SSO-MH-20.

<a id="sso-mh-04"></a>

##### SSO-MH-04 Xác thực bằng passkey

![SSO-MH-04 Xác thực bằng passkey](giao-dien/SSO-MH-04.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F02, SSO-F01 |
| Thuộc luồng | SSO-LU-01 |
| Người dùng | Người dùng thuộc nhóm bắt buộc passkey: Kế toán, Quản trị hệ thống (ví dụ Trần Bảo Ngọc) |
| Điều kiện vào | Sau bước mật khẩu ở SSO-MH-01 (hoặc sau đăng nhập Google/Microsoft 365) với người dùng thuộc grp-passkey-required, hoặc khi ứng dụng yêu cầu mức xác thực acr = mrc-phr (CRM Miracle phần Tài chính, phần mềm kế toán). |
| Màn hình tiếp theo | SSO-MH-07 nếu thiết bị mới; ngược lại quay về ứng dụng đã yêu cầu (CRM Miracle). |

**Mục đích.** Bước thứ hai của đăng nhập với tài khoản bắt buộc MFA chống lừa đảo. Trình duyệt gọi WebAuthn, hộp thoại hệ điều hành (Touch ID, Windows Hello hoặc khoá bảo mật) xác minh người dùng; passkey chỉ ký cho tên miền sso.miraclegroup.vn nên trang giả mạo không lợi dụng được.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Nhãn ứng dụng | Nhãn chỉ đọc | — | Tên client đang yêu cầu đăng nhập (CRM Miracle). |
| 2 | Tài khoản đang đăng nhập | Thẻ người dùng và liên kết Đổi tài khoản | — | Email đã qua bước 1; Đổi tài khoản huỷ phiên đăng nhập dở và quay lại SSO-MH-01. |
| 3 | Giải thích lý do bắt buộc | Văn bản | — | Nêu nhóm của người dùng (Kế toán) và đặc tính chống lừa đảo của passkey. |
| 4 | Dùng passkey | Nút chính | — | Gọi WebAuthn với RP ID sso.miraclegroup.vn, userVerification = required, thời gian chờ 60 giây. |
| 5 | Dùng khoá bảo mật (USB/NFC) | Nút phụ | — | Gọi WebAuthn với khoá FIDO2 rời đã đăng ký. |
| 6 | Hộp thoại hệ điều hành | Hộp thoại của trình duyệt/hệ điều hành | — | Hiển thị tên miền sso.miraclegroup.vn, tài khoản, yêu cầu Touch ID; có lựa chọn dùng điện thoại hoặc khoá bảo mật và nút Huỷ. |
| 7 | Thử cách khác | Liên kết | — | Mở SSO-MH-06 với danh sách giới hạn (passkey trên thiết bị khác, khoá bảo mật, mã dự phòng). |
| 8 | Cảnh báo phương thức không được chấp nhận | Hộp cảnh báo | — | TOTP và OTP email không hợp lệ cho nhóm Kế toán và Quản trị hệ thống. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Xác minh Touch ID/Windows Hello thành công | Máy chủ kiểm tra chữ ký, challenge, RP ID và bộ đếm chữ ký; hợp lệ thì tạo phiên SSO và cấp mã ủy quyền cho ứng dụng. Thiết bị hoặc vị trí lạ chuyển SSO-MH-07, nếu không về thẳng ứng dụng. |
| Huỷ hoặc quá 60 giây | Ở lại màn hình, báo “Chưa xác thực được passkey”, cho thử lại; 5 lần thất bại liên tiếp tạm khoá đăng nhập 15 phút. |
| Dùng điện thoại hoặc khoá bảo mật | Chuyển sang luồng hybrid (quét QR bằng điện thoại có passkey) hoặc chờ chạm khoá FIDO2. |
| Thử cách khác | Mở SSO-MH-06. |

**Quy tắc**

- Tài khoản Kế toán và Quản trị hệ thống chỉ hoàn tất đăng nhập được bằng passkey hoặc khoá bảo mật FIDO2; TOTP và OTP email bị từ chối ở máy chủ, không chỉ bị ẩn trên giao diện.
- Token phát hành sau bước này mang acr = mrc-phr và amr chứa "hwk" để ứng dụng (CRM Miracle phần Tài chính, phần mềm kế toán) kiểm tra mức xác thực.
- Đăng nhập bằng mã dự phòng (qua SSO-MH-06) chỉ tạo phiên giới hạn để đăng ký passkey mới, không cấp token cho ứng dụng nghiệp vụ và tạo cảnh báo cho CNTT.

<a id="sso-mh-05"></a>

##### SSO-MH-05 Nhập mã TOTP

![SSO-MH-05 Nhập mã TOTP](giao-dien/SSO-MH-05.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F02 |
| Thuộc luồng | SSO-LU-02 |
| Người dùng | Người dùng dùng TOTP làm phương thức chính, ngoài nhóm Kế toán/Quản trị (ví dụ Vũ Hoàng Nam) |
| Điều kiện vào | Sau bước mật khẩu thành công tại SSO-MH-01 với tài khoản có TOTP là phương thức mặc định và không bị yêu cầu passkey. |
| Màn hình tiếp theo | Ứng dụng đã yêu cầu (Cổng làm việc) hoặc SSO-MH-07; SSO-MH-06 khi chọn cách khác. |

**Mục đích.** Bước thứ hai của đăng nhập bằng mã 6 số từ ứng dụng xác thực trên điện thoại đã đăng ký. Màn hình hiển thị tên thiết bị đã đăng ký để người dùng mở đúng ứng dụng và cung cấp lối sang phương thức khác.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Tài khoản đang đăng nhập | Thẻ người dùng | — | Email đã qua bước 1, kèm liên kết Đổi tài khoản. |
| 2 | Tên thiết bị đã đăng ký | Nhãn | — | Lấy từ tên gợi nhớ đặt ở SSO-MH-11 (vd. Oppo Reno10). |
| 3 | Mã xác thực | 6 ô nhập số | Có | Chỉ nhận chữ số; tự chuyển ô; dán được cả 6 số; tự gửi khi đủ 6 số. |
| 4 | Thời gian đổi mã | Nhãn đếm ngược | — | Chu kỳ 30 giây; máy chủ chấp nhận lệch ±1 chu kỳ. |
| 5 | Xác nhận | Nút chính | — | Bật khi đủ 6 số. |
| 6 | Thử cách khác | Liên kết | — | Mở SSO-MH-06. |
| 7 | Cảnh báo chống lừa đảo | Hộp thông tin | — | Nhắc ngưỡng khoá và việc MRC không bao giờ hỏi mã qua điện thoại, Zalo, email. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Xác nhận | Kiểm tra mã theo khoá TOTP; mỗi mã chỉ dùng một lần. Đúng: tạo phiên SSO, chuyển về ứng dụng (hoặc SSO-MH-07 nếu thiết bị mới). Sai: xoá ô, báo “Mã không đúng hoặc đã hết hạn”, tăng bộ đếm. |
| Thử cách khác | Chuyển SSO-MH-06. |
| Quay lại | Huỷ phiên đăng nhập dở, về SSO-MH-01. |

**Quy tắc**

- Nhập sai mã 5 lần liên tiếp sẽ tạm khoá đăng nhập 15 phút, dùng chung ngưỡng với mật khẩu (SSO-MH-31).
- TOTP không được chấp nhận cho tài khoản Kế toán, Quản trị hệ thống và cho ứng dụng yêu cầu acr = mrc-phr; người dùng TOTP mở các ứng dụng đó sẽ được yêu cầu đăng ký passkey.
- Mã TOTP đã dùng thành công không được chấp nhận lại (chống phát lại).

<a id="sso-mh-06"></a>

##### SSO-MH-06 Chọn phương thức xác thực khác

![SSO-MH-06 Chọn phương thức xác thực khác](giao-dien/SSO-MH-06.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F02 |
| Thuộc luồng | SSO-LU-02 |
| Người dùng | Người dùng không dùng được phương thức mặc định (Vũ Hoàng Nam) |
| Điều kiện vào | Từ liên kết “Thử cách khác” ở SSO-MH-05 hoặc SSO-MH-04. |
| Màn hình tiếp theo | Màn hình nhập mã OTP email hoặc mã dự phòng (bố cục như SSO-MH-05), sau đó về ứng dụng. |

**Mục đích.** Cho phép chọn phương thức xác thực thứ hai khác trong số đã đăng ký và được chính sách nhóm cho phép: TOTP, OTP qua email, mã dự phòng hoặc passkey. Màn hình cũng nêu rõ danh sách bị giới hạn đối với tài khoản Kế toán/Quản trị.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Ứng dụng xác thực (TOTP) | Lựa chọn (radio) | — | Hiển thị tên thiết bị, ngày đăng ký; nhãn “Đang dùng” nếu là phương thức mặc định. |
| 2 | Mã OTP qua email | Lựa chọn (radio) | — | Email bị che một phần (n*******@miraclegroup.vn); mã 6 số hiệu lực 5 phút; tối đa 3 lần gửi/giờ; chỉ có khi người dùng đã bật và nhóm cho phép. |
| 3 | Mã dự phòng | Lựa chọn (radio) | — | Hiển thị số mã còn lại (9/10). |
| 4 | Passkey | Lựa chọn bị vô hiệu | — | Nhãn “Chưa có” nếu chưa đăng ký; hướng dẫn thêm tại SSO-MH-18 sau khi đăng nhập. |
| 5 | Tiếp tục | Nút chính | — | Bật khi đã chọn một phương thức khả dụng. |
| 6 | Hướng dẫn liên hệ CNTT | Văn bản | — | Dùng khi không còn phương thức nào; CNTT xác minh danh tính rồi đặt lại MFA. |
| 7 | Ghi chú nhóm passkey bắt buộc | Hộp cảnh báo | — | Mô tả danh sách giới hạn và phiên giới hạn khi dùng mã dự phòng. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Tiếp tục với Mã OTP qua email | Gửi mã qua Hệ thống thông báo tập trung (kênh Email), chuyển sang màn hình nhập mã có bố cục như SSO-MH-05; mã sai 5 lần tạm khoá 15 phút. |
| Tiếp tục với Mã dự phòng | Hiện ô nhập mã dạng 0000-0000; mã đúng bị đánh dấu đã dùng; còn từ 3 mã trở xuống thì nhắc tạo bộ mới sau khi đăng nhập. |
| Tiếp tục với TOTP | Quay lại SSO-MH-05. |
| Đổi tài khoản | Huỷ phiên dở, về SSO-MH-01. |

**Quy tắc**

- Danh sách chỉ gồm phương thức đã đăng ký và được chính sách nhóm cho phép; không thể đăng ký phương thức mới khi chưa xác thực đủ hai lớp.
- Với tài khoản Kế toán/Quản trị chỉ hiện passkey trên thiết bị khác, khoá bảo mật và mã dự phòng; đăng nhập bằng mã dự phòng chỉ mở phiên giới hạn để đăng ký passkey mới và gửi cảnh báo cho CNTT.
- Mọi lần dùng phương thức thay thế đều được ghi sự kiện và gửi email thông báo cho chủ tài khoản.

<a id="sso-mh-07"></a>

##### SSO-MH-07 Cảnh báo đăng nhập từ thiết bị/vị trí mới

![SSO-MH-07 Cảnh báo đăng nhập từ thiết bị/vị trí mới](giao-dien/SSO-MH-07.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F12, SSO-F05 |
| Thuộc luồng | SSO-LU-01 |
| Người dùng | Người dùng vừa xác thực thành công trên thiết bị chưa ghi nhớ (Trần Bảo Ngọc) |
| Điều kiện vào | Sau SSO-MH-04/05/06 thành công khi cookie thiết bị và đặc điểm trình duyệt chưa có trong danh sách ghi nhớ, hoặc vị trí ước tính khác thường lệ 30 ngày. |
| Màn hình tiếp theo | Ứng dụng đã yêu cầu (CRM Miracle), hoặc trang hướng dẫn liên hệ CNTT khi chọn “Không phải tôi”. |

**Mục đích.** Trang trung gian sau khi qua đủ hai lớp, khi hệ thống phát hiện thiết bị hoặc vị trí chưa từng dùng trong 90 ngày. Người dùng xác nhận “Đúng là tôi” để ghi nhớ thiết bị hoặc báo “Không phải tôi”; song song, email cảnh báo được gửi tới chủ tài khoản.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Thiết bị | Nhãn | — | Loại máy, hệ điều hành, trình duyệt phân tích từ User-Agent. |
| 2 | Vị trí ước tính | Nhãn và thẻ cảnh báo | — | Suy ra từ IP (GeoIP) ở mức tỉnh/thành; so với vị trí thường dùng (Hà Nội). |
| 3 | Địa chỉ IP | Nhãn | — | Che hai octet cuối với người dùng; quản trị xem đầy đủ tại SSO-MH-33. |
| 4 | Thời điểm và phương thức | Nhãn | — | Giờ đăng nhập GMT+7 và các yếu tố đã dùng (Mật khẩu + Passkey). |
| 5 | Đúng là tôi — ghi nhớ thiết bị này | Nút chính | — | Ghi nhớ thiết bị 90 ngày. |
| 6 | Không phải tôi | Nút nguy hiểm | — | Kích hoạt quy trình bảo vệ tài khoản. |
| 7 | Xem trước email cảnh báo | Khung email | — | Gửi qua SYS-03 tới email công ty, có nút “Không phải bạn? Bảo vệ tài khoản ngay” (liên kết ký số, dùng một lần, hiệu lực 24 giờ). |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Đúng là tôi | Lưu thiết bị vào danh sách ghi nhớ (SSO-MH-19), chuyển về ứng dụng đã yêu cầu. |
| Không phải tôi | Huỷ phiên vừa tạo, thu hồi token, tạm khoá tài khoản, tạo cảnh báo mức Cao tại SSO-MH-33 và thông báo Phòng CNTT; hiển thị hướng dẫn liên hệ. |
| Bảo vệ tài khoản ngay (từ email) | Đăng xuất mọi phiên, khoá tài khoản và tạo cảnh báo cho CNTT; người dùng liên hệ CNTT để mở khoá và đặt lại thông tin xác thực. |

**Quy tắc**

- Ghi nhớ thiết bị chỉ để giảm cảnh báo lặp lại, không bỏ qua bước MFA ở các lần đăng nhập sau (SSO-MH-31: “Bỏ qua MFA trên thiết bị ghi nhớ: Không cho phép”).
- Email cảnh báo luôn được gửi bất kể lựa chọn trên màn hình, vì người đang ngồi trước máy có thể không phải chủ tài khoản.
- Vị trí chỉ ước tính từ IP, không thu thập GPS; dữ liệu thiết bị lưu 13 tháng theo chính sách sự kiện đăng nhập.

#### 6.4.2. Nhóm kích hoạt tài khoản lần đầu

<a id="sso-mh-08"></a>

##### SSO-MH-08 Đăng nhập lần đầu – đổi mật khẩu bắt buộc

![SSO-MH-08 Đăng nhập lần đầu – đổi mật khẩu bắt buộc](giao-dien/SSO-MH-08.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F10, SSO-F06 |
| Thuộc luồng | SSO-LU-05 |
| Người dùng | Nhân viên đăng nhập lần đầu sau khi được HRM cấp tài khoản (ví dụ Phạm Quốc Huy – Thủ kho HN01) |
| Điều kiện vào | Người dùng đăng nhập tại SSO-MH-01 bằng mật khẩu tạm thời (gửi trong thư kích hoạt tới email cá nhân khai trong HRM) và tài khoản có hành động bắt buộc UPDATE_PASSWORD. |
| Màn hình tiếp theo | SSO-MH-09. |

**Mục đích.** Bước 1/5 của luồng kích hoạt: người dùng thay mật khẩu tạm thời bằng mật khẩu riêng. Quy tắc độ mạnh được kiểm tra và hiển thị trực tiếp khi gõ, thanh độ mạnh chỉ mang tính gợi ý.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Tài khoản | Thẻ người dùng | — | Email công ty của người dùng. |
| 2 | Mật khẩu mới | Ô nhập mật khẩu có nút hiện/ẩn | Có | Tối thiểu 12 ký tự; có chữ hoa, chữ thường, chữ số; không chứa họ tên, tên đăng nhập, email; không thuộc danh sách mật khẩu bị lộ; khác mật khẩu tạm thời. |
| 3 | Thanh độ mạnh | Thanh 4 nấc | — | Tính theo độ dài, đa dạng ký tự và từ điển; chỉ gợi ý, điều kiện bắt buộc vẫn là danh sách quy tắc. |
| 4 | Danh sách quy tắc | Danh sách kiểm tra trực tiếp | — | Mỗi quy tắc đổi ✓/✗ ngay khi gõ; quy tắc danh sách bị lộ kiểm tra phía máy chủ khi người dùng dừng gõ 500 ms. |
| 5 | Nhập lại mật khẩu mới | Ô nhập mật khẩu | Có | Phải trùng mật khẩu mới; hiện “✓ Khớp”. |
| 6 | Lưu và tiếp tục | Nút chính | — | Chỉ bật khi mọi quy tắc bắt buộc đạt. |
| 7 | Hạn mật khẩu tạm thời | Văn bản | — | 72 giờ kể từ khi cấp (07:30 12/10/2026 → 07:30 14/10/2026). |
| 8 | Tiến trình kích hoạt | Thanh bước dọc | — | 5 bước: mật khẩu, chọn MFA, passkey, ứng dụng xác thực, mã dự phòng. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Lưu và tiếp tục | Máy chủ kiểm tra lại toàn bộ chính sách, lưu bản băm, vô hiệu mật khẩu tạm, chuyển SSO-MH-09. |
| Hiện/ẩn mật khẩu | Đổi kiểu hiển thị ô nhập. |
| Đăng nhập khi mật khẩu tạm đã hết hạn | Hệ thống từ chối và hướng dẫn liên hệ CNTT hoặc Phòng Nhân sự để gửi lại thư kích hoạt. |

**Quy tắc**

- Không thể bỏ qua hay đóng bước này; không ứng dụng nào nhận được token cho tới khi hoàn tất cả 5 bước kích hoạt.
- Kiểm tra ở giao diện chỉ hỗ trợ người dùng; máy chủ luôn kiểm tra lại theo chính sách hiện hành (SSO-MH-31).
- Mật khẩu tạm thời chỉ dùng một lần và hết hạn sau 72 giờ.

<a id="sso-mh-09"></a>

##### SSO-MH-09 Đăng ký MFA bước 1 – chọn phương thức

![SSO-MH-09 Đăng ký MFA bước 1 – chọn phương thức](giao-dien/SSO-MH-09.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F02 |
| Thuộc luồng | SSO-LU-05, SSO-LU-14 |
| Người dùng | Người dùng đang kích hoạt tài khoản (Phạm Quốc Huy) |
| Điều kiện vào | Sau khi lưu mật khẩu mới ở SSO-MH-08, hoặc khi tài khoản đã có mật khẩu nhưng chưa có MFA. |
| Màn hình tiếp theo | SSO-MH-10 (đăng ký passkey). |

**Mục đích.** Bước 2/5: chọn phương thức xác thực hai lớp sẽ đăng ký. Hệ thống chỉ hiển thị lựa chọn hợp lệ theo nhóm của người dùng: nhóm Kế toán/Quản trị bị khoá ở passkey, nhóm khác cần ít nhất passkey hoặc TOTP.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Passkey | Thẻ chọn (ô đánh dấu) | Có điều kiện | Khuyến nghị cho mọi người; với nhóm Kế toán/Quản trị được chọn sẵn và không bỏ chọn được. |
| 2 | Ứng dụng xác thực (TOTP) | Thẻ chọn (ô đánh dấu) | Có điều kiện | Cho phép với nhóm ngoài Kế toán/Quản trị; ẩn với nhóm passkey bắt buộc. |
| 3 | Mã OTP qua email | Thẻ chọn (ô đánh dấu) | Không | Chỉ là phương thức bổ sung, không được chọn một mình. |
| 4 | Mã dự phòng | Thẻ chỉ đọc | — | Luôn được tạo ở bước 5. |
| 5 | Quy định theo nhóm | Hộp thông tin | — | Lấy nhóm của người dùng từ cơ cấu tổ chức HRM (Kho HN01) và bảng MFA ở SSO-MH-31. |
| 6 | Tiếp tục (n phương thức) | Nút chính | — | Bật khi có ít nhất một phương thức chính; nhãn hiển thị số phương thức đã chọn. |
| 7 | Đăng xuất | Nút phụ | — | Thoát luồng kích hoạt; lần đăng nhập sau tiếp tục từ bước còn dang dở. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Tiếp tục | Lưu các hành động bắt buộc theo lựa chọn (đăng ký passkey, cấu hình TOTP), chuyển SSO-MH-10 nếu có passkey hoặc SSO-MH-11 nếu chỉ chọn TOTP. |
| Đăng xuất | Kết thúc phiên kích hoạt; mật khẩu mới vẫn được giữ, tài khoản vẫn ở trạng thái Chưa kích hoạt. |

**Quy tắc**

- 100% tài khoản phải có MFA; không có tuỳ chọn “để sau”.
- Nhóm Kế toán và Quản trị hệ thống bắt buộc passkey; máy chủ từ chối hoàn tất kích hoạt nếu tài khoản nhóm này chưa đăng ký passkey hoặc khoá FIDO2.
- OTP email không được là phương thức duy nhất vì phụ thuộc hộp thư có thể bị chiếm.

<a id="sso-mh-10"></a>

##### SSO-MH-10 Đăng ký passkey

![SSO-MH-10 Đăng ký passkey](giao-dien/SSO-MH-10.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F02 |
| Thuộc luồng | SSO-LU-05 |
| Người dùng | Người dùng đang kích hoạt tài khoản (Phạm Quốc Huy) |
| Điều kiện vào | Từ SSO-MH-09 khi đã chọn Passkey; hoặc từ nút “Thêm passkey” ở SSO-MH-18 (khi đó yêu cầu xác thực lại). |
| Màn hình tiếp theo | SSO-MH-11. |

**Mục đích.** Bước 3/5: tạo passkey trên máy tính bằng Windows Hello và đặt tên gợi nhớ. Ảnh thể hiện trạng thái sau khi hộp thoại hệ điều hành xác minh thành công, chờ người dùng đặt tên và lưu.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Tiến trình con | Thanh 3 bước | — | Bắt đầu → Xác minh Windows Hello → Đặt tên. |
| 2 | Kết quả tạo passkey | Hộp thông báo thành công | — | Loại xác thực, cách xác minh (vân tay), thời điểm tạo. |
| 3 | Tên gợi nhớ cho passkey | Ô nhập văn bản | Có | 1–40 ký tự; gợi ý sẵn theo thiết bị; không trùng tên passkey khác của cùng người dùng. |
| 4 | Loại thiết bị xác thực | Nhãn | — | Tích hợp trên máy (platform) hoặc khoá rời (USB/NFC), lấy từ dữ liệu đăng ký. |
| 5 | Xác minh người dùng | Nhãn | — | Bắt buộc “Có” (sinh trắc học hoặc PIN). |
| 6 | Tên miền ràng buộc | Nhãn | — | RP ID sso.miraclegroup.vn. |
| 7 | Đăng ký thêm khoá bảo mật USB/NFC | Liên kết | — | Mở lại hộp thoại WebAuthn để thêm khoá FIDO2 dự phòng. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Bắt đầu (trước trạng thái trong ảnh) | Gọi WebAuthn tạo thông tin xác thực với RP ID sso.miraclegroup.vn, loại trừ passkey đã có; hộp thoại Windows Hello yêu cầu vân tay hoặc PIN. |
| Lưu và tiếp tục | Lưu khoá công khai, tên gợi nhớ, mã kiểu thiết bị; chuyển SSO-MH-11 (nếu đã chọn TOTP) hoặc SSO-MH-12. |
| Huỷ hoặc quá 60 giây | Báo lỗi và cho thử lại; không chuyển bước. |
| Đăng ký thêm khoá bảo mật | Thêm một thông tin xác thực FIDO2, quay lại màn hình với danh sách 2 mục. |

**Quy tắc**

- Chỉ chấp nhận thiết bị xác thực có xác minh người dùng; khoá không có sinh trắc học/PIN bị từ chối.
- Khoá bí mật không rời thiết bị; máy chủ chỉ lưu khoá công khai nên lộ cơ sở dữ liệu IAM không làm lộ passkey.
- Mỗi tài khoản tối đa 10 passkey/khoá; với nhóm passkey bắt buộc nên có ít nhất 2 (máy tính và điện thoại hoặc khoá FIDO2) để tránh mất truy cập.

<a id="sso-mh-11"></a>

##### SSO-MH-11 Đăng ký TOTP – quét QR

![SSO-MH-11 Đăng ký TOTP – quét QR](giao-dien/SSO-MH-11.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F02 |
| Thuộc luồng | SSO-LU-05 |
| Người dùng | Người dùng đang kích hoạt tài khoản (Phạm Quốc Huy) |
| Điều kiện vào | Từ SSO-MH-10 khi người dùng đã chọn thêm TOTP ở SSO-MH-09; hoặc từ SSO-MH-18 với người dùng được phép dùng TOTP. |
| Màn hình tiếp theo | SSO-MH-12. |

**Mục đích.** Bước 4/5: liên kết ứng dụng xác thực trên điện thoại bằng mã QR hoặc khoá nhập tay, rồi xác nhận bằng mã 6 số đầu tiên. TOTP là phương thức dự phòng khi người dùng đăng nhập ở máy chưa có passkey.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Mã QR | Ảnh QR | — | Mã hoá URI otpauth://totp/MRC:huy.pq@miraclegroup.vn với issuer MRC, SHA-1, 6 chữ số, chu kỳ 30 giây; sinh mới cho mỗi phiên đăng ký. |
| 2 | Khoá nhập thủ công | Chuỗi Base32 và nút sao chép | — | 160 bit, hiển thị theo nhóm 4 ký tự. |
| 3 | Thông số | Nhãn | — | Tài khoản, thuật toán, số chữ số, chu kỳ. |
| 4 | Mã xác nhận | 6 ô nhập số | Có | Mã hiện tại từ ứng dụng; chấp nhận lệch ±1 chu kỳ. |
| 5 | Tên thiết bị | Ô nhập văn bản | Có | 1–40 ký tự (vd. Samsung Galaxy A55); hiển thị ở SSO-MH-05/06. |
| 6 | Xác nhận và tiếp tục | Nút chính | — | Bật khi đủ 6 số và có tên thiết bị. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Xác nhận và tiếp tục | Kiểm tra mã với khoá tạm; đúng thì lưu khoá đã mã hoá và chuyển SSO-MH-12; sai báo “Mã không đúng, kiểm tra giờ trên điện thoại” và cho nhập lại. |
| Sao chép khoá | Sao chép khoá Base32 vào bộ nhớ tạm. |
| Quá 10 phút | Khoá tạm bị huỷ; tải lại trang để sinh mã QR mới. |

**Quy tắc**

- Khoá TOTP chỉ hiển thị trong phiên đăng ký này; sau khi lưu, cả người dùng lẫn quản trị đều không xem lại được.
- Khoá được lưu mã hoá trong cơ sở dữ liệu IAM; mỗi người dùng tối đa 2 thiết bị TOTP.
- Bước này không áp dụng cho nhóm Kế toán/Quản trị hệ thống.

<a id="sso-mh-12"></a>

##### SSO-MH-12 Lưu mã dự phòng – hoàn tất

![SSO-MH-12 Lưu mã dự phòng – hoàn tất](giao-dien/SSO-MH-12.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F02, SSO-F06 |
| Thuộc luồng | SSO-LU-05, SSO-LU-14 |
| Người dùng | Người dùng đang kích hoạt tài khoản (Phạm Quốc Huy) |
| Điều kiện vào | Sau khi hoàn tất phương thức cuối cùng ở SSO-MH-10 hoặc SSO-MH-11. |
| Màn hình tiếp theo | Cổng làm việc; tại SSO-MH-20 người dùng chuyển trạng thái “Hoạt động”, MFA “Passkey + TOTP”. |

**Mục đích.** Bước 5/5: hiển thị 10 mã dự phòng dùng một lần, yêu cầu người dùng lưu lại và xác nhận trước khi hoàn tất kích hoạt. Sau bước này tài khoản chuyển sang trạng thái Hoạt động và người dùng vào Cổng làm việc.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Tóm tắt phương thức đã đăng ký | Hộp thành công | — | Liệt kê passkey và TOTP kèm tên thiết bị. |
| 2 | Bộ 10 mã dự phòng | Lưới mã chỉ đọc | — | Mỗi mã 8 chữ số dạng 0000-0000, sinh ngẫu nhiên an toàn; hệ thống chỉ lưu bản băm. |
| 3 | Tải tệp .txt / Sao chép / In | Nút | — | Tệp kèm tên tài khoản và ngày tạo. |
| 4 | Cảnh báo hiển thị một lần | Hộp cảnh báo | — | Tạo bộ mã mới sẽ vô hiệu bộ cũ. |
| 5 | Tôi đã lưu mã dự phòng ở nơi an toàn | Ô đánh dấu | Có | Bắt buộc chọn để bật nút Hoàn tất. |
| 6 | Hoàn tất và vào Cổng làm việc | Nút chính | — | Bật khi đã đánh dấu xác nhận. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Hoàn tất và vào Cổng làm việc | Đổi trạng thái tài khoản từ “Chưa kích hoạt” sang “Hoạt động”, tạo phiên SSO, cấp mã ủy quyền cho Cổng làm việc, gửi email xác nhận kích hoạt và ghi sự kiện. |
| Tải / Sao chép / In | Xuất mã theo lựa chọn; ghi nhận hành động (không ghi giá trị mã) vào nhật ký. |

**Quy tắc**

- Mã dự phòng chỉ hiển thị một lần; không ai xem lại được.
- Mỗi mã dùng một lần; khi còn từ 3 mã trở xuống, hệ thống nhắc tạo bộ mới tại SSO-MH-18.
- Với nhóm passkey bắt buộc, dùng mã dự phòng chỉ mở phiên giới hạn để đăng ký passkey mới.

#### 6.4.3. Nhóm khôi phục mật khẩu và kết thúc phiên

<a id="sso-mh-13"></a>

##### SSO-MH-13 Quên mật khẩu – nhập email

![SSO-MH-13 Quên mật khẩu – nhập email](giao-dien/SSO-MH-13.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F04 |
| Thuộc luồng | SSO-LU-04 |
| Người dùng | Người dùng quên mật khẩu hoặc đang bị tạm khoá (Vũ Hoàng Nam) |
| Điều kiện vào | Liên kết “Quên mật khẩu?” ở SSO-MH-01/02 hoặc nút “Đặt lại mật khẩu qua email” ở SSO-MH-03. |
| Màn hình tiếp theo | SSO-MH-14. |

**Mục đích.** Bước 1 của luồng tự đặt lại mật khẩu: nhập email công ty hoặc tên đăng nhập để nhận liên kết đặt lại. Phản hồi luôn giống nhau dù tài khoản có tồn tại hay không.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Email công ty hoặc tên đăng nhập | Ô nhập văn bản | Có | Điền sẵn từ màn hình trước nếu có; tối đa 100 ký tự. |
| 2 | Xác minh chống máy | Tiện ích Cloudflare Turnstile | Có | Phải đạt trước khi gửi. |
| 3 | Gửi liên kết đặt lại | Nút chính | — | Bật khi có định danh và đạt xác minh. |
| 4 | Quay lại đăng nhập | Liên kết | — | Về SSO-MH-01. |
| 5 | Lưu ý chính sách | Hộp thông tin | — | Hiệu lực 15 phút, dùng một lần, tối đa 3 yêu cầu/giờ, không gỡ MFA. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Gửi liên kết đặt lại | Nếu định danh khớp tài khoản đang hoạt động hoặc đang tạm khoá: sinh token ký số dùng một lần, hết hạn sau 15 phút, huỷ mọi token đặt lại cũ và gửi email qua SYS-03. Nếu không khớp, hoặc tài khoản bị quản trị khoá/đã vô hiệu: không gửi gì. Mọi trường hợp đều chuyển SSO-MH-14 với cùng nội dung. |
| Quay lại đăng nhập | Về SSO-MH-01. |

**Quy tắc**

- Không tiết lộ tài khoản có tồn tại: thông báo, thời gian phản hồi và màn hình tiếp theo giống hệt nhau.
- Giới hạn 3 yêu cầu/giờ cho mỗi định danh và 10 yêu cầu/giờ cho mỗi IP; vượt giới hạn vẫn hiển thị SSO-MH-14 nhưng không gửi email.
- Tài khoản bị quản trị khoá (SSO-MH-23) hoặc đã vô hiệu do nghỉ việc không thể tự đặt lại mật khẩu; phải liên hệ CNTT.

<a id="sso-mh-14"></a>

##### SSO-MH-14 Đã gửi liên kết đặt lại mật khẩu

![SSO-MH-14 Đã gửi liên kết đặt lại mật khẩu](giao-dien/SSO-MH-14.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F04 |
| Thuộc luồng | SSO-LU-04 |
| Người dùng | Người dùng vừa yêu cầu đặt lại mật khẩu (Vũ Hoàng Nam) |
| Điều kiện vào | Ngay sau khi bấm “Gửi liên kết đặt lại” ở SSO-MH-13. |
| Màn hình tiếp theo | SSO-MH-15 khi mở liên kết trong email. |

**Mục đích.** Xác nhận yêu cầu đã được tiếp nhận bằng câu trung tính và hướng dẫn kiểm tra hộp thư. Màn hình kèm khung xem trước email người dùng nhận được, gửi qua Hệ thống thông báo tập trung.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Thông báo trung tính | Tiêu đề và đoạn văn | — | “Nếu … khớp với một tài khoản MRC đang hoạt động…”; nhắc lại chuỗi người dùng đã nhập. |
| 2 | Gửi lại (sau m:ss) | Nút bị vô hiệu tạm thời | — | Bật sau 60 giây; tính vào giới hạn 3 yêu cầu/giờ. |
| 3 | Quay lại đăng nhập | Liên kết | — | Về SSO-MH-01. |
| 4 | Xem trước email | Khung email | — | Người gửi no-reply@miraclegroup.vn; tiêu đề “[MRC] Yêu cầu đặt lại mật khẩu”; lời chào theo họ tên HRM; nút “Đặt lại mật khẩu”; thời điểm hết hạn (08:49 12/10/2026); thiết bị/IP yêu cầu; hướng dẫn nếu không phải bạn. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Gửi lại | Tạo token mới, token cũ mất hiệu lực ngay; gửi email mới. |
| Nhấn “Đặt lại mật khẩu” trong email | Mở SSO-MH-15 nếu token hợp lệ, hoặc SSO-MH-16 trạng thái B nếu đã hết hạn, đã dùng hoặc đã bị thay thế. |
| Quay lại đăng nhập | Về SSO-MH-01. |

**Quy tắc**

- Liên kết chứa token ký số gắn với người dùng, dùng một lần, hết hạn sau 15 phút kể từ lúc gửi; chỉ liên kết mới nhất có hiệu lực.
- Email đi qua kênh Email của SYS-03 với mẫu cố định, không chứa mật khẩu hay thông tin nhạy cảm khác.
- Nếu tài khoản không tồn tại, không có email nào được gửi nhưng màn hình vẫn giống hệt.

<a id="sso-mh-15"></a>

##### SSO-MH-15 Đặt mật khẩu mới

![SSO-MH-15 Đặt mật khẩu mới](giao-dien/SSO-MH-15.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F04, SSO-F10 |
| Thuộc luồng | SSO-LU-04 |
| Người dùng | Chủ tài khoản mở liên kết đặt lại hợp lệ (Vũ Hoàng Nam) |
| Điều kiện vào | Mở liên kết trong email khi token còn hạn, chưa dùng và là token mới nhất. |
| Màn hình tiếp theo | SSO-MH-16 (A: thành công; B: liên kết không còn hiệu lực). |

**Mục đích.** Bước đặt mật khẩu mới sau khi liên kết được xác thực. Đồng hồ hiển thị thời gian hiệu lực còn lại; quy tắc mật khẩu kiểm tra trực tiếp như khi kích hoạt, thêm quy tắc không trùng 5 mật khẩu gần nhất.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Tài khoản | Thẻ người dùng | — | Lúc này mới hiển thị email vì liên kết đã chứng minh quyền sở hữu hộp thư. |
| 2 | Thời gian hiệu lực còn lại | Thẻ đếm ngược | — | Tính đến mốc 15 phút; hết giờ khi đang nhập thì yêu cầu lưu bị từ chối. |
| 3 | Mật khẩu mới | Ô nhập mật khẩu | Có | Theo chính sách v3: tối thiểu 12 ký tự, hoa/thường/số, không chứa họ tên/email, không thuộc danh sách bị lộ, không trùng 5 mật khẩu gần nhất. |
| 4 | Thanh độ mạnh và danh sách quy tắc | Thanh 4 nấc và danh sách kiểm tra | — | Cập nhật khi gõ; quy tắc lịch sử và danh sách bị lộ kiểm tra phía máy chủ. |
| 5 | Nhập lại mật khẩu mới | Ô nhập mật khẩu | Có | Phải khớp mật khẩu mới. |
| 6 | Hậu quả khi lưu | Hộp thông tin | — | Vô hiệu liên kết, đăng xuất mọi phiên, gỡ tạm khoá, vẫn yêu cầu MFA. |
| 7 | Lưu mật khẩu mới | Nút chính | — | Bật khi đạt mọi quy tắc. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Lưu mật khẩu mới | Kiểm tra token lần cuối và chính sách mật khẩu; lưu bản băm, đánh dấu token đã dùng, thu hồi mọi phiên và token làm mới của người dùng, đặt bộ đếm sai về 0 và gỡ tạm khoá; gửi email xác nhận; chuyển SSO-MH-16 trạng thái A. |
| Lưu khi token vừa hết hạn | Không đổi mật khẩu, chuyển SSO-MH-16 trạng thái B. |

**Quy tắc**

- Đặt lại mật khẩu không gỡ hay thay đổi MFA; kẻ chiếm được hộp thư vẫn không đăng nhập được nếu không có yếu tố thứ hai.
- Mọi phiên hiện có bị đăng xuất bắt buộc, không có tuỳ chọn giữ phiên.
- Token chỉ dùng một lần: mở lại liên kết sau khi lưu thành công sẽ dẫn tới trạng thái B.

<a id="sso-mh-16"></a>

##### SSO-MH-16 Đặt lại thành công / liên kết hết hạn

![SSO-MH-16 Đặt lại thành công / liên kết hết hạn](giao-dien/SSO-MH-16.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F04, SSO-F05 |
| Thuộc luồng | SSO-LU-04 |
| Người dùng | Người dùng trong luồng đặt lại mật khẩu (Vũ Hoàng Nam) |
| Điều kiện vào | A: sau khi lưu thành công ở SSO-MH-15. B: mở liên kết đã quá 15 phút, đã được dùng, hoặc đã bị thay bởi yêu cầu mới hơn. |
| Màn hình tiếp theo | SSO-MH-01. |

**Mục đích.** Một ảnh gồm hai trạng thái kết thúc của luồng: (A) đổi mật khẩu thành công kèm danh sách tác động đã thực hiện; (B) liên kết không còn hiệu lực với các nguyên nhân có thể và nút yêu cầu liên kết mới.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | (A) Thời điểm cập nhật | Nhãn | — | Giờ, ngày đổi mật khẩu (08:37 12/10/2026). |
| 2 | (A) Danh sách tác động | Danh sách kiểm tra | — | Số phiên đã đăng xuất kèm thiết bị, tạm khoá đã gỡ, liên kết đã vô hiệu, email xác nhận đã gửi. |
| 3 | (A) Đăng nhập lại | Nút chính | — | Về SSO-MH-01; ghi chú vẫn cần MFA. |
| 4 | (B) Nguyên nhân có thể | Danh sách | — | Quá 15 phút; đã dùng; đã có yêu cầu mới hơn. Không chỉ rõ nguyên nhân cụ thể. |
| 5 | (B) Yêu cầu liên kết mới | Nút chính | — | Mở SSO-MH-13. |
| 6 | (B) Quay lại đăng nhập | Liên kết | — | Về SSO-MH-01; mật khẩu hiện tại không đổi. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Đăng nhập lại (A) | Mở SSO-MH-01; người dùng đăng nhập bằng mật khẩu mới và qua bước TOTP (SSO-MH-05). |
| Yêu cầu liên kết mới (B) | Mở SSO-MH-13, tính vào giới hạn 3 yêu cầu/giờ. |
| Quay lại đăng nhập (B) | Mở SSO-MH-01; mật khẩu cũ vẫn dùng được. |

**Quy tắc**

- Trạng thái B không cho biết tài khoản có tồn tại, chỉ nêu các nguyên nhân chung.
- Email xác nhận đổi mật khẩu luôn được gửi tới chủ tài khoản kèm hướng dẫn báo CNTT nếu không phải họ thực hiện.
- Sự kiện đổi mật khẩu (nguồn: tự phục vụ) được ghi tại SSO-MH-33 và Nhật ký kiểm toán.

<a id="sso-mh-17"></a>

##### SSO-MH-17 Phiên hết hạn / đã đăng xuất khỏi mọi ứng dụng

![SSO-MH-17 Phiên hết hạn / đã đăng xuất khỏi mọi ứng dụng](giao-dien/SSO-MH-17.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F05 |
| Thuộc luồng | SSO-LU-06 |
| Người dùng | Mọi người dùng (ví dụ Trần Bảo Ngọc) |
| Điều kiện vào | A: người dùng thao tác trên ứng dụng khi phiên SSO đã hết hạn, ứng dụng chuyển về sso.miraclegroup.vn. B: người dùng chọn “Đăng xuất mọi nơi” ở Cổng làm việc hoặc SSO-MH-19. |
| Màn hình tiếp theo | SSO-MH-01. |

**Mục đích.** Hai trạng thái kết thúc phiên: (A) phiên SSO hết hạn do không hoạt động 30 phút hoặc quá 10 giờ; (B) xác nhận đăng xuất toàn cục, liệt kê từng ứng dụng đã nhận thông báo đăng xuất.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | (A) Lý do hết hạn | Văn bản | — | Không hoạt động 30 phút hoặc đạt thời lượng tối đa 10 giờ. |
| 2 | (A) Tài khoản | Thẻ người dùng và Đổi tài khoản | — | Gợi ý tài khoản vừa dùng. |
| 3 | (A) Thông tin phiên | Bảng nhỏ | — | Ứng dụng, thời điểm hoạt động cuối, quy định phiên. |
| 4 | (A) Đăng nhập lại | Nút chính | — | Quay về đúng trang trước đó; địa chỉ quay về phải thuộc danh sách redirect URI của client. |
| 5 | (B) Danh sách ứng dụng đã đăng xuất | Danh sách trạng thái | — | Ứng dụng web: kết quả back-channel logout; ứng dụng di động: token làm mới đã thu hồi. |
| 6 | (B) Cảnh báo máy dùng chung | Hộp cảnh báo | — | Nhắc đóng toàn bộ cửa sổ trình duyệt. |
| 7 | (B) Đăng nhập lại | Nút chính | — | Về SSO-MH-01. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Đăng nhập lại (A) | Mở SSO-MH-01 với tài khoản điền sẵn; tài khoản kế toán phải qua passkey (SSO-MH-04); thành công thì quay lại trang cũ. |
| Đổi tài khoản (A) | Xoá gợi ý, mở SSO-MH-01 trống. |
| Đăng nhập lại (B) | Mở SSO-MH-01. |

**Quy tắc**

- Thời hạn phiên web: 30 phút không hoạt động, tối đa 10 giờ; access token 5 phút nên ứng dụng phát hiện hết phiên chậm nhất sau 5 phút.
- Đăng xuất toàn cục huỷ phiên SSO, thu hồi mọi token làm mới và gửi back-channel logout tới mọi ứng dụng đã đăng ký URL đăng xuất; ứng dụng không phản hồi được ghi cảnh báo.
- Dữ liệu chưa lưu thuộc trách nhiệm ứng dụng nghiệp vụ; IAM không lưu dữ liệu nghiệp vụ.

#### 6.4.4. Nhóm cổng tài khoản cá nhân

<a id="sso-mh-18"></a>

##### SSO-MH-18 Cổng tài khoản cá nhân – thông tin & phương thức đăng nhập

![SSO-MH-18 Cổng tài khoản cá nhân – thông tin & phương thức đăng nhập](giao-dien/SSO-MH-18.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F11, SSO-F02 |
| Thuộc luồng | SSO-LU-06 |
| Người dùng | Mọi người dùng tự quản lý tài khoản (Trần Bảo Ngọc) |
| Điều kiện vào | Từ menu “Hồ sơ & bảo mật” ở Cổng làm việc hoặc truy cập sso.miraclegroup.vn/account; yêu cầu đăng nhập SSO. Thao tác nhạy cảm (đổi mật khẩu, thêm/xoá passkey, tạo mã dự phòng) yêu cầu xác thực lại nếu lần xác thực gần nhất đã quá 5 phút. |
| Màn hình tiếp theo | SSO-MH-19 (Thiết bị & phiên). |

**Mục đích.** Trang tự phục vụ tại sso.miraclegroup.vn/account để xem thông tin định danh lấy từ HRM (chỉ đọc), đổi tuỳ chọn cá nhân, đổi mật khẩu và quản lý passkey, khoá bảo mật, mã dự phòng, liên kết Google Workspace. Phần cuối liệt kê hoạt động bảo mật gần đây.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Thông tin cá nhân (họ tên, mã NV, email, pháp nhân, phòng ban, chức danh, quản lý trực tiếp, điện thoại) | Ô chỉ đọc có biểu tượng khoá | — | Đồng bộ từ HRM qua SCIM; không sửa được tại đây. |
| 2 | Ngôn ngữ, Múi giờ | Danh sách chọn | Không | Tuỳ chọn hiển thị lưu tại IAM, áp dụng cho trang đăng nhập và email. |
| 3 | Mật khẩu | Dòng phương thức và nút Đổi mật khẩu | — | Hiện ngày đổi lần cuối. |
| 4 | Passkey | Danh sách thiết bị và nút Thêm/Đổi tên/Xoá | — | Tên, ngày thêm, lần dùng cuối; nhãn “Bắt buộc với nhóm Kế toán”. |
| 5 | Khoá bảo mật FIDO2 | Dòng phương thức và nút Thêm | — | Khuyến nghị làm phương thức dự phòng. |
| 6 | TOTP và OTP email | Nhãn trạng thái | — | “Không áp dụng” với nhóm passkey bắt buộc; với nhóm khác có nút thêm/xoá. |
| 7 | Mã dự phòng | Dòng phương thức và nút Tạo bộ mã mới | — | Số mã còn lại, ngày tạo. |
| 8 | Tài khoản liên kết Google Workspace | Dòng và nút Huỷ liên kết | — | Email Google, ngày liên kết. |
| 9 | Hoạt động bảo mật gần đây | Bảng | — | Thời điểm, sự kiện, thiết bị và vị trí, kết quả. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Lưu tuỳ chọn | Lưu ngôn ngữ, múi giờ. |
| Đổi mật khẩu | Yêu cầu mật khẩu hiện tại và xác thực passkey, áp dụng chính sách như SSO-MH-15; có tuỳ chọn đăng xuất các phiên khác. |
| Thêm passkey | Mở luồng như SSO-MH-10. |
| Xoá passkey | Hộp thoại xác nhận; bị chặn nếu là passkey hoặc khoá FIDO2 cuối cùng của tài khoản nhóm bắt buộc. |
| Tạo bộ mã mới | Vô hiệu bộ cũ, hiển thị bộ mới một lần như SSO-MH-12. |
| Huỷ liên kết Google | Gỡ liên kết IdP; người dùng vẫn đăng nhập bằng mật khẩu và passkey. |

**Quy tắc**

- Thông tin gốc từ HRM chỉ đọc ở mọi nơi trong IAM; đề nghị sửa gửi Phòng Nhân sự.
- Không thể xoá passkey/khoá FIDO2 cuối cùng của tài khoản Kế toán/Quản trị và không thể bật TOTP, OTP email cho nhóm này.
- Mọi thay đổi phương thức đăng nhập đều gửi email thông báo và ghi sự kiện cập nhật thông tin xác thực.

<a id="sso-mh-19"></a>

##### SSO-MH-19 Thiết bị và phiên đang hoạt động (thu hồi)

![SSO-MH-19 Thiết bị và phiên đang hoạt động (thu hồi)](giao-dien/SSO-MH-19.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F11, SSO-F05 |
| Thuộc luồng | SSO-LU-06 |
| Người dùng | Người dùng tự quản lý phiên (Trần Bảo Ngọc) |
| Điều kiện vào | Menu “Thiết bị & phiên” trong Tài khoản của tôi, hoặc từ liên kết trong email cảnh báo đăng nhập. |
| Màn hình tiếp theo | Danh sách phiên cập nhật; SSO-MH-17 (B) nếu chọn Đăng xuất mọi nơi. |

**Mục đích.** Liệt kê các phiên đăng nhập đang hoạt động, thiết bị đã ghi nhớ và lịch sử đăng nhập để người dùng tự thu hồi phiên lạ hoặc phiên quên đăng xuất. Ảnh thể hiện hộp thoại xác nhận thu hồi phiên trên máy phòng họp dùng chung PC-HOP-HCM-02.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Danh sách phiên | Thẻ phiên | — | Thiết bị, trình duyệt hoặc ứng dụng, vị trí ước tính, IP che một phần, thời điểm bắt đầu, hoạt động cuối, ứng dụng dùng phiên; phiên hiện tại có nhãn và không có nút thu hồi. |
| 2 | Thiết bị đã ghi nhớ | Bảng và nút Quên | — | Lần đầu, lần cuối; quên thiết bị khiến lần sau bị coi là thiết bị mới (SSO-MH-07). |
| 3 | Lịch sử đăng nhập 7 ngày | Bảng | — | Thời điểm, ứng dụng, phương thức, vị trí, kết quả. |
| 4 | Hộp thoại thu hồi phiên | Hộp thoại xác nhận | — | Tóm tắt phiên, giải thích back-channel logout và thời hạn token 5 phút. |
| 5 | Quên thiết bị này | Ô đánh dấu trong hộp thoại | Không | Mặc định chọn khi thu hồi. |
| 6 | Đăng xuất khỏi tất cả thiết bị khác / Đăng xuất mọi nơi | Nút | — | Thu hồi hàng loạt. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Thu hồi (trên thẻ phiên) | Mở hộp thoại xác nhận. |
| Thu hồi phiên (trong hộp thoại) | Huỷ phiên SSO đó, thu hồi token làm mới, gửi back-channel logout tới CRM Miracle và Phê duyệt; xoá thiết bị khỏi danh sách ghi nhớ nếu chọn; cập nhật danh sách. |
| Huỷ | Đóng hộp thoại, không thay đổi. |
| Đăng xuất khỏi tất cả thiết bị khác | Thu hồi mọi phiên trừ phiên hiện tại. |
| Đăng xuất mọi nơi | Thu hồi mọi phiên kể cả phiên hiện tại, chuyển SSO-MH-17 trạng thái B. |

**Quy tắc**

- Người dùng chỉ thấy và thu hồi được phiên của chính mình; quản trị thu hồi phiên người khác tại SSO-MH-22/23.
- Thu hồi có hiệu lực ngay ở IAM; ứng dụng nhận thông báo đăng xuất và token truy cập đã cấp tự hết hạn tối đa sau 5 phút.
- Ứng dụng di động MRC Work dùng token làm mới 30 ngày kèm khoá sinh trắc; thu hồi phiên di động buộc đăng nhập lại ở lần mở ứng dụng tiếp theo.

#### 6.4.5. Nhóm quản trị người dùng và vòng đời

<a id="sso-mh-20"></a>

##### SSO-MH-20 Danh sách người dùng

![SSO-MH-20 Danh sách người dùng](giao-dien/SSO-MH-20.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F06 |
| Thuộc luồng | SSO-LU-07 |
| Người dùng | Quản trị định danh (Lê Thu Hà – Phòng CNTT) |
| Điều kiện vào | Menu IAM › Định danh › Người dùng; yêu cầu vai trò iam.admin (đầy đủ) hoặc iam.helpdesk (chỉ xem và mở khoá tạm). |
| Màn hình tiếp theo | SSO-MH-22, SSO-MH-21 hoặc SSO-MH-24. |

**Mục đích.** Màn hình chính của quản trị người dùng: thống kê trạng thái tài khoản, tìm kiếm, lọc theo phòng ban, nguồn, trạng thái, MFA và truy cập hồ sơ chi tiết. Danh sách thể hiện đủ các trạng thái vòng đời: hoạt động, chưa kích hoạt, khoá tạm, chờ nghỉ việc, cộng tác viên có hạn.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Thẻ thống kê | 6 thẻ số liệu | — | Tổng, Hoạt động, Chưa kích hoạt, Khoá tạm/khoá, Chờ nghỉ việc, Đã vô hiệu; nhấn để lọc nhanh. |
| 2 | Ô tìm kiếm | Ô nhập | Không | Tìm theo họ tên, email, mã nhân viên; tối thiểu 2 ký tự. |
| 3 | Bộ lọc Phòng ban, Nguồn, Trạng thái, MFA | Danh sách chọn | Không | Phòng ban lấy từ cây SSO-MH-26; Nguồn: HRM/Thủ công; MFA: Passkey/TOTP/Chưa đăng ký. |
| 4 | Bảng người dùng | Bảng có chọn nhiều | — | Cột: người dùng, mã NV, phòng ban/chức danh, nguồn, MFA, trạng thái (kèm cờ cảnh báo), đăng nhập gần nhất; mặc định 50 dòng/trang. |
| 5 | Trạng thái | Thẻ màu | — | Hoạt động, Chưa kích hoạt, Khoá tạm đến hh:mm, Đã khoá, Chờ nghỉ việc, Đã vô hiệu. |
| 6 | Phân trang | Điều khiển | — | Tổng số bản ghi theo bộ lọc. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Nhấn một dòng | Mở SSO-MH-22; dòng “Chờ nghỉ việc” mở thêm liên kết tới SSO-MH-24. |
| + Tạo người dùng thủ công | Mở SSO-MH-21. |
| ↻ Đồng bộ từ Nhân sự | Đối soát ngay với HRM qua SCIM (ngoài nhận sự kiện thời gian thực và đối soát tự động 06:00 hằng ngày); hiển thị số bản ghi thêm/sửa/vô hiệu và lỗi. |
| ⇩ Xuất CSV | Xuất danh sách theo bộ lọc, không gồm thông tin xác thực; thao tác được ghi nhật ký. |
| Menu ⋯ trên dòng | Buộc đăng xuất, khoá tài khoản (mở SSO-MH-23), gửi liên kết đặt lại mật khẩu, mở khoá tạm. |

**Quy tắc**

- Nhân viên chính thức chỉ được tạo, sửa, vô hiệu qua HRM (SCIM, LDL-15); không tạo được người dùng thủ công trùng mã nhân viên hoặc email HRM.
- Tài khoản dịch vụ không xuất hiện ở đây mà quản lý tại SSO-MH-30.
- Tài khoản hoạt động phải có MFA 100%; tài khoản chưa kích hoạt không đăng nhập được ứng dụng nào cho tới khi hoàn tất SSO-MH-08 đến SSO-MH-12.

<a id="sso-mh-21"></a>

##### SSO-MH-21 Tạo người dùng thủ công (cộng tác viên)

![SSO-MH-21 Tạo người dùng thủ công (cộng tác viên)](giao-dien/SSO-MH-21.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F06 |
| Thuộc luồng | SSO-LU-07 |
| Người dùng | Quản trị định danh (Lê Thu Hà) |
| Điều kiện vào | Nút “+ Tạo người dùng thủ công” ở SSO-MH-20; yêu cầu vai trò iam.admin. |
| Màn hình tiếp theo | SSO-MH-22 của tài khoản mới; người được tạo nhận email kích hoạt và đi luồng kích hoạt SSO-MH-08 đến SSO-MH-12 (với TOTP). |

**Mục đích.** Form tạo tài khoản cho người ngoài HRM như cộng tác viên, đối tác, tư vấn, bắt buộc người bảo lãnh, ngày hết hạn và căn cứ. Ví dụ: cộng tác viên livestream của Team 3 Ngô Thanh Tùng do Đỗ Khánh Linh bảo lãnh.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Loại tài khoản | Lựa chọn (radio) | Có | Cộng tác viên / Đối tác – nhà cung cấp / Tư vấn – kiểm toán độc lập; quyết định nhóm mặc định và thời hạn tối đa. |
| 2 | Họ và tên | Ô nhập | Có | 2–80 ký tự, tiếng Việt có dấu. |
| 3 | Tên đăng nhập | Ô nhập | Có | Tự sinh dạng ctv.<tên><chữ cái đầu họ đệm>; chữ thường, số, dấu chấm; kiểm tra trùng trực tiếp. |
| 4 | Email liên hệ (nhận liên kết kích hoạt) | Ô nhập email | Có | Email cá nhân hoặc của đơn vị đối tác; không thuộc tên miền miraclegroup.vn; đối chiếu không trùng nhân viên HRM (email, điện thoại). |
| 5 | Đơn vị bảo trợ | Danh sách chọn theo cây phòng ban | Có | Lấy từ SSO-MH-26. |
| 6 | Người bảo lãnh | Danh sách chọn người dùng | Có | Nhân viên HRM đang hoạt động thuộc đơn vị bảo trợ hoặc cấp trên. |
| 7 | Ngày bắt đầu / Ngày hết hạn | Ô chọn ngày | Có | Hết hạn sau ngày bắt đầu và tối đa 180 ngày (Tư vấn: 90 ngày). |
| 8 | Nhóm | Danh sách chọn nhiều | Không | grp-ctv-ngoai được thêm tự động; chỉ chọn được nhóm chức năng, không chọn được nhóm HRM. |
| 9 | Xác thực hai lớp | Ô chỉ đọc | — | Theo chính sách nhóm cộng tác viên: TOTP bắt buộc. |
| 10 | Căn cứ tạo tài khoản | Vùng văn bản | Có | 20–500 ký tự, nêu số hợp đồng hoặc đề nghị. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Tạo và gửi kích hoạt | Kiểm tra hợp lệ toàn bộ; tạo tài khoản trạng thái Chưa kích hoạt, nguồn Thủ công; gửi liên kết kích hoạt hiệu lực 72 giờ tới email liên hệ; ghi nhật ký; chuyển tới SSO-MH-22 của tài khoản mới kèm thông báo thành công. |
| Huỷ | Hỏi xác nhận nếu đã nhập dữ liệu, quay về SSO-MH-20. |
| Kiểm tra trùng (tự động) | Chạy khi rời ô tên đăng nhập, email, điện thoại; trùng nhân viên HRM thì chặn với thông báo “Người này đã có trong HRM – không tạo thủ công”. |

**Quy tắc**

- Chỉ tạo thủ công cho người ngoài HRM; tài khoản thủ công trùng nhân viên HRM bị chặn.
- Tài khoản mới không có quyền ứng dụng nào; người bảo lãnh yêu cầu cấp vai trò và được phê duyệt tại Cổng phân quyền (SYS-02).
- Tài khoản tự vô hiệu lúc 23:59 ngày hết hạn, hệ thống nhắc người bảo lãnh trước 14 ngày; người bảo lãnh nghỉ việc thì tài khoản bị khoá sau 7 ngày nếu chưa có người bảo lãnh mới.

<a id="sso-mh-22"></a>

##### SSO-MH-22 Chi tiết người dùng

![SSO-MH-22 Chi tiết người dùng](giao-dien/SSO-MH-22.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F06, SSO-F07 |
| Thuộc luồng | SSO-LU-07 |
| Người dùng | Quản trị định danh (Lê Thu Hà); bộ phận hỗ trợ CNTT chỉ xem |
| Điều kiện vào | Nhấn một dòng ở SSO-MH-20, từ cảnh báo tại SSO-MH-33, hoặc tìm kiếm nhanh. |
| Màn hình tiếp theo | SSO-MH-23 (khoá, buộc đăng xuất) hoặc Cổng phân quyền. |

**Mục đích.** Hồ sơ định danh của một người dùng (Trần Bảo Ngọc): thông tin từ HRM ở dạng khoá, thuộc tính tại IAM, nhóm, vai trò liên kết từ Cổng phân quyền (chỉ xem) và tình trạng bảo mật. Đây là nơi thực hiện các thao tác quản trị trên tài khoản.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Tiêu đề hồ sơ | Ảnh đại diện, họ tên, thẻ trạng thái | — | Trạng thái, nguồn (HRM/Thủ công), nhãn chính sách (Passkey bắt buộc), mã định danh nội bộ UUID (giá trị sub trong token). |
| 2 | Thông tin từ Hệ thống Nhân sự | Nhóm trường chỉ đọc có khoá | — | Họ tên, mã NV, pháp nhân, phòng ban, chức danh, quản lý trực tiếp, ngày vào làm, trạng thái nhân sự; kèm thời điểm đồng bộ SCIM. |
| 3 | Thuộc tính tại IAM | Nhóm trường | — | Tên đăng nhập (không đổi), email đăng nhập (đã xác minh), ngôn ngữ, ghi chú quản trị tối đa 500 ký tự; chỉ ngôn ngữ và ghi chú sửa được. |
| 4 | Nhóm | Danh sách | — | Nhóm HRM, nhóm theo quy tắc tự động, nhóm thủ công, kèm nhãn nguồn. |
| 5 | Vai trò liên kết từ Cổng phân quyền | Bảng chỉ đọc | — | Mã vai trò, phạm vi dữ liệu, nguồn gán; đọc qua API SYS-02; liên kết “Mở SYS-02”. |
| 6 | Bảo mật | Danh sách chỉ số | — | Phương thức MFA, ngày đổi mật khẩu, số phiên, lần đăng nhập gần nhất (kèm cờ thiết bị mới). |
| 7 | Thanh tab | Tab | — | Thông tin, Nhóm, Vai trò, Phương thức đăng nhập, Phiên, Liên kết IdP, Nhật ký. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Gửi liên kết đặt lại mật khẩu | Gửi email như SSO-MH-14 tới người dùng; quản trị không bao giờ thấy hay tự đặt mật khẩu thay người dùng; ghi nhật ký. |
| Đặt lại MFA | Hộp thoại có lý do bắt buộc; xoá phương thức MFA hiện có và buộc đăng ký lại ở lần đăng nhập sau; với tài khoản Kế toán/Quản trị cần người duyệt thứ hai. |
| Buộc đăng xuất / Khoá tài khoản | Mở hộp thoại SSO-MH-23. |
| Lưu thay đổi | Lưu ngôn ngữ và ghi chú quản trị. |
| Mở SYS-02 | Mở trang người dùng tương ứng ở Cổng phân quyền để gán hoặc gỡ vai trò. |

**Quy tắc**

- Người dùng đồng bộ từ HRM không sửa được họ tên, phòng ban, chức danh, quản lý trực tiếp tại IAM; mọi thay đổi làm tại HRM và được SCIM đẩy sang trong vòng 1 phút.
- Vai trò và phạm vi dữ liệu không quản lý tại IAM; IAM chỉ hiển thị để tra cứu.
- Quản trị không thể khoá hay đặt lại MFA trên chính tài khoản của mình; mọi thao tác được ghi nhật ký kiểm toán kèm lý do.

<a id="sso-mh-23"></a>

##### SSO-MH-23 Hộp thoại khoá tài khoản / buộc đăng xuất

![SSO-MH-23 Hộp thoại khoá tài khoản / buộc đăng xuất](giao-dien/SSO-MH-23.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F06, SSO-F05 |
| Thuộc luồng | SSO-LU-08 |
| Người dùng | Quản trị định danh (Lê Thu Hà) |
| Điều kiện vào | Nút “Khoá tài khoản” hoặc “Buộc đăng xuất” ở SSO-MH-22, hoặc nút “Khoá tài khoản & buộc đăng xuất…” trong cảnh báo ở SSO-MH-33 (khi đó mã cảnh báo được điền sẵn). |
| Màn hình tiếp theo | SSO-MH-22 với trạng thái “Đã khoá”; cảnh báo AL-20261012-007 chuyển “Đã xử lý”. |

**Mục đích.** Hộp thoại xác nhận trên nền hồ sơ người dùng Đỗ Khánh Linh, dùng khi nghi tài khoản bị xâm phạm hoặc theo yêu cầu quản lý. Quản trị chọn khoá tài khoản, buộc đăng xuất mọi phiên, yêu cầu đặt lại thông tin xác thực khi mở khoá và bắt buộc nhập lý do.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Người dùng bị tác động | Thẻ tóm tắt | — | Họ tên, email, mã NV, chức danh, số phiên và số ứng dụng đang dùng. |
| 2 | Khoá tài khoản | Ô đánh dấu | Không | Chặn mọi cách đăng nhập kể cả IdP ngoài cho tới khi quản trị mở khoá. |
| 3 | Buộc đăng xuất khỏi mọi phiên | Ô đánh dấu | Không | Thu hồi token làm mới, gửi back-channel logout tới các ứng dụng đang dùng phiên. |
| 4 | Khi mở khoá: buộc đặt mật khẩu mới và đăng ký lại MFA | Ô đánh dấu | Không | Chỉ chọn được khi chọn Khoá tài khoản; vô hiệu TOTP và mã dự phòng hiện tại. |
| 5 | Lý do | Vùng văn bản | Có | 20–1.000 ký tự; lưu vào nhật ký kiểm toán. |
| 6 | Cảnh báo liên quan | Danh sách chọn | Không | Mã cảnh báo từ SSO-MH-33; điền sẵn khi mở từ cảnh báo. |
| 7 | Thông báo cho | Danh sách chọn nhiều | Không | Người dùng, quản lý trực tiếp (theo HRM), Phòng CNTT. |
| 8 | Cảnh báo tác động | Hộp cảnh báo | — | Ứng dụng người dùng sẽ mất truy cập; quy tắc không tự khoá mình. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Xác nhận khoá & đăng xuất | Thực hiện ngay: trạng thái “Đã khoá (quản trị)”, huỷ 4 phiên, thu hồi token, gửi back-channel logout, đánh dấu yêu cầu đặt lại; phát sự kiện iam.user.locked; gửi thông báo; chuyển cảnh báo sang “Đã xử lý”. |
| Huỷ / ✕ | Đóng hộp thoại, không thay đổi. |
| Mở khoá (về sau, tại SSO-MH-22) | Cần lý do; nếu đã chọn buộc đặt lại, người dùng phải đặt mật khẩu mới và đăng ký lại MFA ở lần đăng nhập đầu. |

**Quy tắc**

- Lý do là bắt buộc; nút xác nhận chỉ bật khi lý do đủ 20 ký tự và chọn ít nhất một hành động.
- Quản trị không thể khoá chính tài khoản của mình hoặc tài khoản quản trị cuối cùng còn hoạt động.
- Tài khoản bị quản trị khoá không thể tự đặt lại mật khẩu (SSO-MH-13 không gửi email) cho tới khi được mở khoá.
- Khoá có hiệu lực ngay tại IAM; access token đã cấp hết hạn tối đa sau 5 phút.

<a id="sso-mh-24"></a>

##### SSO-MH-24 Nghỉ việc từ HRM – xem trước tác động và xác nhận

![SSO-MH-24 Nghỉ việc từ HRM – xem trước tác động và xác nhận](giao-dien/SSO-MH-24.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F06, SSO-F05 |
| Thuộc luồng | SSO-LU-09 |
| Người dùng | Quản trị định danh (Lê Thu Hà); hệ thống tự động |
| Điều kiện vào | Mục “Vòng đời từ Nhân sự” (danh sách sự kiện vào làm, chuyển bộ phận, nghỉ việc), nhấn người dùng “Chờ nghỉ việc” ở SSO-MH-20, hoặc từ thông báo gửi quản trị khi nhận sự kiện. |
| Màn hình tiếp theo | SSO-MH-25 khi đến thời điểm thực hiện hoặc chọn Thực hiện ngay. |

**Mục đích.** Khi HRM ghi nhận nghỉ việc (sự kiện SCIM, luồng LDL-15), IAM lập kế hoạch thu hồi và hiển thị toàn bộ tác động trước thời điểm thực hiện để quản trị kiểm tra và xác nhận. Ví dụ: Lý Thị Hồng – Kế toán kho, ngày làm việc cuối 12/10/2026, thực hiện lúc 18:00.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Tiến trình | Thanh 5 bước | — | HRM ghi nhận → IAM lập kế hoạch → Quản trị xác nhận → Thực hiện → Lưu hồ sơ. |
| 2 | Tài khoản & phiên đăng nhập | Danh sách tác động | — | Vô hiệu tài khoản, số phiên sẽ thu hồi theo ứng dụng/thiết bị, token làm mới, passkey, mã dự phòng, liên kết IdP. |
| 3 | Nhóm sẽ gỡ | Danh sách | — | Nhóm HRM, nhóm theo quy tắc, nhóm thủ công. |
| 4 | Quyền sẽ bị gỡ (Cổng phân quyền) | Danh sách | — | Vai trò, phạm vi và uỷ quyền đang hiệu lực, lấy từ API SYS-02. |
| 5 | Việc dở dang chuyển giao | Danh sách | — | Việc chờ duyệt (SYS-06), tệp sở hữu (SYS-07); người nhận mặc định là quản lý trực tiếp theo HRM (Nguyễn Minh Tuấn). |
| 6 | Tài sản bàn giao (từ HRM) | Danh sách kiểm | — | Thiết bị CNTT đã cấp (laptop, YubiKey); CNTT đánh dấu khi đã thu hồi. |
| 7 | Thời điểm thực hiện | Lựa chọn (radio) | Có | Theo lịch HRM (mặc định) hoặc Thực hiện ngay. |
| 8 | Ghi chú | Vùng văn bản | Có điều kiện | Bắt buộc khi chọn Thực hiện ngay, tối thiểu 20 ký tự. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Xác nhận kế hoạch | Ghi nhận người xác nhận và thời điểm; giữ lịch 12/10/2026 18:00. |
| Thực hiện ngay | Yêu cầu ghi chú lý do; thực hiện toàn bộ tác vụ ngay lập tức và chuyển SSO-MH-25. |
| Đổi người nhận bàn giao | Chọn người nhận khác trong cùng phòng ban thay cho quản lý trực tiếp. |
| Đánh dấu tài sản đã thu hồi | Cập nhật danh sách kiểm và đồng bộ trạng thái về HRM. |

**Quy tắc**

- Nếu quản trị không xác nhận, hệ thống vẫn tự thực hiện đúng thời điểm HRM; không ai giữ được quyền truy cập quá ngày làm việc cuối.
- Quản trị không lùi được ngày thực hiện; muốn thay đổi phải sửa tại HRM, sự kiện SCIM mới sẽ cập nhật kế hoạch.
- Danh sách tác động được tính lại ngay trước khi thực hiện để bao gồm phiên và quyền phát sinh sau lúc xem trước.
- Tài khoản không bị xoá mà chuyển sang vô hiệu để phục vụ kiểm toán.

<a id="sso-mh-25"></a>

##### SSO-MH-25 Nghỉ việc – kết quả thực hiện

![SSO-MH-25 Nghỉ việc – kết quả thực hiện](giao-dien/SSO-MH-25.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F06, SSO-F05 |
| Thuộc luồng | SSO-LU-09 |
| Người dùng | Quản trị định danh (Lê Thu Hà); quản lý trực tiếp và Phòng Nhân sự nhận báo cáo |
| Điều kiện vào | Tự hiển thị sau khi kế hoạch ở SSO-MH-24 được thực hiện; mở lại từ mục “Vòng đời từ Nhân sự” hoặc từ hồ sơ người dùng đã vô hiệu. |
| Màn hình tiếp theo | Kết thúc luồng; người dùng hiển thị “Đã vô hiệu” tại SSO-MH-20. |

**Mục đích.** Báo cáo kết quả từng tác vụ thu hồi theo thời gian thực sau khi kế hoạch nghỉ việc được thực hiện. Màn hình nêu rõ tác vụ chưa phản hồi, ảnh hưởng thực tế và việc thủ công còn lại cho CNTT.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Tiến trình | Thanh 5 bước | — | Các bước hoàn tất kèm thời điểm và người xác nhận. |
| 2 | Bảng tác vụ | Bảng | — | Thời điểm (đến giây), tác vụ, hệ thống thực hiện, kết quả (Thành công / Chưa phản hồi / Chờ xử lý). |
| 3 | Tóm tắt | Danh sách chỉ số | — | Trạng thái tài khoản, thời gian truy cập còn lại (phải bằng 0), số tác vụ tự động thành công, mã nhật ký kiểm toán, người nhận báo cáo. |
| 4 | Cảnh báo tác vụ chưa hoàn tất | Hộp cảnh báo | — | Mô tả ảnh hưởng và cơ chế tự thử lại. |
| 5 | Ghi chú lưu hồ sơ | Hộp thông tin | — | Giữ hồ sơ vô hiệu; kích hoạt lại khi HRM ghi nhận quay lại làm việc. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Thử lại tác vụ lỗi | Gửi lại các tác vụ chưa thành công (vd. xác nhận đăng xuất MRC Work Android) và cập nhật bảng. |
| ⇩ Biên bản (PDF) | Xuất biên bản thu hồi gồm danh sách tác vụ, thời điểm, mã nhật ký; lưu vào Quản lý tệp (SYS-07). |
| Đánh dấu tài sản đã thu hồi | Cập nhật dòng tác vụ thủ công thu hồi laptop và YubiKey. |

**Quy tắc**

- Thời gian truy cập còn lại phải bằng 0 ngay sau bước thu hồi phiên và token; thiết bị chưa xác nhận đăng xuất cũng không gọi được API vì token đã bị thu hồi.
- Các hệ thống nhận sự kiện iam.user.deactivated qua Kafka (CloudEvents) tự gỡ dữ liệu phiên của mình; IAM theo dõi xác nhận và thử lại 3 lần, cách 10 phút.
- Hồ sơ định danh không bị xoá; mã nhân viên và email không được cấp lại cho người khác.

<a id="sso-mh-26"></a>

##### SSO-MH-26 Nhóm & cơ cấu tổ chức

![SSO-MH-26 Nhóm & cơ cấu tổ chức](giao-dien/SSO-MH-26.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F07 |
| Thuộc luồng | SSO-LU-10 |
| Người dùng | Quản trị định danh (Lê Thu Hà) |
| Điều kiện vào | Menu IAM › Nhóm & cơ cấu tổ chức. |
| Màn hình tiếp theo | SSO-MH-22 khi nhấn một thành viên. |

**Mục đích.** Hiển thị cây phòng ban đồng bộ từ HRM (dữ liệu chủ DLC-04 Tổ chức nội bộ) và các nhóm chức năng tạo tại IAM. Khung chi tiết của một đơn vị (Phòng Kế toán – MRC Hà Nội) cho thấy thuộc tính, claim đưa vào token, chính sách áp dụng và thành viên.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Ô tìm phòng ban, nhóm | Ô nhập | Không | Tìm theo tên hoặc mã đơn vị. |
| 2 | Cây tổ chức | Cây mở/thu | — | MRC → pháp nhân (MRC-HN, MRC-HCM) → phòng ban → tổ; số thành viên; biểu tượng khoá với nút đồng bộ HRM. |
| 3 | Nhóm chức năng | Danh sách | — | grp-passkey-required, grp-erp-users, grp-it-admin, grp-ctv-ngoai; biểu tượng bánh răng (sửa được). |
| 4 | Thông tin đơn vị | Nhóm trường chỉ đọc | — | Mã đơn vị DLC-04, đơn vị cha, trưởng bộ phận, số thành viên, đường dẫn. |
| 5 | Thuộc tính đưa vào token | Khối mã | — | department, legal_entity, groups; dùng cho ứng dụng và Cổng phân quyền. |
| 6 | Chính sách áp dụng | Hộp thông tin | — | Quy tắc tự gán nhóm và chính sách MFA kế thừa. |
| 7 | Bảng thành viên | Bảng phân trang | — | Thành viên, chức danh, trạng thái, MFA. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| ↻ Đồng bộ từ Nhân sự | Đối soát toàn bộ cây với HRM; báo số đơn vị thêm/sửa/ngừng và lỗi. |
| + Nhóm chức năng | Tạo nhóm IAM: tên (tiền tố grp-), mô tả, quy tắc thành viên theo phòng ban/chức danh hoặc thủ công, chính sách áp dụng. |
| Lịch sử đồng bộ | Xem các lần đồng bộ và thay đổi. |
| Chọn nút trên cây | Hiển thị chi tiết đơn vị hoặc nhóm ở khung phải; nhấn thành viên mở SSO-MH-22. |

**Quy tắc**

- Nút đồng bộ từ HRM chỉ đọc: không đổi tên, di chuyển hay thêm/bớt thành viên tại IAM; thay đổi chỉ xảy ra khi HRM thay đổi.
- Quy tắc nhóm chức năng chạy lại mỗi khi HRM đổi phòng ban/chức danh, bảo đảm mọi thành viên Phòng Kế toán (mọi pháp nhân) luôn thuộc grp-passkey-required.
- Không xoá được nhóm chức năng đang được chính sách hoặc client tham chiếu.

#### 6.4.6. Nhóm ứng dụng kết nối và tài khoản dịch vụ

<a id="sso-mh-27"></a>

##### SSO-MH-27 Đăng ký ứng dụng kết nối – bước 1 thông tin

![SSO-MH-27 Đăng ký ứng dụng kết nối – bước 1 thông tin](giao-dien/SSO-MH-27.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F08 |
| Thuộc luồng | SSO-LU-11 |
| Người dùng | Quản trị định danh (Lê Thu Hà) |
| Điều kiện vào | Menu “Ứng dụng kết nối” › “+ Đăng ký ứng dụng (OIDC)”; yêu cầu vai trò iam.admin. |
| Màn hình tiếp theo | SSO-MH-28. |

**Mục đích.** Bước 1/3 khai báo một ứng dụng nghiệp vụ dùng SSO qua OpenID Connect (ví dụ Đối soát sàn & ĐVVC, môi trường UAT): tên, client ID, loại client, môi trường, đơn vị sở hữu, đầu mối kỹ thuật và mức xác thực tối thiểu.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Tên hiển thị | Ô nhập | Có | 3–60 ký tự; hiển thị trên trang đăng nhập và Cổng làm việc. |
| 2 | Client ID | Ô nhập | Có | Chữ thường, số, gạch ngang, 3–40 ký tự; duy nhất trong realm; không đổi sau khi tạo; kiểm tra trùng trực tiếp. |
| 3 | Loại ứng dụng | Lựa chọn dạng thẻ | Có | Web có máy chủ (confidential) / SPA – di động (public, PKCE bắt buộc) / Máy với máy (vô hiệu, chuyển SSO-MH-30). |
| 4 | Môi trường | Danh sách chọn | Có | Phát triển / UAT / Production; Production cần CISO phê duyệt. |
| 5 | URL trang chủ | Ô nhập URL | Có | HTTPS, thuộc tên miền miraclegroup.vn hoặc tên miền nhà cung cấp đã duyệt. |
| 6 | Đơn vị sở hữu nghiệp vụ / Đầu mối kỹ thuật | Danh sách chọn người dùng | Có | Người dùng đang hoạt động; nhận nhắc hạn bí mật và yêu cầu rà soát. |
| 7 | Mức xác thực tối thiểu (ACR) | Danh sách chọn | Có | Tiêu chuẩn (MFA bất kỳ) / Chống lừa đảo – passkey (mrc-phr); ứng dụng dữ liệu kế toán bắt buộc mrc-phr. |
| 8 | Mô tả | Vùng văn bản | Không | Tối đa 500 ký tự. |
| 9 | Kiểm tra trước khi tiếp tục | Danh sách kiểm tự động | — | Client ID không trùng, URL hợp lệ, chủ sở hữu đang hoạt động, ACR phù hợp loại dữ liệu. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Tiếp tục → | Kiểm tra hợp lệ, lưu bản nháp, chuyển SSO-MH-28. |
| Huỷ | Xoá bản nháp sau khi xác nhận, về danh sách ứng dụng. |

**Quy tắc**

- Ứng dụng chỉ nhận danh tính từ IAM; quyền chi tiết được đăng ký ở Cổng phân quyền (AUZ-F01).
- Ứng dụng xử lý dữ liệu kế toán, tài chính phải đặt ACR mrc-phr để mọi người dùng, kể cả người ngoài nhóm Kế toán, xác thực bằng passkey.
- Ứng dụng chỉ hỗ trợ SAML 2.0 đăng ký qua mẫu riêng; không hỗ trợ luồng Implicit và Password.

<a id="sso-mh-28"></a>

##### SSO-MH-28 Đăng ký ứng dụng kết nối – bước 2 redirect URI, phạm vi, luồng

![SSO-MH-28 Đăng ký ứng dụng kết nối – bước 2 redirect URI, phạm vi, luồng](giao-dien/SSO-MH-28.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F08, SSO-F13 |
| Thuộc luồng | SSO-LU-11 |
| Người dùng | Quản trị định danh (Lê Thu Hà) |
| Điều kiện vào | Từ SSO-MH-27 sau khi bấm Tiếp tục. |
| Màn hình tiếp theo | SSO-MH-29. |

**Mục đích.** Bước 2/3: cấu hình địa chỉ chuyển hướng, luồng xác thực (Authorization Code + PKCE bắt buộc), phạm vi dữ liệu trong token, thời hạn token và cách xác thực client. Ảnh thể hiện kiểm tra hợp lệ chặn redirect URI có ký tự đại diện và vô hiệu nút tạo.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Redirect URI | Danh sách ô nhập URL | Có | Ít nhất 1; khớp chính xác; chỉ HTTPS (http://localhost chỉ cho môi trường Phát triển); cấm ký tự đại diện, fragment, địa chỉ IP. |
| 2 | Post-logout redirect URI | Ô nhập URL | Không | Cùng quy tắc với redirect URI. |
| 3 | Web origin (CORS) | Ô nhập | Không | Chỉ nguồn gốc, không có đường dẫn. |
| 4 | Back-channel logout URL | Ô nhập URL | Có (web có máy chủ) | Nhận logout token khi đăng xuất toàn cục. |
| 5 | Luồng xác thực | Danh sách ô đánh dấu | — | Authorization Code + PKCE S256 (bắt buộc, khoá); Refresh token xoay vòng (bật); Implicit (cấm); Resource Owner Password (cấm); Client Credentials (tách sang tài khoản dịch vụ). |
| 6 | Phạm vi (scope) | Danh sách ô đánh dấu | Có | openid (bắt buộc), profile, email, mrc.org; offline_access cần CISO duyệt. |
| 7 | Thời hạn token | Ô nhập | Có | Access token 5 phút (tối đa 15); token làm mới 30 phút không hoạt động, tối đa 10 giờ. |
| 8 | Xác thực client | Danh sách chọn | Có | client_secret_basic hoặc private_key_jwt (khuyến nghị). |
| 9 | Xem trước ID token | Khối mã | — | Claim mẫu theo phạm vi đã chọn. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Tạo ứng dụng → | Chỉ bật khi không còn lỗi; tạo client, sinh client secret (với client_secret_basic), chuyển SSO-MH-29. |
| + Thêm URI / 🗑 | Thêm hoặc xoá dòng redirect URI; kiểm tra ngay khi rời ô. |
| ← Quay lại | Về SSO-MH-27, giữ dữ liệu đã nhập. |

**Quy tắc**

- Authorization Code + PKCE (S256) là luồng duy nhất cho người dùng; Implicit và Resource Owner Password bị cấm ở cấp realm.
- Redirect URI phải khớp chính xác, không cho ký tự đại diện, để chống đánh cắp mã ủy quyền.
- Token không chứa vai trò chi tiết; ứng dụng kiểm tra quyền qua API quyết định của SYS-02. Token ký RS256, khoá công khai công bố qua JWKS và xoay vòng 90 ngày.

<a id="sso-mh-29"></a>

##### SSO-MH-29 Đăng ký ứng dụng kết nối – bước 3 client secret hiển thị một lần

![SSO-MH-29 Đăng ký ứng dụng kết nối – bước 3 client secret hiển thị một lần](giao-dien/SSO-MH-29.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F08, SSO-F13 |
| Thuộc luồng | SSO-LU-11 |
| Người dùng | Quản trị định danh (Lê Thu Hà) |
| Điều kiện vào | Ngay sau khi bấm “Tạo ứng dụng” ở SSO-MH-28 thành công. |
| Màn hình tiếp theo | Trang chi tiết ứng dụng; tiếp theo đăng ký tài nguyên tại Cổng phân quyền. |

**Mục đích.** Bước 3/3: xác nhận đã tạo client và hiển thị client secret duy nhất một lần cùng các điểm cuối OpenID Connect. Quản trị phải xác nhận đã lưu bí mật vào kho bí mật trước khi hoàn tất.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Kết quả tạo | Hộp thành công | — | Tên ứng dụng, thời điểm, người tạo, trạng thái. |
| 2 | Client ID | Ô chỉ đọc và nút Sao chép | — | doisoat-web. |
| 3 | Client secret | Ô chỉ đọc nổi bật và nút Sao chép | — | Chuỗi ngẫu nhiên tối thiểu 256 bit, tiền tố mrc_cs_; chỉ hiển thị trên trang này. |
| 4 | Hạn bí mật | Nhãn | — | 180 ngày (đến 10/04/2027); nhắc xoay vòng trước 14 ngày. |
| 5 | Cảnh báo hiển thị một lần | Hộp cảnh báo đỏ | — | Không ai xem lại được; hệ thống chỉ lưu bản băm. |
| 6 | Tôi đã lưu bí mật vào kho bí mật | Ô đánh dấu | Có | Bật nút Hoàn tất. |
| 7 | Điểm cuối OpenID Connect | Danh sách | — | Issuer, Discovery, Authorization, Token, JWKS. |
| 8 | Bước tiếp theo | Danh sách hướng dẫn | — | Cấu hình ứng dụng, đăng ký tài nguyên ở SYS-02, kiểm thử UAT, xin kích hoạt Production. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| ⧉ Sao chép | Sao chép giá trị; ghi nhận hành động (không ghi giá trị) vào nhật ký. |
| Tải cấu hình .env | Tải tệp gồm issuer, client ID, redirect URI; không kèm bí mật. |
| Hoàn tất | Ẩn vĩnh viễn bí mật (chỉ còn 4 ký tự cuối để nhận diện) và chuyển về trang chi tiết ứng dụng. |
| Rời trang khi chưa xác nhận | Hộp thoại cảnh báo bí mật sẽ không xem lại được. |

**Quy tắc**

- Client secret chỉ hiển thị một lần; IAM chỉ lưu bản băm nên kể cả quản trị viên cũng không xem lại được. Mất bí mật thì tạo bí mật mới, bí mật cũ bị thu hồi.
- Bí mật phải lưu vào Vault/Kubernetes Secret của đúng môi trường; cấm gửi qua email, chat hoặc đưa vào mã nguồn.
- Client Production chỉ hoạt động sau khi CISO duyệt; client UAT không chấp nhận redirect URI của Production.

<a id="sso-mh-30"></a>

##### SSO-MH-30 Tài khoản dịch vụ và xoay vòng bí mật

![SSO-MH-30 Tài khoản dịch vụ và xoay vòng bí mật](giao-dien/SSO-MH-30.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F09 |
| Thuộc luồng | SSO-LU-12 |
| Người dùng | Quản trị định danh (Lê Thu Hà); chủ sở hữu tài khoản dịch vụ |
| Điều kiện vào | Menu IAM › Tài khoản dịch vụ; hoặc từ email nhắc hạn bí mật gửi chủ sở hữu. |
| Màn hình tiếp theo | Bí mật mới hiển thị một lần; danh sách cập nhật trạng thái “Hoạt động” với hạn mới. |

**Mục đích.** Quản lý danh tính dùng cho hệ thống gọi hệ thống (luồng Client Credentials): danh sách, chủ sở hữu, phương thức xác thực, hạn bí mật và lịch sử. Ảnh thể hiện hộp thoại xoay vòng bí mật cho svc-hddt-sync sắp hết hạn.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Bảng tài khoản dịch vụ | Bảng | — | Tên và mục đích, chủ sở hữu, cách xác thực (client_secret/private_key_jwt), hạn bí mật hoặc khoá (tô cam khi còn từ 14 ngày trở xuống), dùng lần cuối, trạng thái. |
| 2 | Chi tiết tài khoản | Khung bên | — | Chủ sở hữu nghiệp vụ và kỹ thuật, vai trò dịch vụ ở SYS-02, thời hạn token, dải IP được phép, thống kê sử dụng. |
| 3 | Lịch sử bí mật | Bảng | — | Số thứ tự, ngày tạo, hết hạn, trạng thái. |
| 4 | Cách xoay vòng | Lựa chọn (radio) trong hộp thoại | Có | Có thời gian chồng lấn (mặc định) hoặc thu hồi ngay bí mật cũ. |
| 5 | Bí mật cũ còn hiệu lực | Danh sách chọn | Có điều kiện | 1 giờ / 24 giờ / 72 giờ; tối đa 72 giờ; hiển thị mốc hết hạn cụ thể. |
| 6 | Hạn bí mật mới | Danh sách chọn | Có | 90 hoặc 180 ngày. |
| 7 | Phiếu thay đổi | Ô nhập | Không | Mã phiếu CHG liên quan. |
| 8 | Lý do | Vùng văn bản | Có | Tối thiểu 10 ký tự. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| ↻ Xoay vòng bí mật | Mở hộp thoại xoay vòng. |
| Tạo bí mật mới | Sinh bí mật #4 và hiển thị một lần (như SSO-MH-29); bí mật #3 còn hiệu lực đến hết thời gian chồng lấn rồi tự thu hồi; gửi thông báo cho chủ sở hữu. |
| Thu hồi ngay bí mật cũ (phương án) | Bí mật cũ mất hiệu lực tức thì; token đã cấp hết hạn tối đa sau 5 phút; tạo sự cố nếu chọn vì nghi lộ. |
| + Tạo tài khoản dịch vụ | Form: tên svc-…, mục đích, chủ sở hữu (người), cách xác thực, dải IP; quyền gán tại SYS-02. |
| Huỷ | Đóng hộp thoại, không thay đổi. |

**Quy tắc**

- Mỗi tài khoản dịch vụ phải có chủ sở hữu là người đang hoạt động; chủ sở hữu nghỉ việc thì quyền sở hữu chuyển cho quản lý trực tiếp theo luồng SSO-MH-24.
- Tài khoản dịch vụ không đăng nhập giao diện, không có refresh token; access token tối đa 5 phút và chỉ cấp cho yêu cầu từ dải IP đã khai báo.
- Bí mật chỉ hiển thị một lần; hệ thống nhắc trước 14 ngày và tự vô hiệu bí mật quá hạn.

#### 6.4.7. Nhóm chính sách, IdP ngoài và sự kiện đăng nhập

<a id="sso-mh-31"></a>

##### SSO-MH-31 Chính sách mật khẩu, MFA và khoá tài khoản

![SSO-MH-31 Chính sách mật khẩu, MFA và khoá tài khoản](giao-dien/SSO-MH-31.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F10 |
| Thuộc luồng | SSO-LU-13 |
| Người dùng | Quản trị định danh (đề xuất); người duyệt có vai trò iam.security_approver |
| Điều kiện vào | Menu IAM › Bảo mật › Chính sách bảo mật. |
| Màn hình tiếp theo | Chính sách mới áp dụng cho các màn hình SSO-MH-01 đến SSO-MH-15. |

**Mục đích.** Thiết lập tập trung chính sách mật khẩu, MFA theo nhóm người dùng, ngưỡng khoá tài khoản và thời hạn phiên. Chính sách được quản lý theo phiên bản và chỉ hiệu lực khi người thứ hai duyệt.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Mật khẩu | Nhóm tham số | — | Độ dài tối thiểu 12; hoa/thường/số; chặn danh sách bị lộ; không chứa định danh; không trùng 5 mật khẩu gần nhất; không đổi định kỳ; mật khẩu tạm 72 giờ; liên kết đặt lại 15 phút dùng 1 lần; 3 yêu cầu/giờ. |
| 2 | Bảng MFA theo nhóm | Bảng | — | Nhóm → phương thức bắt buộc → phương thức được dùng thêm; nhóm Kế toán và Quản trị khoá ở Passkey/FIDO2. |
| 3 | Đăng ký MFA với tài khoản mới | Danh sách chọn | Có | Ngay lần đầu, không bỏ qua (cố định). |
| 4 | Bỏ qua MFA trên thiết bị ghi nhớ | Danh sách chọn | Có | Không cho phép (mặc định). |
| 5 | Đăng nhập qua Google / Microsoft 365 | Danh sách chọn | Có | Vẫn áp dụng MFA của MRC. |
| 6 | Khoá tài khoản | Nhóm tham số | — | 5 lần sai liên tiếp; khoá 15 phút; đặt lại bộ đếm khi đăng nhập đúng hoặc sau 12 giờ; 3 lần khoá tạm trong 24 giờ thì khoá đến khi CNTT mở; áp dụng cho mã OTP; đếm cả định danh không tồn tại. |
| 7 | Phiên | Nhóm tham số | — | Không hoạt động 30 phút; tối đa 10 giờ; ứng dụng MRC Work 30 ngày kèm khoá sinh trắc. |
| 8 | Phiên bản chính sách | Thẻ | — | Phiên bản đang áp dụng (v3, hiệu lực 01/10/2026) và trạng thái bản nháp. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Lưu bản nháp | Lưu thay đổi vào bản nháp v4, chưa có hiệu lực. |
| Gửi duyệt (4 mắt) | Gửi cho người có vai trò iam.security_approver khác người đề xuất; khi được duyệt, phiên bản mới hiệu lực ngay hoặc theo ngày hẹn. |
| Lịch sử phiên bản | Xem, so sánh các phiên bản cùng người đề xuất, người duyệt. |

**Quy tắc**

- Người đề xuất không tự duyệt; mọi thay đổi được ghi vào nhật ký kiểm toán bất biến (SYS-08).
- Không thể hạ MFA của nhóm Kế toán và Quản trị xuống dưới passkey/FIDO2 và không thể tắt MFA cho bất kỳ nhóm nào.
- Tăng độ mạnh mật khẩu không buộc mọi người đổi ngay mà áp dụng ở lần đổi tiếp theo, trừ khi người duyệt chọn “buộc đổi”.

<a id="sso-mh-32"></a>

##### SSO-MH-32 Cấu hình IdP ngoài Google Workspace

![SSO-MH-32 Cấu hình IdP ngoài Google Workspace](giao-dien/SSO-MH-32.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F03 |
| Thuộc luồng | SSO-LU-13 |
| Người dùng | Quản trị định danh (Lê Thu Hà) |
| Điều kiện vào | Menu IAM › Bảo mật › IdP liên kết ngoài, chọn thẻ Google Workspace. |
| Màn hình tiếp theo | Nút đăng nhập Google Workspace tại SSO-MH-01 hoạt động theo cấu hình mới. |

**Mục đích.** Cấu hình đăng nhập liên kết bằng Google Workspace của công ty: thông tin client OIDC phía Google, giới hạn tên miền miraclegroup.vn, chính sách liên kết lần đầu chỉ với người dùng sẵn có, ánh xạ thuộc tính và kiểm tra kết nối.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Danh sách IdP | Thẻ chọn | — | Google Workspace, Microsoft 365 (Entra ID), Thêm nhà cung cấp; số tài khoản liên kết, trạng thái. |
| 2 | Alias và Hiển thị trên trang đăng nhập | Ô nhập và công tắc | Có | Alias không đổi sau khi tạo; công tắc bật thì nút xuất hiện ở SSO-MH-01. |
| 3 | Client ID / Client secret (Google Cloud) | Ô nhập / ô che | Có | Bí mật lưu trong Vault, có hạn xoay vòng. |
| 4 | Tên miền được phép (hd) | Ô thẻ | Có | Chỉ miraclegroup.vn. |
| 5 | Khi đăng nhập lần đầu bằng Google | Danh sách chọn | Có | Chỉ liên kết với người dùng đã tồn tại (không tạo mới). |
| 6 | Đồng bộ thuộc tính | Danh sách chọn | Có | Không ghi đè dữ liệu HRM. |
| 7 | MFA sau khi đăng nhập Google | Danh sách chọn | Có | Áp dụng chính sách MFA của MRC. |
| 8 | Bảng ánh xạ thuộc tính | Bảng | — | email là khoá đối chiếu; email_verified phải true; hd phải miraclegroup.vn; sub lưu thành federated_id; họ tên không ánh xạ; picture lấy làm ảnh khi người dùng chưa có. |
| 9 | Kết quả kiểm tra | Danh sách | — | Discovery/JWKS, đăng nhập thử tài khoản hợp lệ và tài khoản Gmail cá nhân bị từ chối. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Kiểm tra kết nối | Đọc tài liệu discovery, kiểm tra JWKS, cho phép đăng nhập thử một tài khoản; hiển thị kết quả. |
| Lưu cấu hình | Kiểm tra bắt buộc có hd; lưu và áp dụng ngay cho trang đăng nhập; ghi nhật ký. |
| Chọn Microsoft 365 | Mở cấu hình tương tự với tenant ID và kiểm tra claim tid của MRC. |
| + Thêm nhà cung cấp | Mở form OIDC/SAML; cần người duyệt thứ hai. |

**Quy tắc**

- Chỉ chấp nhận tài khoản Google có hd = miraclegroup.vn và email đã xác minh; tài khoản Gmail cá nhân bị từ chối.
- Không tự tạo người dùng từ IdP ngoài; email Google phải trùng người dùng IAM đang hoạt động.
- Dữ liệu từ IdP không ghi đè họ tên, phòng ban của HRM; đăng nhập qua IdP vẫn phải qua MFA của MRC (passkey với Kế toán/Quản trị).

<a id="sso-mh-33"></a>

##### SSO-MH-33 Sự kiện đăng nhập & cảnh báo

![SSO-MH-33 Sự kiện đăng nhập & cảnh báo](giao-dien/SSO-MH-33.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F12 |
| Thuộc luồng | SSO-LU-08 |
| Người dùng | Quản trị định danh, an ninh thông tin (Lê Thu Hà) |
| Điều kiện vào | Menu IAM › Bảo mật › Sự kiện đăng nhập; hoặc từ thông báo cảnh báo (trong ứng dụng, Zalo) gửi quản trị. |
| Màn hình tiếp theo | SSO-MH-23 (khoá và buộc đăng xuất) hoặc đóng cảnh báo. |

**Mục đích.** Theo dõi sự kiện đăng nhập toàn hệ thống và cảnh báo bất thường theo quy tắc. Ảnh thể hiện cảnh báo mức Cao với Đỗ Khánh Linh: mật khẩu đúng nhưng MFA thất bại lặp lại từ Singapore khi đang có phiên hợp lệ ở Hà Nội.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Thẻ thống kê | 4 thẻ số liệu | — | Đăng nhập thành công, thất bại (gồm định danh không tồn tại), đang tạm khoá, cảnh báo đang mở. |
| 2 | Bộ lọc | Ô tìm, danh sách chọn, khoảng thời gian | Không | Người dùng/IP, loại sự kiện, ứng dụng, mức rủi ro, thời gian (mặc định hôm nay). |
| 3 | Bảng sự kiện | Bảng | — | Thời điểm, người dùng (định danh không tồn tại hiển thị xám), ứng dụng, loại sự kiện kèm chi tiết, IP và vị trí, kết quả, rủi ro; mới nhất trước. |
| 4 | Chi tiết cảnh báo | Khung bên | — | Mã cảnh báo, quy tắc kích hoạt, diễn biến, IP/ASN, thiết bị, đánh giá, khuyến nghị. |
| 5 | Trạng thái cảnh báo | Thẻ | — | Đang mở / Đã xử lý / Đánh dấu an toàn. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Khoá tài khoản & buộc đăng xuất… | Mở SSO-MH-23 với người dùng và mã cảnh báo điền sẵn. |
| Đánh dấu an toàn | Yêu cầu ghi chú; đóng cảnh báo, ghi nhật ký; IP và thiết bị được ghi nhận để giảm cảnh báo trùng. |
| Tạo sự cố (SYS-08) | Tạo sự cố an ninh trong hệ thống Giám sát, đính kèm các sự kiện liên quan. |
| ⇩ Xuất CSV | Xuất sự kiện theo bộ lọc; thao tác được ghi nhật ký. |
| Cấu hình quy tắc cảnh báo | Bật/tắt và đặt ngưỡng: di chuyển bất khả thi, nhiều lần sai MFA, quốc gia mới, tài khoản quản trị đăng nhập ngoài giờ. |

**Quy tắc**

- Chỉ quản trị thấy lý do thất bại chi tiết (sai mật khẩu, định danh không tồn tại); người dùng cuối luôn nhận thông báo chung.
- Sự kiện được đẩy sang Nhật ký kiểm toán (SYS-08) và tra cứu được 13 tháng; không bao giờ lưu mật khẩu hay mã OTP đã nhập.
- Cảnh báo mức Cao được gửi ngay cho quản trị qua kênh trong ứng dụng và Zalo (SYS-03); quá 30 phút chưa xử lý thì leo thang theo lịch trực an ninh.

#### 6.4.8. Nhóm bổ sung trong SRS: danh mục ứng dụng và chuyển đổi từ CRM

<a id="sso-mh-34"></a>

##### SSO-MH-34 Danh sách ứng dụng kết nối

![SSO-MH-34 Danh sách ứng dụng kết nối](giao-dien/SSO-MH-34.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F08, SSO-F13 |
| Thuộc luồng | SSO-LU-11 |
| Người dùng | Quản trị định danh (Lê Thu Hà, Phòng CNTT) |
| Điều kiện vào | Từ menu Ứng dụng › Ứng dụng kết nối của bảng quản trị IAM; yêu cầu vai trò iam.admin hoặc iam.auditor (chỉ xem). |
| Màn hình tiếp theo | SSO-MH-27 khi đăng ký mới; SSO-MH-30 khi xoay vòng bí mật. |

**Mục đích.** Màn hình danh mục mọi ứng dụng (client OIDC hoặc SAML) được phép dùng Cổng định danh, là điểm vào của luồng đăng ký ứng dụng và nơi theo dõi sức khoẻ tích hợp của từng ứng dụng. Quản trị viên thấy ngay ứng dụng nào đang ở chế độ đăng nhập song song, ứng dụng nào lỗi đăng xuất phía sau và bí mật nào sắp hết hạn.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Thẻ thống kê | Bốn thẻ số liệu | — | Số ứng dụng theo môi trường, số lượt đăng nhập SSO trong ngày theo ứng dụng, số lỗi back-channel logout 24 giờ, số bí mật client hết hạn trong 30 ngày; làm mới mỗi 60 giây. |
| 2 | Bộ lọc | Ô tìm kiếm và ba danh sách chọn | Không | Tìm theo tên hiển thị hoặc client ID; lọc theo môi trường (dev, uat, production), loại (web có máy chủ, SPA/di động, phần mềm bên thứ ba, SAML) và trạng thái. |
| 3 | Bảng ứng dụng | Bảng, phân trang 20 dòng | — | Cột: tên và client ID, loại và giao thức, môi trường, ACR tối thiểu, có back-channel logout hay không, số phiên đang mở, trạng thái (Hoạt động, Thử nghiệm, Tạm ngừng, Chờ chọn sản phẩm). |
| 4 | Bảng chi tiết bên phải | Thẻ thông tin | — | Hiển thị chủ sở hữu, redirect URI, địa chỉ back-channel kèm mã phản hồi lần kiểm tra gần nhất, mức xác thực, chế độ đăng nhập (Song song hoặc Chỉ SSO), số phiên, số thứ tự và hạn của bí mật client. |
| 5 | Cảnh báo chế độ song song | Hộp cảnh báo | — | Chỉ hiện với ứng dụng hiện hữu còn mở form đăng nhập riêng (CRM Miracle trong giai đoạn chuyển đổi); nêu ngày dự kiến tắt. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Đăng ký ứng dụng OIDC | Mở SSO-MH-27, bắt đầu trình hướng dẫn ba bước. |
| Đăng ký SAML | Mở biểu mẫu nhập metadata SAML (URL hoặc tệp XML) của phần mềm mua ngoài; kiểm tra chữ ký và chứng chỉ trước khi lưu. |
| Sửa cấu hình | Mở cấu hình client ở chế độ sửa; với production, thay đổi được lưu dưới dạng yêu cầu chờ người thứ hai phê duyệt. |
| Xoay vòng bí mật | Mở hộp thoại xoay vòng có thời gian chồng lấn như SSO-MH-30. |
| Tạm ngừng ứng dụng | Yêu cầu nhập lý do, sau đó vô hiệu hoá client: không cấp token mới, thu hồi phiên của client, ghi nhật ký quản trị. |

**Quy tắc**

- Chỉ vai trò iam.admin được tạo, sửa hoặc tạm ngừng ứng dụng; iam.auditor chỉ xem và không thấy bất kỳ bí mật nào.
- Mọi thay đổi client ở môi trường production phải được người thứ hai có vai trò iam.admin phê duyệt trước khi có hiệu lực.
- Hệ thống kiểm tra địa chỉ back-channel logout của từng ứng dụng mỗi 15 phút bằng yêu cầu thăm dò và hiển thị kết quả gần nhất.

<a id="sso-mh-35"></a>

##### SSO-MH-35 Chuyển đổi tài khoản từ CRM Miracle

![SSO-MH-35 Chuyển đổi tài khoản từ CRM Miracle](giao-dien/SSO-MH-35.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F14, SSO-F06 |
| Thuộc luồng | SSO-LU-14 |
| Người dùng | Quản trị định danh (Lê Thu Hà); Kế toán trưởng và HCNS xem báo cáo |
| Điều kiện vào | Từ menu Định danh › Chuyển đổi từ CRM; chỉ hiển thị khi ứng dụng crm-miracle đang ở chế độ Song song hoặc trong 30 ngày sau khi chuyển sang Chỉ SSO. |
| Màn hình tiếp theo | Khi đủ điều kiện và đã phê duyệt: CRM chạy chế độ Chỉ SSO; người dùng đi theo SSO-MH-01. |

**Mục đích.** Bảng điều khiển của đợt chuyển đổi đăng nhập từ form riêng của CRM Miracle sang Cổng định danh. Quản trị viên theo dõi tiến độ theo bốn đợt, xử lý tài khoản không chuyển được và quyết định thời điểm chuyển CRM sang chế độ Chỉ SSO.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Dải tiến trình đợt | Thanh bước | — | Bốn đợt: thí điểm (CNTT và Kế toán), song song toàn công ty, Chỉ SSO, dọn dẹp; mỗi đợt có ngày và trạng thái. |
| 2 | Tiến độ chuyển đổi | Bốn thanh phần trăm | — | Đã nhập vào realm; đã đăng nhập SSO lần đầu (mật khẩu đã chuyển); đã đăng ký MFA; nhóm bắt buộc passkey đã có passkey. Mẫu số là số tài khoản CRM đang hoạt động. |
| 3 | Điều kiện chuyển Chỉ SSO | Hộp thông tin | — | Tính tự động: ≥ 95% người dùng hoạt động 30 ngày đã đăng nhập SSO, 100% nhóm Kế toán và Quản trị có passkey, 0 lỗi mức chặn. |
| 4 | Ánh xạ thuộc tính | Khối mã chỉ đọc | — | Hiển thị quy tắc ánh xạ cột bảng users và org của CRM sang thuộc tính Keycloak, lấy từ cấu hình của dịch vụ iam-sync. |
| 5 | Tài khoản cần xử lý | Bảng | — | Kết quả đối chiếu: tài khoản dùng chung, tài khoản super_admin, thiếu email, trùng email, thiếu ngày hết hạn cộng tác viên; mức Chặn chuyển hoặc Cần bổ sung, kèm hướng xử lý. |
| 6 | Người chưa đăng nhập SSO | Tóm tắt theo team | — | Số người chưa đăng nhập lần nào qua Cổng định danh, nhóm theo team và đơn vị của CRM; kèm lịch nhắc tự động. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Đối chiếu lại với CRM | iam-sync đọc lại danh sách tài khoản từ API nội bộ của CRM, cập nhật bảng đối chiếu và số liệu; không ghi gì vào CRM. |
| Báo cáo đối chiếu | Xuất tệp CSV gồm từng tài khoản, trạng thái nhập, lần đăng nhập SSO đầu tiên, MFA và lỗi. |
| Gửi nhắc ngay | Gửi tin nhắn Chat Miracle và email tới những người chưa đăng nhập SSO, tối đa một lần mỗi 24 giờ cho mỗi người. |
| Chuyển CRM sang Chỉ SSO | Chỉ bật khi đủ điều kiện; hộp thoại xác nhận yêu cầu người thứ hai phê duyệt; khi có hiệu lực, cờ AUTH_MODE của CRM chuyển sang sso_only, form mật khẩu cũ trả về chuyển hướng tới Cổng định danh. |

**Quy tắc**

- Tài khoản ở mức Chặn chuyển không được nhập vào realm; tài khoản dùng chung phải tách thành tài khoản cá nhân trước khi chuyển.
- Tài khoản super_admin của CRM không được chuyển nguyên trạng; quyền quản trị được gán cho tài khoản đặc quyền riêng có tiền tố adm- của ít nhất hai người đương nhiệm.
- Trong 30 ngày sau khi chuyển Chỉ SSO, quản trị viên có thể quay lại chế độ Song song bằng một thao tác có phê duyệt, phòng khi Cổng định danh gặp sự cố kéo dài.

<a id="sso-mh-36"></a>

##### SSO-MH-36 Xác nhận tài khoản đã chuyển (đăng nhập lần đầu sau chuyển đổi)

![SSO-MH-36 Xác nhận tài khoản đã chuyển (đăng nhập lần đầu sau chuyển đổi)](giao-dien/SSO-MH-36.jpg)

| Thuộc tính | Nội dung |
|---|---|
| Chức năng | SSO-F14, SSO-F02 |
| Thuộc luồng | SSO-LU-14 |
| Người dùng | Nhân viên đang dùng CRM Miracle (ví dụ Đỗ Khánh Linh, Team 3) |
| Điều kiện vào | Từ SSO-MH-01 khi tài khoản có thuộc tính migration_state = pending và trình xác thực di chuyển (legacy authenticator) xác minh được mật khẩu với CRM. |
| Màn hình tiếp theo | SSO-MH-09 Đăng ký MFA, sau đó SSO-MH-12 và quay về CRM Miracle. |

**Mục đích.** Màn hình xuất hiện một lần sau khi người dùng đăng nhập Cổng định danh bằng mật khẩu CRM cũ và mật khẩu đó được xác minh thành công với CRM. Màn hình cho người dùng biết tài khoản đã được chuyển, kiểm tra lại thông tin lấy từ CRM và dẫn sang bước đăng ký xác thực hai lớp bắt buộc.

**Trường dữ liệu và thành phần**

| # | Trường / thành phần | Kiểu | Bắt buộc | Ràng buộc, nguồn dữ liệu |
|---|---|---|---|---|
| 1 | Chip tài khoản | Nhãn chỉ đọc | — | Ảnh đại diện chữ viết tắt và email đăng nhập. |
| 2 | Thông tin từ CRM | Danh sách khoá – giá trị chỉ đọc | — | Họ tên, mã nhân viên, đơn vị theo cây tổ chức CRM, tên đăng nhập (giữ nguyên như CRM), ghi chú quyền trong CRM giữ nguyên. |
| 3 | Email công ty để nhận liên kết khôi phục | Ô chỉ đọc kèm trạng thái | Có | Lấy từ hồ sơ CRM; nếu chưa xác minh thì gửi mã 6 số tới email và yêu cầu nhập trước khi tiếp tục; không sửa được tại đây. |
| 4 | Thông báo bước bắt buộc | Hộp cảnh báo | — | Nêu bước đăng ký MFA là bắt buộc và ngày CRM chuyển sang Chỉ SSO. |

**Hành động**

| Hành động | Xử lý của hệ thống |
|---|---|
| Tiếp tục đăng ký xác thực hai lớp | Đặt migration_state = migrated, ghi sự kiện iam.user.migrated, chuyển tới SSO-MH-09 (chọn phương thức MFA). |
| Liên hệ Phòng CNTT | Mở hướng dẫn liên hệ; không thay đổi trạng thái tài khoản. |

**Quy tắc**

- Mật khẩu cũ chỉ được gửi tới CRM qua kênh nội bộ được xác thực bằng tài khoản dịch vụ, đúng một lần; sau khi xác minh, Keycloak lưu bản băm riêng và không bao giờ hỏi lại CRM cho tài khoản đó.
- Nếu người dùng thoát giữa chừng, lần đăng nhập sau dùng mật khẩu đã lưu trong Keycloak và vẫn quay lại bước đăng ký MFA cho tới khi hoàn tất.
- Thông tin hồ sơ hiển thị ở đây là dữ liệu gốc của phân hệ Nhân sự CRM, chỉ đọc trong Cổng định danh.

---

## 7. Mô hình dữ liệu

### 7.1. Phân vùng dữ liệu

Dữ liệu của phân hệ nằm ở hai nơi. Lược đồ của Keycloak (do Keycloak tự quản, không được truy vấn hay sửa trực tiếp từ ứng dụng khác) lưu realm, người dùng, phương thức xác thực, nhóm, client và phiên bền. Lược đồ `iam` trong cùng máy chủ CSDL `keycloak-db` do iam-sync quản lý (di trú bằng Alembic) lưu dữ liệu nghiệp vụ mà Keycloak không có: nhật ký đồng bộ, lịch vô hiệu hoá, đối chiếu chuyển đổi, yêu cầu phê duyệt, sự kiện xác thực, cảnh báo và hàng đợi sự kiện gửi đi. Không ứng dụng nào ngoài Keycloak và iam-sync được kết nối vào CSDL này.

### 7.2. Thực thể logic và thuộc tính người dùng

| Thực thể | Nơi lưu | Thuộc tính chính | Ghi chú |
|---|---|---|---|
| Người dùng | Keycloak | `id` (UUID = `sub`), `username`, `email`, `email_verified`, `first_name`, `last_name`, `enabled`, `created_timestamp`; thuộc tính mở rộng ở bảng 7.2a | Trạng thái nghiệp vụ suy ra từ `enabled`, `expires_at`, `required_actions`, khoá tạm |
| Phương thức xác thực | Keycloak | loại (`password`, `otp`, `webauthn-passwordless`, `webauthn`, `recovery-codes`), nhãn, thời điểm tạo, lần dùng cuối | Chỉ lưu băm hoặc khoá công khai |
| Nhóm | Keycloak | đường dẫn `/org/...` hoặc `/func/...`, thuộc tính `org_unit_code`, `source`, `status` | Nhóm `/org` ánh xạ cơ cấu tổ chức CRM (DLC-04) |
| Client | Keycloak | `client_id`, tên, loại, redirect URI, back-channel URL, thuộc tính `owner_business`, `owner_tech`, `environment`, `min_acr` | Bí mật lưu băm |
| Phiên | Keycloak | `sid`, người dùng, IP, bắt đầu, hoạt động cuối, các client, `acr` | Bộ đệm và bảng phiên bền |
| Các bảng nghiệp vụ | `iam` | Xem 7.3 | Do iam-sync quản lý |

**Bảng 7.2a. Thuộc tính mở rộng của người dùng (Keycloak User Profile)**

| Thuộc tính | Kiểu | Bắt buộc | Ai được sửa | Nguồn | Mô tả |
|---|---|---|---|---|---|
| `employee_id` | chuỗi ≤ 20 | Có (trừ dịch vụ) | iam-sync, admin | Nhân sự CRM | Mã nhân viên, khoá liên kết duy nhất |
| `crm_user_id` | số nguyên | Không | iam-sync | CRM | Khoá bảng `users` của CRM, dùng cho chuyển đổi |
| `org_unit_code` | chuỗi | Có | iam-sync | Nhân sự CRM | Đơn vị chính |
| `job_title` | chuỗi | Không | iam-sync | Nhân sự CRM | Chức danh |
| `phone` | chuỗi | Không | iam-sync | Nhân sự CRM | Không đưa vào token; chỉ hiển thị cho chính người dùng và admin |
| `account_type` | liệt kê | Có | admin | — | `employee`, `contractor`, `privileged`, `service` |
| `expires_at` | ngày | Có với `contractor` | iam-sync, admin | Hợp đồng | Đến hạn thì vô hiệu hoá |
| `sponsor_employee_id` | chuỗi | Có với CTV thủ công | admin | — | Người bảo lãnh |
| `source` | liệt kê | Có | hệ thống | — | `crm_hr`, `manual` |
| `migration_state` | liệt kê | Có | SPI, iam-sync | — | `pending`, `migrated`, `not_applicable` |
| `locale` | liệt kê | Không | người dùng | — | `vi`, `en`, `km` |

### 7.3. Lược đồ `iam` (iam-sync)

**`iam.sync_event`** – mỗi thay đổi nhận từ nguồn nhân sự.

| Cột | Kiểu | Ràng buộc | Mô tả |
|---|---|---|---|
| `id` | bigserial | PK | |
| `source` | text | not null | `crm_hr`, `scim`, `manual` |
| `external_event_id` | text | unique theo source | Chống xử lý trùng webhook |
| `op` | text | not null | `create`, `update`, `reactivate`, `resignation`, `org_change`, `reconcile` |
| `employee_id` | text | | |
| `payload` | jsonb | not null | Bản ghi đầy đủ đọc lại từ CRM (đã lọc trường không cần) |
| `status` | text | not null | `received`, `applied`, `failed`, `ignored` |
| `error` | text | | Thông điệp lỗi |
| `received_at`, `applied_at` | timestamptz | | |

**`iam.deprovision_schedule`** – lịch vô hiệu hoá.

| Cột | Kiểu | Mô tả |
|---|---|---|
| `id` | bigserial PK | |
| `user_id` | uuid not null | `sub` trong Keycloak |
| `effective_at` | timestamptz not null | Thời điểm hiệu lực |
| `reason` | text | `resignation`, `contract_end`, `admin` |
| `requested_by` | text | Người hoặc hệ thống yêu cầu |
| `status` | text | `scheduled`, `executing`, `done`, `cancelled`, `failed` |
| `result` | jsonb | Kết quả từng bước (tài khoản, phiên, IdP, sự kiện) |
| `confirmed_by`, `confirmed_at` | text, timestamptz | Quản trị viên xác nhận |

**`iam.migration_account`** – đối chiếu chuyển đổi từ CRM.

| Cột | Kiểu | Mô tả |
|---|---|---|
| `crm_user_id` | integer PK | |
| `username`, `email`, `employee_id`, `org_unit_code` | text | Ảnh chụp từ CRM tại lần đối chiếu |
| `classification` | text | `valid`, `needs_data`, `needs_merge`, `blocked` |
| `issues` | jsonb | Danh sách vấn đề và hướng xử lý |
| `wave` | smallint | Đợt chuyển (1 thí điểm, 2 toàn bộ) |
| `keycloak_user_id` | uuid | Sau khi nhập |
| `imported_at`, `first_sso_login_at`, `mfa_registered_at` | timestamptz | Mốc tiến độ |
| `last_reminder_at` | timestamptz | Chống nhắc dồn dập |

**`iam.approval_request`** – kiểm soát hai người cho thay đổi production.

| Cột | Kiểu | Mô tả |
|---|---|---|
| `id` | uuid PK | |
| `kind` | text | `client_create`, `client_update`, `policy_change`, `auth_mode_change`, `mfa_reset_privileged` |
| `target` | text | Mã đối tượng |
| `diff` | jsonb | Thay đổi đề xuất |
| `requested_by`, `requested_at` | text, timestamptz | |
| `status` | text | `pending`, `approved`, `rejected`, `expired`, `applied` |
| `decided_by`, `decided_at`, `decision_note` | | Người duyệt phải khác người yêu cầu |
| `expires_at` | timestamptz | Mặc định 72 giờ |

**`iam.auth_event`** – sự kiện xác thực và quản trị (phân vùng theo tháng).

| Cột | Kiểu | Mô tả |
|---|---|---|
| `id` | bigserial | |
| `occurred_at` | timestamptz | Khoá phân vùng |
| `kind` | text | Loại sự kiện Keycloak hoặc quản trị |
| `user_id`, `username` | uuid, text | |
| `client_id` | text | |
| `session_id` | text | |
| `ip`, `geo_country`, `geo_city` | inet, text | Tra cứu GeoIP cục bộ (MaxMind GeoLite2) |
| `user_agent`, `device_fingerprint` | text | Dấu vân thiết bị là băm của user agent và cookie thiết bị |
| `result` | text | `success`, `failure` |
| `error` | text | Mã lỗi Keycloak |
| `details` | jsonb | Đã lọc bí mật (FR-SSO-12.02) |
| `risk` | text | `none`, `low`, `medium`, `high` |

**`iam.login_alert`** – cảnh báo: `id`, `rule_code`, `user_id`, `severity`, `status` (`open`, `safe`, `actioned`), `evidence` (jsonb), `created_at`, `handled_by`, `handled_at`, `action`.

**`iam.outbox`** – sự kiện chờ gửi: `id`, `type`, `subject`, `payload` (jsonb CloudEvents), `created_at`, `attempts`, `next_attempt_at`, `delivered_at`, `last_error`. Một tiến trình nền đọc theo thứ tự, gửi webhook tới từng bên đăng ký, thử lại theo lũy thừa (1, 5, 30 phút, 2, 6 giờ), quá 5 lần thì chuyển trạng thái lỗi và báo quản trị viên.

**`iam.subscriber`** – bên nhận sự kiện: `id`, `name`, `url`, `event_types` (mảng), `hmac_secret_ref`, `enabled`.

### 7.4. Phân loại và lưu giữ dữ liệu

| Dữ liệu | Phân loại (PL theo kiến trúc dữ liệu) | Lưu giữ | Cơ sở |
|---|---|---|---|
| Hồ sơ người dùng (họ tên, email, mã NV, đơn vị) | Dữ liệu cá nhân cơ bản | Trong thời gian làm việc + 90 ngày vô hiệu + lưu trữ 5 năm (chỉ trường định danh tối thiểu) | Nghị định 13/2023, nhu cầu truy vết |
| Phương thức xác thực | Bí mật xác thực | Đến khi người dùng gỡ hoặc tài khoản lưu trữ | — |
| Sự kiện đăng nhập | Nhật ký định danh, nhạy cảm | 13 tháng tra cứu, 5 năm lưu trữ | Quyết định đã có trong thiết kế (5 năm cho định danh) |
| Nhật ký quản trị, phê duyệt | Nhật ký kiểm toán | 5 năm; với thao tác liên quan người dùng kế toán là 10 năm | Luật Kế toán, quyết định thiết kế |
| Sự kiện đồng bộ | Vận hành | 24 tháng | — |

---

## 8. Giao diện lập trình (API), token và sự kiện

### 8.1. Điểm cuối OIDC chuẩn (Keycloak)

Gốc: `https://sso.miraclegroup.vn/realms/mrc`. Discovery: `/.well-known/openid-configuration`. Các điểm cuối: `/protocol/openid-connect/auth`, `/token`, `/userinfo`, `/logout`, `/certs`, `/token/introspect`, `/revoke`; SAML: `/protocol/saml` và `/protocol/saml/descriptor`. API quản trị `/admin/realms/mrc/...` chỉ truy cập được từ mạng nội bộ docker (iam-sync) và dải IP quản trị.

### 8.2. Cấu trúc token

**Access token (ví dụ giải mã phần thân):**

```json
{
  "iss": "https://sso.miraclegroup.vn/realms/mrc",
  "sub": "7c1e2a90-4b2f-4d8e-9a51-3f0c2e6b4be1",
  "aud": ["crm-miracle"],
  "azp": "crm-miracle",
  "exp": 1792305900, "iat": 1792305600, "jti": "b0f3…",
  "sid": "2f9d…", "acr": "mrc-phr", "amr": ["pwd", "hwk"],
  "employee_id": "MRC-0142", "crm_user_id": 142,
  "org_unit_code": "ORG-KT", "groups": ["/org/khoi-van-phong/phong-ke-toan", "/func/passkey-required"],
  "preferred_username": "ngoc.tb", "locale": "vi"
}
```

ID token có thêm `name`, `email`, `email_verified`, `nonce`, `auth_time`. Logout token theo chuẩn Back-Channel Logout gồm `iss`, `aud`, `iat`, `jti`, `sid`, `events` (`http://schemas.openid.net/event/backchannel-logout`). Ứng dụng phải kiểm tra `iss`, `aud`, `exp`, chữ ký theo `kid`, và với chức năng nhạy cảm phải kiểm tra `acr`.

### 8.3. API của iam-sync

Gốc nội bộ: `https://sso.miraclegroup.vn/iam/v1` (qua Caddy, chỉ dải IP quản trị cho nhóm quản trị) và `http://iam-sync:8000/iam/v1` trong mạng docker. Xác thực bằng access token của Keycloak: người dùng quản trị (vai trò `iam.*`, ACR `mrc-phr`) hoặc tài khoản dịch vụ. Định dạng JSON, lỗi theo RFC 9457 (Problem Details), phân trang `?page=&size=` (tối đa 100).

| Phương thức, đường dẫn | Mô tả | Vai trò | Màn hình |
|---|---|---|---|
| `GET /users?q=&org=&source=&status=&mfa=` | Danh sách người dùng kèm trạng thái tổng hợp | iam.admin, iam.auditor | MH-20 |
| `POST /users` | Tạo người dùng thủ công (CTV, tài khoản `adm-`) | iam.admin | MH-21 |
| `GET /users/{id}` | Chi tiết người dùng, nhóm, phương thức, phiên, sự kiện gần nhất | iam.admin, iam.auditor | MH-22 |
| `POST /users/{id}:lock` / `:unlock` | Khoá hoặc mở khoá, kèm lý do, tuỳ chọn buộc đăng xuất và yêu cầu đặt lại | iam.admin | MH-23 |
| `POST /users/{id}/sessions:revoke` | Thu hồi phiên (tất cả hoặc theo `sid`) | iam.admin, chính người dùng | MH-19, 23 |
| `POST /users/{id}/mfa:reset` | Đặt lại MFA, kèm lý do, mã phiếu | iam.admin (+ phê duyệt nếu tài khoản đặc quyền) | MH-22 |
| `GET /users/{id}/summary` | Tóm tắt cho cổng làm việc và SYS-02 | dịch vụ | — |
| `GET /deprovisions?status=` / `POST /deprovisions/{id}:confirm` / `:execute-now` | Lịch vô hiệu hoá và xác nhận | iam.admin | MH-24, 25 |
| `GET /groups/tree` / `POST /groups/func` / `PUT /groups/func/{id}/members` | Cây tổ chức và nhóm chức năng | iam.admin | MH-26 |
| `GET /clients` / `POST /clients` / `PATCH /clients/{id}` / `POST /clients/{id}/secret:rotate` | Ứng dụng kết nối và tài khoản dịch vụ (tạo yêu cầu phê duyệt ở production) | iam.admin | MH-27–30, 34 |
| `GET /approvals?status=pending` / `POST /approvals/{id}:approve` / `:reject` | Phê duyệt hai người | iam.approver | MH-29, 31, 35 |
| `GET /policies` / `PUT /policies` | Chính sách mật khẩu, khoá, MFA | iam.admin | MH-31 |
| `GET /events?user=&ip=&kind=&client=&risk=&from=&to=` / `GET /events/export` | Sự kiện xác thực | iam.admin, iam.auditor | MH-33 |
| `GET /alerts` / `POST /alerts/{id}:resolve` | Cảnh báo và xử lý | iam.admin | MH-33 |
| `GET /migration/summary` / `GET /migration/accounts` / `POST /migration:reconcile` / `POST /migration:import?wave=` / `POST /migration:remind` | Chuyển đổi từ CRM | iam.admin | MH-35 |
| `POST /migration/auth-mode` | Đổi chế độ CRM (`parallel`, `sso_only`), tạo yêu cầu phê duyệt | iam.admin | MH-35 |
| `POST /webhooks/crm-hr` | Nhận webhook nhân sự từ CRM (HMAC) | CRM | — |
| `POST /scim/v2/Users`, `PATCH`, `GET`; `/scim/v2/Groups` | Tiếp nhận HRM chuẩn SCIM (C) | dịch vụ HRM | — |

Ví dụ yêu cầu khoá tài khoản:

```http
POST /iam/v1/users/7c1e2a90-…/:lock
Authorization: Bearer eyJ…
Content-Type: application/json

{ "reason": "Nghi lộ mật khẩu, cảnh báo AL-20261012-007", "revoke_sessions": true,
  "require_password_reset": true, "require_mfa_reenroll": true, "alert_id": "AL-20261012-007" }
```

Phản hồi `200`: `{ "status": "locked", "sessions_revoked": 4, "backchannel": {"crm-miracle": "ok", "dap-cockpit": "ok"} }`.

### 8.4. Sự kiện phát ra

Sự kiện theo CloudEvents 1.0, gửi bằng webhook HTTPS POST có đầu `X-MRC-Signature: sha256=<HMAC>` và `X-MRC-Event-Id`; bên nhận phải xử lý trùng lặp theo `id`.

| Loại (`type`) | Khi nào | Bên nhận hiện tại |
|---|---|---|
| `vn.mrc.iam.user.created` | Tạo người dùng | CRM (ghi `keycloak_sub`) |
| `vn.mrc.iam.user.updated` | Đổi thuộc tính, đơn vị | (dành cho SYS-02, SYS-05) |
| `vn.mrc.iam.user.migrated` | Người dùng chuyển đổi thành công | CRM |
| `vn.mrc.iam.user.deactivation_scheduled` | Lập lịch vô hiệu hoá | CRM (hiển thị trong hồ sơ nghỉ việc) |
| `vn.mrc.iam.user.deactivated` | Vô hiệu hoá | CRM, qua CRM tới Mattermost |
| `vn.mrc.iam.user.reactivated` | Mở lại | CRM |
| `vn.mrc.iam.group.changed` | Thay đổi nhóm | (SYS-02 sau này) |
| `vn.mrc.iam.client.created` | Tạo client | (SYS-02 sau này) |
| `vn.mrc.iam.alert.raised` | Cảnh báo đăng nhập | Kênh Mattermost bảo mật |

Ví dụ:

```json
{ "specversion": "1.0", "id": "01JB9X…", "source": "https://sso.miraclegroup.vn/iam",
  "type": "vn.mrc.iam.user.deactivated", "subject": "MRC-0076", "time": "2026-12-12T11:00:04Z",
  "datacontenttype": "application/json",
  "data": { "user_id": "a41f…", "employee_id": "MRC-0076", "crm_user_id": 76,
            "reason": "resignation", "effective_at": "2026-12-12T11:00:00Z", "sessions_revoked": 3 } }
```

---

## 9. Yêu cầu phi chức năng

| Mã | Tiêu chí | Yêu cầu | Cách đo |
|---|---|---|---|
| NFR-SSO-01 | Sẵn sàng | 99,5% theo tháng ở giai đoạn 1 (một bản chạy); bảo trì có báo trước ngoài giờ 07:00–22:00; mục tiêu 99,9% khi có bản sao thứ hai | Giám sát `/health/ready` mỗi 30 giây từ bên ngoài |
| NFR-SSO-02 | Khôi phục | RPO ≤ 24 giờ (pg_dump 02:00 + WAL nếu bật), RTO ≤ 2 giờ theo runbook; diễn tập khôi phục mỗi quý | Biên bản diễn tập |
| NFR-SSO-03 | Hiệu năng | Trang đăng nhập hiển thị dưới 1 giây (p95, mạng văn phòng); cấp token p95 dưới 300 ms; chịu 20 lượt đăng nhập/giây đỉnh (đầu ca 08:00 khoảng 180 người trong 10 phút) với CPU dưới 70% | Kiểm thử tải bằng k6 trên staging |
| NFR-SSO-04 | Tài nguyên | Keycloak tối đa 1,5 GB RAM, iam-sync 256 MB, keycloak-db 512 MB trên máy chủ hiện có | Giới hạn trong docker compose |
| NFR-SSO-05 | Mở rộng | Thêm bản sao Keycloak thứ hai chỉ bằng cấu hình (cache Infinispan phân tán, JDBC_PING), không đổi client | Thử trên staging |
| NFR-SSO-06 | Khả năng dùng | Người dùng mới hoàn tất kích hoạt (đổi mật khẩu, MFA, mã dự phòng) dưới 5 phút; tỉ lệ yêu cầu hỗ trợ trong tuần đầu song song dưới 10% số người dùng | Khảo sát và đếm phiếu hỗ trợ |
| NFR-SSO-07 | Đa ngôn ngữ | Tiếng Việt (mặc định), tiếng Anh, tiếng Khmer cho trang đăng nhập, MFA, khôi phục, kích hoạt, email | Rà soát bản dịch với nhân sự Campuchia |
| NFR-SSO-08 | Tương thích | Trình duyệt và thiết bị ở mục 2.5; trang hiển thị đúng từ 360 px | Kiểm thử trên ma trận thiết bị |
| NFR-SSO-09 | Khả năng vận hành | Mọi cấu hình realm trong kho git, triển khai qua GitHub Actions có phê duyệt; nhật ký container gom về nơi xem tập trung; cảnh báo khi Keycloak không sẵn sàng, chứng chỉ sắp hết hạn, outbox ứ đọng | Rà soát pipeline |
| NFR-SSO-10 | Khả năng bảo trì | iam-sync có độ phủ kiểm thử đơn vị ≥ 80% cho logic đồng bộ và chuyển đổi; SPI có kiểm thử tích hợp với Keycloak container (Testcontainers) | Báo cáo CI |
| NFR-SSO-11 | Nâng cấp | Nâng phiên bản nhỏ Keycloak không quá 15 phút gián đoạn; thử trên staging trước | Runbook nâng cấp |

---

## 10. An toàn thông tin và tuân thủ

### 10.1. Yêu cầu an toàn

| Mã | Yêu cầu |
|---|---|
| SEC-SSO-01 | Phần tự phát triển (theme, iam-sync, iam-console, SPI, module OIDC của CRM) đạt OWASP ASVS 4.0 mức 2; kiểm thử xâm nhập độc lập trước đợt Chỉ SSO. |
| SEC-SSO-02 | TLS 1.2 trở lên, HSTS, cookie `Secure; HttpOnly; SameSite`; trang đăng nhập có CSP chặt, `frame-ancestors 'none'` (chống clickjacking). |
| SEC-SSO-03 | Console quản trị Keycloak và iam-console chỉ truy cập từ dải IP văn phòng hoặc VPN; tài khoản quản trị bắt buộc passkey hoặc khoá FIDO2; ít nhất hai quản trị viên đương nhiệm; tài khoản quản trị khẩn cấp (break-glass) niêm phong, kiểm tra mỗi quý. |
| SEC-SSO-04 | Bí mật (khoá ký, bí mật client, mật khẩu CSDL, khoá HMAC) không nằm trong kho mã; lưu ở tệp bí mật trên máy chủ với quyền 600 hoặc docker secret; xoay vòng theo lịch ở FR-SSO-09.03 và FR-SSO-13.03. |
| SEC-SSO-05 | Giới hạn tần suất ở Caddy cho `/auth`, `/token`, `/login-actions` (ví dụ 30 yêu cầu/phút/IP cho biểu mẫu đăng nhập) bổ sung cho cơ chế khoá của Keycloak. |
| SEC-SSO-06 | API `POST /internal/auth/verify` của CRM chỉ nghe trên mạng docker nội bộ, không đi qua Caddy, xác thực bằng token tài khoản dịch vụ, ghi nhật ký mọi lời gọi (không ghi mật khẩu), gỡ sau đợt Dọn dẹp. |
| SEC-SSO-07 | Webhook giữa CRM và iam-sync ký HMAC-SHA256 có dấu thời gian, từ chối yêu cầu lệch quá 5 phút. |
| SEC-SSO-08 | Nhật ký không chứa mật khẩu, mã OTP, token, mã uỷ quyền, mã dự phòng; IP hiển thị rút gọn trên giao diện người dùng. |
| SEC-SSO-09 | Cập nhật bản vá bảo mật Keycloak trong 7 ngày với lỗ hổng mức cao, 30 ngày với mức trung bình; theo dõi bản tin bảo mật Keycloak. |
| SEC-SSO-10 | Sao lưu CSDL định danh được mã hoá trước khi đẩy ra ngoài máy chủ. |

### 10.2. Phân tích mối đe doạ chính

| Mối đe doạ | Biện pháp trong SRS |
|---|---|
| Lừa đảo lấy mật khẩu và mã OTP qua trang giả | Passkey bắt buộc cho nhóm nhạy cảm (FR-SSO-02.02); cảnh báo thiết bị mới; người dùng chỉ nhập mật khẩu tại `sso.miraclegroup.vn` |
| Dò mật khẩu, nhồi thông tin đăng nhập bị lộ | Khoá theo tài khoản và IP, giới hạn tần suất, danh sách mật khẩu bị lộ, MFA 100% |
| Đánh cắp token qua XSS ở ứng dụng | Mẫu BFF, token không ở trình duyệt; access token 5 phút |
| Lạm dụng refresh token bị đánh cắp | Xoay vòng refresh token, phát hiện dùng lại và thu hồi chuỗi phiên |
| Người nghỉ việc còn truy cập | Đồng bộ từ Nhân sự CRM, vô hiệu hoá trong 15 phút, back-channel logout, đối chiếu đêm |
| Quản trị viên lạm quyền hoặc tài khoản quản trị bị chiếm | Tài khoản `adm-` riêng, passkey, giới hạn IP, phê duyệt hai người, nhật ký quản trị |
| Lỗ hổng trong giai đoạn chuyển đổi (API xác minh mật khẩu cũ) | Chỉ mạng nội bộ, tài khoản dịch vụ, giới hạn tần suất, thời hạn tồn tại ngắn, gỡ ở đợt Dọn dẹp |
| Mất máy chủ duy nhất | Sao lưu mã hoá ra ngoài, xuất cấu hình realm dạng mã, runbook khôi phục, RTO 2 giờ |

### 10.3. Tuân thủ

Phân hệ xử lý dữ liệu cá nhân của người lao động (họ tên, email, số điện thoại, IP, thiết bị) nên phải: ghi nhận mục đích xử lý "quản lý truy cập hệ thống thông tin" trong danh mục DM-22 và thông báo cho người lao động (có thể đưa vào quy chế an toàn thông tin hoặc phụ lục hợp đồng lao động); giới hạn người xem nhật ký đăng nhập ở vai trò `iam.admin`, `iam.auditor`; cho phép người dùng xem lịch sử đăng nhập của chính mình; xoá hoặc ẩn danh dữ liệu khi hết thời hạn lưu giữ ở mục 7.4. Ban Giám đốc cần ban hành (hoặc cập nhật) quy chế an toàn thông tin có điều khoản về tài khoản, mật khẩu, MFA và trách nhiệm báo mất thiết bị trước đợt Song song.

---

## 11. Kế hoạch chuyển đổi và triển khai

### 11.1. Các đợt

Lịch dưới đây theo Phương án A của QĐ-SSO-01 (mục 14.1). Nếu MRC chọn Phương án B, Bước 0 và Sprint 0 đến 2 giữ nguyên, còn các đợt Thí điểm, Song song, Chỉ SSO và Dọn dẹp của CRM dời sang GĐ1 (quý I–II/2027), khi đã có từ hai ứng dụng mới dùng đăng nhập chung.

| Đợt | Thời gian dự kiến | Nội dung | Điều kiện chuyển đợt |
|---|---|---|---|
| Bước 0 – Xử lý rủi ro tài khoản | Ngay, trong tháng 10/2026 | Đổi mật khẩu `super_admin`, tạo quản trị viên thứ hai, thu hồi khoá SSH và API của người đã nghỉ, xoay vòng khoá tích hợp, lập danh mục tài khoản SaaS; nếu chọn Phương án B của QĐ-SSO-01 thì thêm bật TOTP trong CRM cho kế toán, quản trị (mục 14.1) | MRC kiểm soát toàn bộ tài khoản đặc quyền |
| Chuẩn bị (Sprint 0) | 19/10 – 23/10/2026 | Chốt QĐ-SSO-01, 03, 06, 08, 11; chuyển kho mã CRM về GitHub Organization; dựng staging; xin tên miền và chứng chỉ | Có quyền triển khai CRM; tên miền trỏ đúng |
| Xây dựng (Sprint 1–2) | 26/10 – 20/11/2026 | Keycloak, realm dạng mã, theme, MFA, SPI, iam-sync cốt lõi, module OIDC trong CRM ở chế độ `legacy` | Bộ kiểm thử đạt trên staging; kiểm thử chuyển đổi với bản sao ẩn danh |
| Đợt 1 – Thí điểm | 23/11 – 27/11/2026 | 14 người (CNTT, Kế toán) dùng SSO; CRM chuyển `parallel` chỉ cho nhóm thí điểm (theo danh sách) | Không lỗi chặn; phản hồi người dùng xử lý xong |
| Đợt 2 – Song song toàn công ty | 30/11 – 18/12/2026 | Nhập toàn bộ tài khoản hợp lệ; CRM `parallel` cho mọi người; truyền thông, hướng dẫn, nhắc; xử lý danh sách lỗi; kiểm thử xâm nhập | Đạt điều kiện FR-SSO-14.07 |
| Đợt 3 – Chỉ SSO | 04/01/2027 | CRM `sso_only` sau phê duyệt; theo dõi tăng cường 2 tuần | Ổn định 2 tuần, sự cố mức cao bằng 0 |
| Đợt 4 – Dọn dẹp | 18/01/2027 (hoặc 30 ngày sau đợt 3) | Tắt SPI `legacy-crm`, gỡ API xác minh, xoá cột mật khẩu CRM, khoá `super_admin` cũ; đánh giá kết thúc | Biên bản nghiệm thu |

Khoảng 18/12/2026 đến 04/01/2027 rơi vào cuối năm, khi Kế toán bận chốt sổ; vì vậy đợt Chỉ SSO được đặt sau kỳ nghỉ Tết Dương lịch và nhóm Kế toán đã ổn định từ đợt thí điểm.

### 11.2. Truyền thông và hỗ trợ người dùng

Trước đợt Song song một tuần, gửi thông báo qua Chat Miracle và email kèm video hướng dẫn 3 phút (đăng nhập lần đầu, đăng ký passkey trên điện thoại hoặc máy tính, cài ứng dụng xác thực), tài liệu một trang tiếng Việt và tiếng Khmer. Lập kênh `~ho-tro-sso` trên Chat Miracle, bố trí người trực trong giờ hành chính hai tuần đầu. Chuẩn bị 5–10 khoá FIDO2 dự phòng cho Kế toán và quản trị.

### 11.3. Phương án quay lui

Ở đợt Thí điểm và Song song, quay lui bằng cách đổi `AUTH_MODE` về `legacy` (không mất dữ liệu, mật khẩu cũ trong CRM vẫn còn). Ở đợt Chỉ SSO, trong 30 ngày có thể quay về `parallel` có phê duyệt (FR-SSO-14.08). Sau đợt Dọn dẹp, quay lui chỉ bằng khôi phục Keycloak từ sao lưu, vì vậy sao lưu và diễn tập khôi phục phải hoàn thành trước đợt 4.

---

## 12. Kiểm thử và tiêu chí nghiệm thu

### 12.1. Chiến lược kiểm thử

Kiểm thử gồm năm lớp. Kiểm thử đơn vị cho iam-sync (pytest) và SPI (JUnit). Kiểm thử tích hợp chạy Keycloak thật trong container (Testcontainers) để kiểm tra luồng đăng nhập, chuyển đổi và back-channel. Kiểm thử đầu cuối bằng Playwright cho các luồng màn hình LU-01…LU-14, chạy trên CI với realm dựng từ cấu hình dạng mã. Kiểm thử tải bằng k6 theo NFR-SSO-03. Kiểm thử bảo mật gồm quét tự động (OWASP ZAP) trên staging và kiểm thử xâm nhập độc lập trước đợt Chỉ SSO. Nghiệm thu người dùng (UAT) do đại diện CNTT, Kế toán, HCNS và một team kinh doanh thực hiện trên staging theo kịch bản dưới đây.

### 12.2. Kịch bản kiểm thử nghiệm thu

| Mã | Kịch bản | Luồng | Kết quả mong đợi |
|---|---|---|---|
| TC-SSO-01 | Kế toán công nợ mở CRM khi chưa có phiên, đăng nhập bằng mật khẩu và passkey | LU-01 | Vào được CRM; token có `acr = mrc-phr`; sự kiện LOGIN ghi nhận |
| TC-SSO-02 | Nhân viên Team 3 đăng nhập bằng TOTP, chọn phương thức khác | LU-02 | Chỉ thấy phương thức đạt mức; vào được |
| TC-SSO-03 | Nhập sai mật khẩu 5 lần | LU-03 | Thông báo chung; hiện số lần còn lại từ lần thứ 3; khoá 15 phút; email cảnh báo |
| TC-SSO-04 | Đã đăng nhập CRM, mở ứng dụng thứ hai | — | Không phải đăng nhập lại |
| TC-SSO-05 | Kế toán thử dùng TOTP hoặc OTP email | LU-01 | Không có lựa chọn; không vào được nếu không có passkey |
| TC-SSO-06 | Quên mật khẩu với tài khoản tồn tại và không tồn tại | LU-04 | Cùng thông báo, cùng thời gian; liên kết 15 phút, dùng một lần; phiên cũ bị thu hồi |
| TC-SSO-07 | Nhân viên mới do HCNS lập trong CRM kích hoạt tài khoản | LU-05 | Tài khoản xuất hiện trong 5 phút; hoàn tất 5 bước; vào CRM |
| TC-SSO-08 | Người dùng thu hồi một phiên trên điện thoại từ cổng tài khoản | LU-06 | Phiên điện thoại bị đăng xuất khỏi CRM |
| TC-SSO-09 | Đăng xuất ở CRM | LU-06 | Mọi ứng dụng khác nhận back-channel; trang "đã đăng xuất khỏi mọi ứng dụng" |
| TC-SSO-10 | Quản trị viên tạo cộng tác viên thủ công không có người bảo lãnh | LU-07 | Bị chặn; có người bảo lãnh và hạn ≤ 180 ngày thì tạo được |
| TC-SSO-11 | Cảnh báo di chuyển bất khả thi, quản trị viên khoá và buộc đăng xuất | LU-08 | Cảnh báo sinh trong 2 phút; thao tác thành công; email cho người dùng |
| TC-SSO-12 | Người dùng bấm "Không phải tôi" trên trang thiết bị mới | LU-08 | Mọi phiên bị thu hồi; lần sau bắt đặt lại mật khẩu |
| TC-SSO-13 | Chuyển đơn vị trong CRM | — | Nhóm đổi trong 5 phút; `iam.user.updated` gửi đi |
| TC-SSO-14 | Nghỉ việc theo lịch 18:00 | LU-09 | Lịch hiện ở MH-24; đúng 18:00 vô hiệu hoá; kết quả từng bước ở MH-25 |
| TC-SSO-15 | Nghỉ việc "chấm dứt ngay" khi người đó đang mở CRM và Chat | LU-09 | Trong 15 phút mất quyền CRM và Chat |
| TC-SSO-16 | Đăng ký client UAT với redirect URI có ký tự đại diện | LU-11 | Bị từ chối; sửa xong tạo được; bí mật hiện một lần |
| TC-SSO-17 | Sửa client production | LU-11 | Tạo yêu cầu phê duyệt; người tạo không tự duyệt được |
| TC-SSO-18 | Xoay vòng bí mật có chồng lấn 24 giờ | LU-12 | Cả hai bí mật dùng được trong 24 giờ; sau đó bí mật cũ bị từ chối |
| TC-SSO-19 | Đổi chính sách khoá tài khoản | LU-13 | Cần phê duyệt; có hiệu lực sau duyệt; ghi nhật ký |
| TC-SSO-20 | Người dùng CRM đăng nhập lần đầu bằng mật khẩu CRM | LU-14 | Chuyển thành công; MH-36; bắt đăng ký MFA; lần sau không gọi CRM |
| TC-SSO-21 | Mật khẩu CRM cũ 8 ký tự | LU-14 | Vào được lần đầu nhưng bắt đặt mật khẩu mới ≥ 12 ký tự |
| TC-SSO-22 | Tài khoản dùng chung `ketoan.chung` | LU-14 | Không được nhập; nằm trong danh sách chặn |
| TC-SSO-23 | Chuyển CRM sang Chỉ SSO khi chưa đủ điều kiện | LU-14 | Nút bị khoá; đủ điều kiện thì cần phê duyệt |
| TC-SSO-24 | Truy cập duyệt chi trong CRM với phiên chỉ TOTP | INT-01 | Bắt xác thực tăng cường bằng passkey |
| TC-SSO-25 | Kiểm thử tải 20 đăng nhập/giây trong 10 phút | NFR-03 | p95 cấp token < 300 ms, không lỗi |
| TC-SSO-26 | Khôi phục Keycloak từ sao lưu trên máy mới | NFR-02 | Hoàn tất dưới 2 giờ; người dùng đăng nhập được |
| TC-SSO-27 | Trang đăng nhập tiếng Khmer trên điện thoại 360 px | NFR-07, 08 | Hiển thị đúng, không tràn chữ |

### 12.3. Tiêu chí nghiệm thu phân hệ

Phân hệ được nghiệm thu khi: (1) 100% yêu cầu mức M đạt và có bằng chứng kiểm thử; (2) 27 kịch bản TC-SSO đạt trên staging và các kịch bản TC-SSO-01, 04, 09, 15, 20, 24 đạt lại trên production; (3) không còn lỗi mức nghiêm trọng hoặc cao, lỗi trung bình có kế hoạch xử lý; (4) báo cáo kiểm thử xâm nhập không còn phát hiện mức cao; (5) runbook vận hành, khôi phục, xoay khoá, xử lý cảnh báo được bàn giao và Phòng CNTT đã tự thực hiện ít nhất một lần; (6) đạt chỉ tiêu: 100% tài khoản có MFA, 100% nhóm nhạy cảm có passkey, 0 tài khoản mồ côi trong báo cáo đối chiếu.

---

## 13. Ma trận truy vết

| Chức năng | Yêu cầu chi tiết | Màn hình | Luồng | Kịch bản kiểm thử | Nhóm task |
|---|---|---|---|---|---|
| SSO-F01 | FR-SSO-01.01–01.11 | MH-01, 02, 03, 07, 17 | LU-01, 02, 03 | TC-01, 03, 04 | E02, E03 |
| SSO-F02 | FR-SSO-02.01–02.11 | MH-04, 05, 06, 09–12 | LU-01, 02, 05 | TC-01, 02, 05 | E02, E03, E04 |
| SSO-F03 | FR-SSO-03.01–03.05 | MH-01, 32 | LU-13 | (thêm khi bật) | E02 |
| SSO-F04 | FR-SSO-04.01–04.07 | MH-13–16 | LU-04 | TC-06 | E03, E06 |
| SSO-F05 | FR-SSO-05.01–05.07 | MH-17, 19, 23 | LU-06 | TC-08, 09 | E02, E07 |
| SSO-F06 | FR-SSO-06.01–06.13 | MH-20–25 | LU-05, 07, 09 | TC-07, 10, 14, 15 | E05, E08 |
| SSO-F07 | FR-SSO-07.01–07.06 | MH-26 | LU-10 | TC-13 | E05, E08 |
| SSO-F08 | FR-SSO-08.01–08.08 | MH-27–29, 34 | LU-11 | TC-16, 17 | E08 |
| SSO-F09 | FR-SSO-09.01–09.06 | MH-30 | LU-12 | TC-18 | E02, E08 |
| SSO-F10 | FR-SSO-10.01–10.05 | MH-31 | LU-13 | TC-03, 19 | E02, E08 |
| SSO-F11 | FR-SSO-11.01–11.06 | MH-18, 19 | LU-06 | TC-08 | E03 |
| SSO-F12 | FR-SSO-12.01–12.07 | MH-07, 33 | LU-08 | TC-11, 12 | E04, E05, E08 |
| SSO-F13 | FR-SSO-13.01–13.06 | MH-28, 29 | LU-11 | TC-01, 24 | E02 |
| SSO-F14 | FR-SSO-14.01–14.09 | MH-35, 36 | LU-14 | TC-20–23 | E04, E05, E07, E10 |
| INT-SSO-01 | INT-SSO-01.01–01.12 | — | — | TC-09, 15, 24 | E07 |
| INT-SSO-02 | Mục 5.2 | — | — | TC-15 | E07 |

---

## 14. Vấn đề mở và quyết định cần chốt

Mã quyết định trong SRS dùng chung hệ mã QĐ-SSO-xx với tài liệu thiết kế SYS-01 bản tách (`MRC_SYS-01_SSO_Thuyet-minh-dac-ta-chuc-nang`, 13/10/2026): QĐ-SSO-01 đến 06 giữ đúng nội dung của tài liệu đó, QĐ-SSO-07 đến 12 là quyết định bổ sung phát sinh khi chi tiết hoá SRS.

| Mã | Câu hỏi cần MRC chốt | Đề xuất | Ảnh hưởng nếu chậm |
|---|---|---|---|
| QĐ-SSO-01 | Thời điểm đưa Keycloak vào vận hành so với việc tăng cường xác thực ngay trong CRM | Hai phương án ở mục 14.1. SRS khuyến nghị **Phương án A**: làm Bước 0 ngay, đưa Keycloak vào vận hành với CRM Miracle là ứng dụng đầu tiên (Chỉ SSO 04/01/2027). Tài liệu thiết kế SYS-01 đề xuất **Phương án B**: Bước 0 có bật MFA trong CRM, Keycloak chỉ vận hành khi có từ hai ứng dụng mới, sau đó mới chuyển CRM (GĐ1) | Quyết định toàn bộ lịch ở mục 11 và tệp danh sách task; cần chốt trước Sprint 1 |
| QĐ-SSO-02 | Nguồn sự thật về nhân sự cho vòng đời tài khoản | Dùng phân hệ Nhân sự của CRM Miracle qua bộ chuyển đổi trong iam-sync (mục 5.3); khi MRC có HRM thì chuyển sang SCIM | Không chặn; SRS đã thiết kế theo CRM |
| QĐ-SSO-03 | Tên miền đăng nhập và định dạng tên đăng nhập | `sso.miraclegroup.vn`; giữ nguyên tên đăng nhập hiện có của CRM để người dùng không phải học lại, tài khoản mới theo mẫu `ten.hodem`; email `@miraclegroup.vn` | Chặn Sprint 1 (passkey gắn với tên miền, đổi sau phải đăng ký lại toàn bộ passkey) |
| QĐ-SSO-04 | Ngôn ngữ trang đăng nhập | Tiếng Việt, tiếng Anh và tiếng Khmer (CRM đã có giao diện Khmer cho nhân sự Campuchia) | Không chặn; ảnh hưởng T-129 |
| QĐ-SSO-05 | Chính sách tài khoản cho cộng tác viên, thời vụ và khối OUTSOURCE | Thời hạn tối đa 180 ngày, có người bảo lãnh, MFA tối thiểu TOTP; nhân sự OUTSOURCE làm kế toán vẫn bắt buộc passkey | Cần trước đợt Song song |
| QĐ-SSO-06 | Danh sách nhóm bắt buộc passkey và ngân sách khoá bảo mật phần cứng | Kế toán, thủ quỹ, `chi_nguoi_duyet`, `hr_admin`, Ban Giám đốc, IT leader và quản trị; mua 10 khoá FIDO2 dự phòng (khoảng 8–12 triệu đồng) | Cần trước đợt Thí điểm |
| QĐ-SSO-07 | MRC dùng Google Workspace, Microsoft 365, Zoho hay chỉ SMTP tự dựng cho email? | Nếu có Google hoặc Microsoft thì bật SSO-F03 ở đợt Song song; nếu không thì bỏ F03 khỏi phạm vi | Không chặn; ảnh hưởng phạm vi F03 |
| QĐ-SSO-08 | Chạy Keycloak trên máy chủ hiện có hay thuê máy chủ riêng (2 vCPU, 4 GB RAM)? | Máy chủ riêng nhỏ cùng trung tâm dữ liệu để tách rủi ro với CRM (chi phí ước 300–600 nghìn đồng/tháng) | Chặn Sprint 0 |
| QĐ-SSO-09 | Mattermost đang dùng bản nào, có giấy phép Professional không? | Giai đoạn 1 giữ chuỗi tin cậy qua CRM; giai đoạn 2 quyết định OIDC gốc hay cấu hình kiểu GitLab | Không chặn đợt đầu |
| QĐ-SSO-10 | Bảng quản trị: tự xây `iam-console` theo thiết kế (MH-20…35) hay dùng Admin Console gốc của Keycloak cộng màn hình riêng cho chuyển đổi và vòng đời? | Phương án lai: dùng Admin Console gốc cho F08, F09, F10, F03 ở đợt đầu; tự xây MH-20, 22–26, 33, 35 vì gắn nghiệp vụ MRC; giảm khoảng 15–20 ngày công | Ảnh hưởng ước lượng và tiến độ |
| QĐ-SSO-11 | Ai là hai quản trị viên định danh đương nhiệm và người phê duyệt thứ hai? | Leader IT mới và một thành viên IT; người duyệt là Kế toán trưởng hoặc Giám đốc vận hành | Chặn kiểm soát hai người |
| QĐ-SSO-12 | Thời điểm đợt Chỉ SSO có phù hợp lịch chốt sổ cuối năm? | 04/01/2027 (Phương án A) | Có thể lùi, ảnh hưởng đợt Dọn dẹp |

### 14.1. Hai phương án cho QĐ-SSO-01

**Phần chung của cả hai phương án là Bước 0**, làm ngay trong tháng 10/2026 và không phụ thuộc Keycloak: đổi mật khẩu `super_admin` của CRM và tạo quản trị viên thứ hai; thu hồi khoá SSH và khoá API của người đã nghỉ, xoay vòng khoá Pancake, Meta, OpenRouter, SMTP, Google service account; lập danh mục tài khoản SaaS và người đứng tên; chuyển kho mã về GitHub Organization của công ty. Các việc này nằm ở nhóm E00 của tệp danh sách task.

**Phương án A – Keycloak đi trước, CRM là ứng dụng đầu tiên (khuyến nghị của SRS).** Sau Bước 0, đội xây SSO theo bốn sprint và chuyển đăng nhập CRM qua bốn đợt (mục 11), Chỉ SSO ngày 04/01/2027. Không xây MFA riêng trong CRM. Lý do khuyến nghị: (1) người dùng đã chọn SSO là phân hệ đầu tiên để xây ứng dụng, và hiện CRM là ứng dụng duy nhất chứa chức năng tài chính cần passkey, nên chờ "hai ứng dụng mới" (cổng làm việc, ERP kế toán, nền tảng dữ liệu đều chưa có lịch cụ thể) sẽ đẩy passkey cho Kế toán sang quý I–II/2027; (2) MFA tự viết trong CRM chỉ có TOTP, không chống được trang giả mạo và sẽ bị bỏ đi khi chuyển sang Keycloak, tức là làm hai lần; (3) rủi ro vận hành R-01 (đội 2–3 người) được giảm bằng phương án tinh gọn của SRS: một bản Keycloak trên docker compose, cấu hình dạng mã, không Kubernetes; (4) phân hệ kế toán ưu tiên tháng 10/2026 và bảng điều hành CEO sẽ cần sẵn SSO, nên có SSO trước là có lợi cho cả hai.

**Phương án B – Tăng cường CRM trước, Keycloak khi có hai ứng dụng mới (đề xuất của tài liệu thiết kế SYS-01).** Bước 0 có thêm việc bật TOTP trong CRM cho tài khoản kế toán và quản trị (task T-006, khoảng 4 ngày công). Keycloak vẫn được dựng trong GĐ0 (E01–E05 giữ nguyên) và kết nối trước các công cụ nội bộ (Grafana, bảng quản trị Keycloak), nhưng chỉ vận hành cho người dùng khi có từ hai ứng dụng mới cần đăng nhập chung; đợt Thí điểm, Song song, Chỉ SSO của CRM (E07, T-224…T-226) dời sang GĐ1 (quý I–II/2027). Phương án này giảm tải cho đội CNTT trong quý IV/2026 nhưng làm passkey cho Kế toán đến muộn hơn và có khoảng 4 ngày công sẽ bị bỏ đi.

Nếu chọn Phương án B, mọi yêu cầu, màn hình và task trong SRS vẫn giữ nguyên; chỉ lịch ở mục 11.1 và cột Sprint của nhóm E07, E10 thay đổi. Trong mọi phương án, điều kiện kỹ thuật để bật Keycloak cho người dùng là như nhau: realm và luồng xác thực đạt kiểm thử TC-SSO-01…09, sao lưu và giám sát hoạt động, có hai quản trị viên `adm-` với passkey.

Các vấn đề mở về kỹ thuật cần xác minh khi bắt đầu Sprint 0: định dạng băm mật khẩu và cơ chế phiên hiện tại của CRM (đọc `features/auth/auth_service.py`), cách `mattermost_sso` cấp phiên chat, CRM có lưu email cho bao nhiêu tài khoản, và phiên bản Mattermost đang chạy.

---

## Phụ lục A. Cấu hình mẫu

### A.1. Đoạn docker compose (production, minh hoạ)

```yaml
services:
  keycloak:
    image: quay.io/keycloak/keycloak:26.0
    command: ["start", "--optimized"]
    environment:
      KC_DB: postgres
      KC_DB_URL: jdbc:postgresql://keycloak-db:5432/keycloak
      KC_DB_USERNAME_FILE: /run/secrets/kc_db_user
      KC_DB_PASSWORD_FILE: /run/secrets/kc_db_password
      KC_HOSTNAME: https://sso.miraclegroup.vn
      KC_PROXY_HEADERS: xforwarded
      KC_HTTP_ENABLED: "true"
      KC_HEALTH_ENABLED: "true"
      KC_METRICS_ENABLED: "true"
      JAVA_OPTS_KC_HEAP: "-Xms512m -Xmx1024m"
    volumes:
      - ./providers:/opt/keycloak/providers:ro   # theme mrc, mrc-events, legacy-crm, mrc-mfa
    networks: [iam-net, byd-net]
    deploy: { resources: { limits: { memory: 1536m } } }
    restart: unless-stopped
  keycloak-db:
    image: postgres:16-alpine
    volumes: [kcdb:/var/lib/postgresql/data]
    networks: [iam-net]
    restart: unless-stopped
  iam-sync:
    image: ghcr.io/<to-chuc-mrc>/iam-sync:1.0.0
    environment:
      DATABASE_URL_FILE: /run/secrets/iam_db_url
      KEYCLOAK_URL: http://keycloak:8080
      CRM_INTERNAL_URL: http://web:5000
    networks: [iam-net, byd-net]
    restart: unless-stopped
```

### A.2. Khối Caddy

```
sso.miraclegroup.vn {
    @admin path /admin* /iam/v1/admin* 
    handle @admin {
        @blocked not remote_ip 113.190.0.0/24 10.8.0.0/24   # IP văn phòng và VPN (điền thật)
        respond @blocked 403
        reverse_proxy keycloak:8080
    }
    handle /iam/* { reverse_proxy iam-sync:8000 }
    handle { reverse_proxy keycloak:8080 }
    header Strict-Transport-Security "max-age=31536000; includeSubDomains"
}
```

### A.3. Tích hợp trong CRM Miracle (Flask, minh hoạ)

```python
# backend/features/auth/oidc/routes.py
from mrc_oidc.flask import OIDCClient, require_acr

oidc = OIDCClient(app, issuer=cfg.OIDC_ISSUER, client_id="crm-miracle",
                  private_key_path=cfg.OIDC_KEY, scopes="openid profile email mrc.profile mrc.org")

@bp.get("/auth/oidc/login")
def login():
    return oidc.authorize_redirect(next_url=request.args.get("next", "/"))

@bp.get("/auth/oidc/callback")
def callback():
    claims = oidc.handle_callback()                      # kiểm tra state, nonce, chữ ký, aud, acr
    user = user_service.find_by_sub(claims["sub"]) or user_service.link_by_crm_id(claims)
    if not user or not user.is_active:
        abort(403)
    session_service.start(user, sid=claims["sid"], acr=claims["acr"])
    return redirect(oidc.pop_next_url())

@bp.post("/auth/oidc/backchannel-logout")
def backchannel_logout():
    token = oidc.verify_logout_token(request.form["logout_token"])
    session_service.end_by_sid(token["sid"])
    return "", 200

# Dùng cho chức năng tài chính:
@require_acr("mrc-phr", max_age=1800)
@require_permission("duyet_chi.approve", scope="org")
def approve_expense(...): ...
```

## Phụ lục B. Bảng thuật ngữ

| Thuật ngữ | Giải thích |
|---|---|
| SSO (Single Sign-On) | Đăng nhập một lần: xác thực một lần để dùng nhiều ứng dụng |
| IAM | Quản lý định danh và truy cập (Identity and Access Management) |
| OIDC (OpenID Connect) | Giao thức xác thực xây trên OAuth 2.0, trả ID token cho ứng dụng |
| SAML 2.0 | Giao thức SSO dựa trên XML, phổ biến ở phần mềm doanh nghiệp mua ngoài |
| PKCE | Cơ chế chống đánh cắp mã uỷ quyền bằng cặp `code_verifier`/`code_challenge` |
| BFF (Backend for Frontend) | Mẫu tích hợp mà phần máy chủ của ứng dụng giữ token thay cho trình duyệt |
| MFA | Xác thực đa yếu tố (thường gọi xác thực hai lớp) |
| TOTP | Mã dùng một lần theo thời gian, 6 số, sinh bởi ứng dụng xác thực |
| Passkey, FIDO2, WebAuthn | Xác thực bằng cặp khoá gắn với thiết bị và tên miền, mở bằng vân tay, khuôn mặt hoặc PIN; chống lừa đảo |
| ACR, AMR | Mức xác thực của phiên và các phương thức đã dùng, ghi trong token |
| Step-up | Xác thực tăng cường khi người dùng vào chức năng nhạy cảm |
| Back-channel logout | Thông báo đăng xuất gửi trực tiếp từ máy chủ định danh tới máy chủ ứng dụng |
| Realm | Vùng quản lý độc lập trong Keycloak (người dùng, client, chính sách riêng) |
| Client | Ứng dụng được đăng ký để dùng Cổng định danh |
| Tài khoản dịch vụ | Định danh cho hệ thống gọi hệ thống, không có người dùng |
| SPI | Giao diện mở rộng của Keycloak để thêm chức năng bằng mã Java |
| Di chuyển khi đăng nhập | Cách chuyển mật khẩu từ hệ thống cũ: xác minh với hệ thống cũ ở lần đăng nhập đầu rồi lưu sang hệ thống mới |
| HRM | Hệ thống quản lý nhân sự; trong SRS này, ở giai đoạn hiện tại là phân hệ Nhân sự của CRM Miracle |
| CRM Miracle | Hệ thống vận hành nội bộ tự phát triển của MRC tại `crm.miraclegroup.vn` |
| Chat Miracle | Hệ thống chat nội bộ Mattermost của MRC |
| CloudEvents | Chuẩn định dạng sự kiện của CNCF |
| Outbox | Bảng lưu sự kiện chờ gửi, bảo đảm sự kiện không bị mất khi gửi lỗi |
