# Thiết lập Claude Code cho Lockhead SSO

Người phụ trách thiết lập: **hieuhk**
Lần review gần nhất: 2026-12-06.
Review tiếp theo: trước 2027-06-06 (chu kỳ 3–6 tháng).

## Bắt đầu (kỹ sư mới)

1. Cài JDK 21 hoặc 25 (dự án không hỗ trợ phiên bản khác) và đặt `JAVA_HOME`.
2. Cài language server cho LSP: `brew install jdtls` và `npm install -g typescript-language-server typescript`.
3. Mở Claude trong repo, chấp nhận marketplace `lockhead-sso` và các plugin được đề xuất (`lockhead-dev`, `jdtls-lsp`, `typescript-lsp`).
   Trước khi các file này được push lên GitHub, thêm marketplace cục bộ bằng `/plugin marketplace add ./` từ gốc repo.
4. Làm việc trong module: `cd services && claude` (không mở ở gốc repo).

## 12 luật và nơi chúng được áp dụng

| # | Luật | Áp dụng ở đâu |
|---|------|---------------|
| 1 | Không tạo index/bản đồ codebase | Không có công cụ index nào được cài; dòng cấm trong `CLAUDE.md` gốc; agent `subsystem-mapper` luôn đọc code hiện tại. |
| 2 | `CLAUDE.md` gốc thật gọn | `CLAUDE.md` gốc chỉ có con trỏ và cạm bẫy; luật riêng nằm trong `services/`, `model/`, `quarkus/`, `js/`, `tests/`, `testsuite/`, `operator/`, `docs/` (mỗi thư mục một `CLAUDE.md`). |
| 3 | Mở Claude trong thư mục con | Ghi trong mục "Bắt đầu" và `CLAUDE.md` gốc; Claude tự nạp các `CLAUDE.md` của thư mục cha. |
| 4 | Test/lint theo thư mục | Lệnh scoped trong từng `CLAUDE.md` module; skill `module-check` chỉ chạy module đã đổi. |
| 5 | Chặn file tự sinh và thư mục build | `permissions.deny` trong `.claude/settings.json` (được commit): `target/`, `node_modules/`, `js/**/dist/`, output của admin-client, ví dụ HA được sinh, `pnpm-lock.yaml`, `*.class`. |
| 6 | Stop hook nhắc cập nhật `CLAUDE.md` | `lockhead-plugin/hooks/remind-claude-md.sh`: mỗi phiên một lần, khi có thay đổi chưa commit, Claude được nhắc ghi bài học vào `CLAUDE.md` gần nhất. |
| 6b | Task xong thì cập nhật tiến độ | `.claude/hooks/progress-reminder.sh`, đăng ký trong `hooks` của `.claude/settings.json` (cấp dự án, chạy cả khi chưa cài plugin): nhánh có sửa code mà chưa sửa `lockhead/wiki/progress.md` thì Claude được nhắc tick dòng của thẻ, mỗi phiên một lần. |
| 7 | Skill theo đường dẫn | `skills/kc-database-changelog` có `paths:` nên chỉ nạp khi chạm vào changelog Liquibase trong `model/jpa`. |
| 8 | Đóng gói thành plugin | Plugin `lockhead-dev` trong `.claude/lockhead-plugin/`, công bố qua `.claude-plugin/marketplace.json`, bật sẵn trong `.claude/settings.json`. |
| 9 | Bật LSP | `jdtls-lsp` và `typescript-lsp` (marketplace chính thức) bật trong `.claude/settings.json`. |
| 10 | Subagent chỉ-đọc vẽ bản đồ subsystem | Agent `subsystem-mapper` (chỉ có Read, Grep, Glob, LSP). |
| 11 | Review cấu hình 3–6 tháng | Ngày review ở đầu file này. |
| 12 | Một người chịu trách nhiệm | Tên người phụ trách ở đầu file này. |

## Khi review định kỳ

* Đọc lại mọi `CLAUDE.md`: xoá luật mà phiên bản Claude hiện tại đã tự làm đúng, sửa lệnh đã lỗi thời.
* Kiểm tra `permissions.deny` còn khớp với các thư mục build và file sinh hiện tại.
* Xem hook, skill và agent còn cần không, và tăng `version` trong `plugin.json` và `marketplace.json` khi đổi plugin.
* Cập nhật ngày review và người phụ trách ở đầu file này.

## Lưu ý

* `permissions.deny` chỉ chặn các công cụ Read/Edit của Claude, không chặn lệnh shell.
* Claude được phép đọc và sửa `.env` (theo quyết định của người phụ trách); file này bị git bỏ qua nên không bị commit.
* Skill `kc-translation-review` và `kc-update-release-notes` được gọi thủ công (`/tên-skill`) nên không gắn `paths`.
* Plugin chưa có cấu hình MCP vì dự án chưa dùng MCP server nào; khi cần, thêm `.mcp.json` vào `.claude/lockhead-plugin/`.
