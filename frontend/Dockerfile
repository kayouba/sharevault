# syntax=docker/dockerfile:1

# Étape 1 : build de production Angular. Les tests et le lint tournent dans la CI.
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npx ng build --configuration production

# Étape 2 : Nginx non root qui sert les fichiers statiques et relaie /api vers le backend.
FROM nginxinc/nginx-unprivileged:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html
EXPOSE 8080
