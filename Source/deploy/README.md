# Deployment examples

Run commands from the FlowType project root. Docker/Caddy installation and DNS are external setup steps.

```text
docker build -f deploy/Dockerfile -t flowtype-api .
docker run --rm --env-file backend/.env -e HOST=0.0.0.0 -e DEMO_MODE=false -p 127.0.0.1:8787:8787 --read-only --cap-drop=ALL --security-opt=no-new-privileges flowtype-api
```

The environment file must contain a strong `AUTH_SECRET`, `OPENAI_API_KEY`, `DEMO_MODE=false` and the public HTTPS `WEB_ORIGIN`. Environment values supplied with `-e` override the private file. No secrets are copied into the image.

Run Caddy on the host with `FLOWTYPE_DOMAIN` set and `deploy/Caddyfile` loaded. Port 8787 remains bound to loopback. Configure process supervision/restarts, edge abuse controls and secret lifecycle for your environment. Do not publish this container's port on all interfaces without a secure ingress.

This configuration is a starting example and was not deployed or verified in this environment. The runtime image tag tracks Node 22 patches; pin and update an approved image digest for controlled releases.
