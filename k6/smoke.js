// Smoke test de catalog-api: lectura pública del catálogo.
// Uso: k6 run -e BASE_URL=http://localhost:8080 k6/smoke.js
import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

export const options = {
  vus: 2,
  duration: '20s',
  thresholds: {
    http_req_duration: ['p(95)<500'],
    http_req_failed: ['rate<0.01'],
  },
};

export default function () {
  const res = http.get(`${BASE_URL}/api/products/`);
  check(res, {
    'status es 200': (r) => r.status === 200,
    'success es true': (r) => r.json('success') === true,
    'data es una lista': (r) => Array.isArray(r.json('data')),
  });
  sleep(1);
}
