# Lộ trình Migrate CI/CD sang Kubernetes (VAOPS)

Mục tiêu: Tách sạch `backend-cicd.yml` và `frontend-cicd.yml` thành **CI thuần** (test/verify → build & push image), tạm cô lập `infra-cicd.yml` và chuẩn bị nền tảng để chuyển 100% sang Kubernetes (K8s).

---

## Giai đoạn 1: Chuyển sang CI thuần (Làm ngay)

- [x] **Cắt bỏ job `deploy` trong `backend-cicd.yml` và `frontend-cicd.yml`**
  - Chỉ giữ `test`/`verify` và `docker-build-push`.
  - Đổi tên workflow cho đúng bản chất (`VAOPS Spring Boot Backend CI` / `VAOPS Angular Frontend CI`).
  - Giữ cơ chế tag `${{ github.sha }}` (immutable tag — bắt buộc ưu tiên khi deploy K8s sau này).
- [x] **Xóa hoàn toàn `infra-cicd.yml`** (không duy trì VPS nữa — rút gọn so với kế hoạch ban đầu)
- [x] **Cập nhật tài liệu (`README.md`, `ENV.md`)**
  - Bỏ mô tả step `deploy` cho BE/FE.
  - Sao lưu toàn bộ biến môi trường quan trọng (`DB_*`, `POSTGRES_*`, `BE_CORS_ALLOWED_ORIGINS`, `VAOPS_AUTH_JWT_*`) ra nơi lưu trữ bí mật an toàn.
- [ ] **Verify pipeline**
  - Push thay đổi lên `master` (hoặc chạy tay).
  - Xác nhận GitHub Actions chạy xanh đúng 2 job/workflow.
  - Kiểm tra Docker Hub đã có image với tag `<commit_sha>` mới nhất.

---

## Giai đoạn 2: Chuẩn bị K8s Manifests & CD

- [ ] **Tạo thư mục `k8s/` (Manifests, Kustomize hoặc Helm chart)**
  - **Backend:**
    - `Deployment` + `Service` (port `8080`).
    - Khai báo `livenessProbe` và `readinessProbe` trỏ vào `/hello` (vì K8s bỏ qua `HEALTHCHECK` trong Dockerfile).
  - **Frontend:**
    - `Deployment` + `Service` (port `4200`, chạy non-root với `nginx-unprivileged`).
    - Mount `ConfigMap` đè vào `config.override.json` để đổi `apiUrl` theo môi trường mà không cần build lại image.
- [ ] **Nạp Secrets & ConfigMaps vào K8s**
  - Chuyển các biến từ `ENV.md` sang K8s `Secret` (hoặc External Secrets Operator / Sealed Secrets).
  - Đảm bảo `VAOPS_AUTH_JWT_ACCESS_SECRET` và `VAOPS_AUTH_JWT_REFRESH_SECRET` tồn tại và khác nhau.
- [ ] **Thiết lập luồng CD cho K8s**
  - *Khuyến nghị:* GitOps với **Argo CD** / **Flux CD** tự động sync khi tag image trong repo đổi.
  - *Hoặc đơn giản hơn:* Một workflow GitHub Actions riêng dùng `kubectl`/`helm` để cập nhật image theo tag `${{ github.sha }}`.

---

## Giai đoạn 3: Cutover & Dọn legacy

- [ ] **Chuyển traffic & verify production trên K8s**
  - Trỏ DNS sang K8s Ingress / Gateway.
  - Kiểm tra kết nối API, Frontend, CORS, Auth (JWT) và Database.
- [ ] **Xóa hạ tầng CI/CD cũ**
  - ~~Xóa hẳn `.github/workflows/infra-cicd.yml`.~~ (đã xóa sớm ở Giai đoạn 1)
  - Xóa thư mục Docker Compose cũ trên VPS (khi không còn cần rollback về VPS).
- [ ] **Dọn dẹp GitHub Repository Secrets**
  - **Giữ lại:** `DOCKER_USERNAME`, `DOCKER_PASSWORD`.
  - **Gỡ bỏ:** `TAILSCALE_CLIENT_ID`, `TAILSCALE_SECRET`, `VPS_IP`, `VPS_USERNAME`, `SSH_PRIVATE_KEY` (và các secret `DB_*`, `VAOPS_AUTH_JWT_*` trên GitHub nếu đã quản lý tập trung bên trong K8s).

---

## Ghi chú nhanh cho các bước tiếp theo
- Không dùng tag `:latest` trong K8s manifest để tránh lỗi không kéo image mới và khó rollback.
- Giữ nguyên cấu trúc multi-stage và GitHub Actions cache (`type=gha`) trong Dockerfile hiện tại — đã tối ưu sẵn cho CI.