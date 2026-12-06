import http from 'k6/http';
import { check } from 'k6';
import { Rate, Trend } from 'k6/metrics';

const errorRate = new Rate('errors');
const listDuration = new Trend('list_products_duration', true);
const detailDuration = new Trend('product_detail_duration', true);
const notFoundDuration = new Trend('product_not_found_duration', true);

const BASE_URL = __ENV.GATEWAY_URL || 'http://localhost:8081';

const SLUG_PAGES = 3;      // how many pages setup crawls to collect slugs
const MAX_PAGE = 2;        // pages the list requests pick from
const NOT_FOUND_RATIO = 0.05;

const WARMUP_RPS = 50;
const PEAK_RPS = 200;

export const options = {
    scenarios: {
        product_browse: {
            executor: 'ramping-arrival-rate',
            startRate: WARMUP_RPS,
            timeUnit: '1s',
            preAllocatedVUs: WARMUP_RPS,
            maxVUs: PEAK_RPS * 3,
            stages: [
                { target: WARMUP_RPS, duration: '15s' },
                { target: WARMUP_RPS, duration: '1m' },
                { target: PEAK_RPS, duration: '15s' },
                { target: PEAK_RPS, duration: '30s' },
                { target: 0, duration: '10s' },
            ],
        },
    },
    thresholds: {
        http_req_failed: ['rate<0.01'],
        errors: ['rate<0.01'],
        list_products_duration: ['p(95)<400', 'p(99)<800'],
        product_detail_duration: ['p(95)<300', 'p(99)<600'],
        product_not_found_duration: ['p(95)<300'],
    },
};

// Public endpoints only, so no login is needed. Slugs are discovered from the live catalog.
export function setup() {
    const slugs = [];
    for (let page = 0; page < SLUG_PAGES; page++) {
        const res = http.get(`${BASE_URL}/api/v1/products?page=${page}`);
        if (res.status !== 200) continue;
        for (const p of res.json('data') || []) {
            if (p.slug) slugs.push(p.slug);
        }
    }

    if (slugs.length === 0) {
        console.error('No product slugs found. Seed some products first.');
        return { slugs: [] };
    }

    console.log(`Collected ${slugs.length} product slugs`);
    return { slugs };
}

export default function (data) {
    if (data.slugs.length === 0) {
        console.error('No slugs available, skipping iteration');
        return;
    }

    // List
    const page = Math.floor(Math.random() * (MAX_PAGE + 1));
    const listStart = Date.now();
    const listRes = http.get(`${BASE_URL}/api/v1/products?page=${page}`);
    listDuration.add(Date.now() - listStart);
    const listOk = check(listRes, {
        'list products status 200': (r) => r.status === 200,
        'list products has data': (r) => r.json('data') !== null,
    });
    errorRate.add(!listOk);

    // Detail (or a deliberate miss for a small share of iterations)
    if (Math.random() < NOT_FOUND_RATIO) {
        const start = Date.now();
        const res = http.get(`${BASE_URL}/api/v1/products/perf-missing-${__VU}-${__ITER}`, {
            responseCallback: http.expectedStatuses(404),
        });
        notFoundDuration.add(Date.now() - start);
        const ok = check(res, { 'unknown slug status 404': (r) => r.status === 404 });
        errorRate.add(!ok);
        return;
    }

    const slug = data.slugs[Math.floor(Math.random() * data.slugs.length)];
    const detailStart = Date.now();
    const detailRes = http.get(`${BASE_URL}/api/v1/products/${slug}`);
    detailDuration.add(Date.now() - detailStart);
    const detailOk = check(detailRes, {
        'product detail status 200': (r) => r.status === 200,
        'product detail slug matches': (r) => r.json('data.slug') === slug,
    });
    errorRate.add(!detailOk);
}