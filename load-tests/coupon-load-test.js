import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL;
if (!BASE_URL) {
  throw new Error('BASE_URL env var is required. Example: BASE_URL=https://coupon-service-xxx.a.run.app k6 run load-tests/coupon-load-test.js');
}

// Custom counters for the 100-VU race condition test
const raceSuccess200 = new Counter('race_success_200');
const raceConflict409 = new Counter('race_conflict_409');
const raceExhausted400 = new Counter('race_exhausted_400');
const raceUnexpected = new Counter('race_unexpected');

export const options = {
  scenarios: {
    // Scenario 1: 100 concurrent VUs redeeming the exact same 1-use coupon
    race_condition_100_vus: {
      executor: 'per-vu-iterations',
      vus: 100,
      iterations: 1,
      exec: 'raceRedeem',
      maxDuration: '30s',
    },
    // Scenario 2: Sustained create + redeem load to measure Cloud Run p95/p99 latency
    sustained_latency: {
      executor: 'ramping-vus',
      startTime: '12s',
      startVUs: 0,
      stages: [
        { duration: '10s', target: 20 },
        { duration: '20s', target: 20 },
        { duration: '5s', target: 0 },
      ],
      exec: 'createAndRedeem',
    },
  },
  thresholds: {
    // Proves 0% double-redemptions under 100-thread concurrency
    race_success_200: ['count==1'],
    race_unexpected: ['count==0'],
    // Latency targets for sustained Cloud Run traffic
    'http_req_duration{scenario:sustained_latency}': ['p(95)<500', 'p(99)<1000'],
    'http_req_failed{scenario:sustained_latency}': ['rate<0.01'],
  },
};

function futureDateISO(daysAhead = 30) {
  const d = new Date();
  d.setDate(d.getDate() + daysAhead);
  return d.toISOString().split('T')[0];
}

// Runs once before VUs start: creates a single-use coupon for the race test
export function setup() {
  const payload = JSON.stringify({
    serviceType: 'k6 Concurrency Test',
    discountAmount: '100% OFF',
    expirationDate: futureDateISO(30),
    recipientName: 'Load Tester',
    recipientEmail: 'loadtest@example.com',
    usesAllowed: 1,
  });

  const res = http.post(`${BASE_URL}/api/v1/coupons`, payload, {
    headers: { 'Content-Type': 'application/json' },
  });

  if (res.status !== 201) {
    throw new Error(`Setup failed to create coupon: HTTP ${res.status} - ${res.body}`);
  }

  const body = res.json();
  return {
    id: body.id,
    signature: body.signature,
  };
}

// Scenario 1: All 100 VUs hit the same coupon simultaneously with unique Idempotency-Keys
export function raceRedeem(data) {
  const url = `${BASE_URL}/api/v1/coupons/${encodeURIComponent(data.id)}/redeem?sig=${encodeURIComponent(data.signature)}`;
  const res = http.post(url, null, {
    headers: {
      'Idempotency-Key': `race-vu-${__VU}-${Date.now()}`,
      'X-Staff-Id': `staff-${__VU}`,
    },
  });

  if (res.status === 200) {
    raceSuccess200.add(1);
  } else if (res.status === 409) {
    raceConflict409.add(1);
  } else if (res.status === 400) {
    raceExhausted400.add(1);
  } else {
    raceUnexpected.add(1);
  }

  check(res, {
    'valid concurrency outcome (200, 409, or 400)': (r) =>
      r.status === 200 || r.status === 409 || r.status === 400,
  });
}

// Scenario 2: Realistic create + redeem flow for p95/p99 latency benchmarking
export function createAndRedeem() {
  const createPayload = JSON.stringify({
    serviceType: 'Pilates Class',
    discountAmount: '20% OFF',
    expirationDate: futureDateISO(30),
    usesAllowed: 1,
  });

  const createRes = http.post(`${BASE_URL}/api/v1/coupons`, createPayload, {
    headers: { 'Content-Type': 'application/json' },
  });

  const created = check(createRes, {
    'create returned 201': (r) => r.status === 201,
  });

  if (created) {
    const { id, signature } = createRes.json();
    const redeemUrl = `${BASE_URL}/api/v1/coupons/${encodeURIComponent(id)}/redeem?sig=${encodeURIComponent(signature)}`;
    const redeemRes = http.post(redeemUrl, null, {
      headers: {
        'Idempotency-Key': `bench-${__VU}-${__ITER}-${Date.now()}`,
        'X-Staff-Id': 'bench-runner',
      },
    });

    check(redeemRes, {
      'redeem returned 200': (r) => r.status === 200,
    });
  }

  sleep(0.2);
}
