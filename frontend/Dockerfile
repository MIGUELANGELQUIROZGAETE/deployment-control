# --- Build ---
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

# --- Runtime: nginx sin privilegios, puerto 8080 ---
FROM nginxinc/nginx-unprivileged:alpine
# La base ya termina como uid 101; se pasa a root solo para parchear los paquetes de alpine con CVE corregidos.
USER root
RUN apk upgrade --no-cache
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html
EXPOSE 8080
# uid numérico: así Kubernetes puede verificar runAsNonRoot.
USER 101
