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

Môi trường mock (DB container + migrate + seed + backend cổng 9001) nằm ngoài
backend, trong `infra/mock/`. Xem hướng dẫn tại [`infra/mock/README.md`](../infra/mock/README.md).
