FROM node:24-bookworm-slim AS build
WORKDIR /app
COPY package.json package-lock.json ./
COPY backend/package.json backend/package.json
RUN npm ci --workspace backend --include-workspace-root=false
COPY backend backend
RUN npm --workspace backend run build

FROM node:24-bookworm-slim AS runtime
ENV NODE_ENV=production
WORKDIR /app
RUN groupadd --system haul && useradd --system --gid haul haul
COPY package.json package-lock.json ./
COPY backend/package.json backend/package.json
RUN npm ci --workspace backend --include-workspace-root=false --omit=dev && npm cache clean --force
COPY --from=build /app/backend/dist backend/dist
RUN mkdir -p /app/backend/data && chown -R haul:haul /app
USER haul
EXPOSE 3013
CMD ["node", "backend/dist/index.js"]
