import { configFromEnv, createApp } from './server.mjs';
const config = configFromEnv();
const server = createApp(config);
server.listen(config.port, config.host, () => console.log(`FlowType ${config.demo ? 'DEMO (fixed sample)' : 'LIVE'} at ${config.origin}`));
for (const signal of ['SIGINT', 'SIGTERM']) process.on(signal, () => server.close(() => process.exit(0)));
