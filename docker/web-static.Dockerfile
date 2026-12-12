FROM node:22-alpine AS builder

RUN npm install -g pnpm@12.9.1

WORKDIR /workspace
COPY api/src/main/resources/openapi/openapi.yaml /workspace/api/src/main/resources/openapi/openapi.yaml
COPY frontend/package.json frontend/pnpm-lock.yaml /workspace/frontend/

WORKDIR /workspace/frontend
RUN pnpm install --frozen-lockfile

COPY frontend/ /workspace/frontend/
RUN pnpm run generate:api && pnpm run build

FROM nginx/nginx-unprivileged:1.30-alpine

COPY infra/web-static/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=builder /workspace/frontend/dist/ /usr/share/nginx/html/
COPY infra/web-static/security.txt /usr/share/nginx/html/.well-known/security.txt

EXPOSE 8080
