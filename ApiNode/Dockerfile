FROM node:24-alpine
ENV NODE_ENV=production
WORKDIR /app
COPY ["ApiNode/package.json", "ApiNode/package-lock.json", "./"]
RUN npm ci --omit=dev
COPY ["ApiNode/", "./"]
COPY ["ApiDotNet/wwwroot/", "./wwwroot/"]
ENV LUMINOUS_WEB_ROOT=/app/wwwroot
USER node
EXPOSE 3000
CMD ["node", "server.js"]
