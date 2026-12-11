const { Eureka } = require('eureka-js-client');

function registerWithEureka(port) {
  const host = process.env.HOST || 'localhost';
  const ip = process.env.IP_ADDR || '127.0.0.1';

  const client = new Eureka({
    instance: {
      app: 'MEETING-SERVICE',
      instanceId: `meeting-service:${port}`,
      hostName: host,
      ipAddr: ip,
      statusPageUrl: `http://${host}:${port}/health`,
      healthCheckUrl: `http://${host}:${port}/health`,
      port: { $: Number(port), '@enabled': true },
      vipAddress: 'meeting-service',
      dataCenterInfo: {
        '@class': 'com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo',
        name: 'MyOwn',
      },
    },
    eureka: {
      host: process.env.EUREKA_HOST || 'localhost',
      port: Number(process.env.EUREKA_PORT) || 8761,
      servicePath: '/eureka/apps/',
    },
  });

  client.start(err => console.log(err ? `Eureka error: ${err}` : 'Registered with Eureka'));

  const shutdown = () => client.stop(() => process.exit(0));
  process.on('SIGINT', shutdown);
  process.on('SIGTERM', shutdown);
}

module.exports = registerWithEureka;