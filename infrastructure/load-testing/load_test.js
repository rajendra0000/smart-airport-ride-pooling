/**
 * k6 Load Test — "Airport Rush" Scenario
 * ─────────────────────────────────────────────────
 *
 * Simulates 100 concurrent users generating ride requests at SFO airport.
 * Validates the system can sustain 100 RPS with p95 latency < 300ms.
 *
 * Run:  k6 run load_test.js
 * With output: k6 run --out influxdb=http://localhost:8086/k6 load_test.js
 */

import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';

// ─── Custom Metrics ──────────────────────────────
const errorRate = new Rate('errors');
const rideCreationDuration = new Trend('ride_creation_duration', true);
const pricingDuration = new Trend('pricing_duration', true);

// ─── Configuration ───────────────────────────────
const GATEWAY_URL = __ENV.GATEWAY_URL || 'http://localhost:8080';
const PRICING_URL = __ENV.PRICING_URL || 'http://localhost:8083';

// ─── Thresholds ──────────────────────────────────
export const options = {
    scenarios: {
        airport_rush: {
            executor: 'ramping-vus',
            startVUs: 0,
            stages: [
                { duration: '30s', target: 20 },   // Warm-up
                { duration: '1m', target: 50 },    // Ramp to 50
                { duration: '2m', target: 100 },   // Peak: 100 concurrent users
                { duration: '1m', target: 100 },   // Sustain peak
                { duration: '30s', target: 0 },    // Cool-down
            ],
            gracefulRampDown: '10s',
        },
    },
    thresholds: {
        'http_req_duration': ['p(95)<300'],         // p95 < 300ms (HARD REQUIREMENT)
        'http_req_duration': ['p(99)<500'],         // p99 < 500ms
        'errors': ['rate<0.01'],                    // Error rate < 1%
        'ride_creation_duration': ['p(95)<300'],    // Ride creation p95 < 300ms
        'pricing_duration': ['p(95)<200'],          // Pricing p95 < 200ms
    },
};

// ─── Helpers ─────────────────────────────────────

/** SFO Airport coordinates with random offset (±0.01°) */
function randomSfoCoordinate() {
    return {
        lat: 37.6213 + (Math.random() - 0.5) * 0.02,
        lon: -122.3790 + (Math.random() - 0.5) * 0.02,
    };
}

/** Random integer between min and max (inclusive) */
function randomInt(min, max) {
    return Math.floor(Math.random() * (max - min + 1)) + min;
}

/** Generate a unique idempotency key */
function idempotencyKey() {
    return `k6-${Date.now()}-${Math.random().toString(36).substr(2, 9)}`;
}

// ─── Test Scenarios ──────────────────────────────

export default function () {
    const pickup = randomSfoCoordinate();
    const dropoff = randomSfoCoordinate();
    const passengers = randomInt(1, 4);
    const luggageTcu = randomInt(50, 250);
    const serviceType = Math.random() > 0.3 ? 'STANDARD' : 'POOL';

    // ────────────────────────────────────────────
    // 1. Create a Ride Request
    // ────────────────────────────────────────────
    const ridePayload = JSON.stringify({
        riderName: `LoadTestUser_${__VU}`,
        riderPhone: `+1555${randomInt(1000000, 9999999)}`,
        pickupLat: pickup.lat,
        pickupLon: pickup.lon,
        dropoffLat: dropoff.lat,
        dropoffLon: dropoff.lon,
        passengers: passengers,
        luggageTcu: luggageTcu,
        serviceType: serviceType,
    });

    const rideHeaders = {
        'Content-Type': 'application/json',
        'X-Idempotency-Key': idempotencyKey(),
    };

    const rideRes = http.post(`${GATEWAY_URL}/v1/rides`, ridePayload, {
        headers: rideHeaders,
        tags: { name: 'CreateRide' },
    });

    rideCreationDuration.add(rideRes.timings.duration);

    const rideSuccess = check(rideRes, {
        'ride: status is 201 or 202': (r) => r.status === 201 || r.status === 202,
        'ride: has response body': (r) => r.body && r.body.length > 0,
        'ride: response time < 300ms': (r) => r.timings.duration < 300,
    });

    errorRate.add(!rideSuccess);

    // ────────────────────────────────────────────
    // 2. Calculate Pricing (direct to pricing-service)
    // ────────────────────────────────────────────
    const distanceKm = Math.sqrt(
        Math.pow((dropoff.lat - pickup.lat) * 111, 2) +
        Math.pow((dropoff.lon - pickup.lon) * 85, 2)
    );

    const pricingPayload = JSON.stringify({
        distanceKm: Math.round(distanceKm * 100) / 100,
        durationMinutes: Math.round(distanceKm * 3),  // ~20 km/h avg
        bags: randomInt(0, 5),
        serviceType: serviceType,
        pickupH3Index: 0,  // H3 lookup not needed for load test
    });

    const pricingRes = http.post(`${PRICING_URL}/v1/pricing/calculate`, pricingPayload, {
        headers: { 'Content-Type': 'application/json' },
        tags: { name: 'CalculatePricing' },
    });

    pricingDuration.add(pricingRes.timings.duration);

    check(pricingRes, {
        'pricing: status is 200': (r) => r.status === 200,
        'pricing: has totalFare': (r) => {
            try { return JSON.parse(r.body).totalFare !== undefined; }
            catch { return false; }
        },
        'pricing: response time < 200ms': (r) => r.timings.duration < 200,
    });

    // ────────────────────────────────────────────
    // 3. Driver Location Ping (simulate driver)
    // ────────────────────────────────────────────
    const driverLocation = JSON.stringify({
        driverId: `d${randomInt(1, 50)}`.padStart(36, '0'),  // Simulated UUID
        latitude: pickup.lat + (Math.random() - 0.5) * 0.01,
        longitude: pickup.lon + (Math.random() - 0.5) * 0.01,
        bearing: randomInt(0, 360),
        timestamp: new Date().toISOString(),
    });

    const locationRes = http.post(`http://localhost:8084/v1/drivers/location`, driverLocation, {
        headers: { 'Content-Type': 'application/json' },
        tags: { name: 'DriverPing' },
    });

    check(locationRes, {
        'driver ping: status is 202': (r) => r.status === 202,
    });

    // Think time: simulate user behavior (1-3 seconds between actions)
    sleep(Math.random() * 2 + 1);
}

// ─── Summary Handler ─────────────────────────────
export function handleSummary(data) {
    const p95 = data.metrics.http_req_duration.values['p(95)'];
    const p99 = data.metrics.http_req_duration.values['p(99)'];
    const errRate = data.metrics.errors ? data.metrics.errors.values.rate : 0;

    console.log('\n╔══════════════════════════════════════════════════╗');
    console.log('║     🛫 Airport Rush Load Test Results 🛬         ║');
    console.log('╠══════════════════════════════════════════════════╣');
    console.log(`║  p95 Latency:  ${p95.toFixed(2)}ms ${p95 < 300 ? '✅' : '❌'}                   ║`);
    console.log(`║  p99 Latency:  ${p99.toFixed(2)}ms ${p99 < 500 ? '✅' : '❌'}                   ║`);
    console.log(`║  Error Rate:   ${(errRate * 100).toFixed(2)}% ${errRate < 0.01 ? '✅' : '❌'}                     ║`);
    console.log('╚══════════════════════════════════════════════════╝\n');

    return {
        'stdout': textSummary(data, { indent: ' ', enableColors: true }),
    };
}

import { textSummary } from 'https://jslib.k6.io/k6-summary/0.0.1/index.js';
