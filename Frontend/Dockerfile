# Site React : image Docker en deux etapes, comme les autres services.
# Etape 1 : Node construit le site. Etape 2 : nginx sert les pages et envoie les appels a la Gateway.
FROM node:22-slim AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
# Vraies donnees (pas de mode demonstration) ; tous les appels passent par le site puis la Gateway
ENV VITE_USE_MOCK=false VITE_USE_API=true VITE_MONITORING_API_URL=/
RUN npm run build

FROM nginx:1.28-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
