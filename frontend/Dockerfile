# syntax=docker/dockerfile:1

FROM node:24-alpine AS deps

WORKDIR /app

RUN corepack enable && corepack prepare pnpm@11.1.3 --activate

COPY package.json pnpm-lock.yaml pnpm-workspace.yaml* .npmrc* ./

RUN --mount=type=cache,id=pnpm,target=/root/.local/share/pnpm/store \
    pnpm install --frozen-lockfile

COPY . .

FROM deps AS build
RUN pnpm run build

FROM nginxinc/nginx-unprivileged:1.27-alpine AS production

COPY nginx/nginx.conf /etc/nginx/conf.d/default.conf
COPY nginx/security_headers.conf /etc/nginx/snippets/security_headers.conf
COPY --from=build --chown=nginx:nginx /app/dist/frontend/browser /usr/share/nginx/html

EXPOSE 4200

CMD ["nginx", "-g", "daemon off;"]
