# Vaops Backend 
Dự án backend cho hệ thống Vaops.

## Yêu cầu
- Java 25+
- PostgreSQL

## Cách chạy local
```bash
./mvnw spring-boot:run
```

## Mock environment (cổng 9001)

Môi trường mock chạy backend trên cổng **9001** với Postgres riêng trong Docker,
phục vụ test/QA mà không đụng DB dev.

- **Database**: container `vaops-mock-db` (image `postgres:17-alpine`), bind
  `127.0.0.1:5433:5432`, user/password `postgres`/`postgres`, database `vaops`,
  volume `vaops-mock-db-data`.
- **Migrations**: Flyway được nhúng trong Spring Boot backend (dependency
  `spring-boot-starter-flyway`, `flyway-core`, `flyway-database-postgresql`), tự chạy lúc khởi động với
  `spring.flyway.locations=classpath:db/migration` (dev dùng datasource hiện
  tại; prod migrate bằng role `vaops_migrate` rồi serve bằng `vaops_app`).
  File migration nằm trong `backend/src/main/resources/db/migration/V*__*.sql`.
- **Mock pipeline**: pipeline tự áp dụng idempotent các file
  `backend/src/main/resources/db/migration/V*__*.sql` theo version (ghi nhận
  trong bảng `mock_migration_history`) và tắt embedded Flyway khi start backend
  (`--spring.flyway.enabled=false`) để tránh áp dụng hai lần.
- **Mock seed**: sau migrations, script áp dụng thêm `infra/database/mock/M*__*.sql`
  (chỉ chứa user/demo account cho môi trường mock, không nằm trong đường Flyway
  production).

### Cấu hình pipeline

- Luồng các bước, điều kiện `when` và `finally` được khai báo trong
  `backend/scripts/pipelines.toml`; `[settings]` chứa cấu hình dùng chung
  (port, container, đường dẫn...) và có thể override bằng biến môi trường
  chữ hoa tương ứng (ví dụ `BASE_URL`, `MOCK_PORT`).
- Các pipe đơn lẻ nằm trong `backend/scripts/pipes/`, đăng ký bằng
  `@pipe("name")`; condition đăng ký bằng `@condition("name")`, biểu thức
  `when` hỗ trợ `and`, `or`, `not` và ngoặc.
- Main script (`run_mock.py`, `stop_mock.py`, `verify_mock.py`) chỉ parse CLI
  rồi gọi runner; thêm pipe mới chỉ cần thêm module trong `pipes/` và khai báo
  trong `pipelines.toml`.

### Chạy / dừng

```bash
# Build jar (nếu cần), khởi động DB + migrate, chạy backend cổng 9001
backend/scripts/run_mock.py

# Xoá container + volume DB rồi khởi động lại từ đầu (DB sạch, seed lại)
backend/scripts/run_mock.py --reset

# Không build lại bằng Maven (dùng jar hiện có trong backend/target/)
backend/scripts/run_mock.py --no-build

# Dừng backend (giữ DB container)
backend/scripts/stop_mock.py

# Dừng backend + stop container DB (giữ dữ liệu)
backend/scripts/stop_mock.py --with-db

# Dừng backend + xoá container và volume DB
backend/scripts/stop_mock.py --purge
```

- PID backend: `backend/.run/mock-backend.pid`
- Log backend: `backend/logs/mock-backend.log`
- Backend URL: http://localhost:9001
- Swagger UI: http://localhost:9001/api-uidocs
- Health check: http://localhost:9001/actuator/health

### Kiểm tra E2E

Script yêu cầu Python 3 (chỉ dùng thư viện chuẩn), Docker và Java.

```bash
backend/scripts/verify_mock.py
# Hoặc trỏ tới instance khác:
BASE_URL=http://127.0.0.1:9001 backend/scripts/verify_mock.py
```

Script kiểm tra login/logout, profile, RBAC, dashboard, CRUD users/roles/permissions
(và tự dọn dữ liệu tạm như `qa.tester`, role/permission `QA*`).

### Tài khoản demo

| Account  | Password     | Role        |
|----------|--------------|-------------|
| admin    | Admin@123    | SUPER_ADMIN |
| manager  | Manager@123  | ADMIN       |
| operator | Operator@123 | OPERATIONS  |
| user     | User@123     | USER        |
