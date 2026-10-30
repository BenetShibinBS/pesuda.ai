FROM node:22-alpine
WORKDIR /app
COPY --chown=node:node backend/ ./
USER node
ENV HOST=0.0.0.0 PORT=8787 DEMO_MODE=false
EXPOSE 8787
CMD ["node", "src/main.mjs"]
