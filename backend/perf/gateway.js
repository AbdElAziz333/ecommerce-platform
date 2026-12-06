import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';

const errorRate = new Rate('errors');
const loginDuration = new Trend('login_duration', true);
const currentUserDuration = new Trend('current_user_duration', true);
const addressesDuration = new Trend('addresses_duration', true);
const gatewayProductsDuration = new Trend('gateway_products_duration', true);

const BASE_URL = __ENV.GATEWAY_URL || 'http://localhost:8081';
const TEST_USER = {
    email: 'perf-gateway@test.com',
    password: 'PerfTest123!',
    firstName: 'Perf',
    lastName: 'Gateway',
    phoneNumber: '+15551230001',
};

// Login only needs email + password
const LOGIN_BODY = { email: TEST_USER.email, password: TEST_USER.password };

const JSON_HEADERS = { 'Content-Type': 'application/json' };
const ANY_NON_5XX = http.expectedStatuses({ min: 200, max: 499 });

// BCrypt(12) makes login/signup CPU-heavy, so login gets a much lower rate than plain reads.
const LOGIN_WARMUP = 2;
const LOGIN_PEAK = 10;
const READ_WARMUP = 30;
const READ_PEAK = 90;

function ramp(exec, warm, peak) {
    return {
        executor: 'ramping-arrival-rate',
        exec,
        startRate: warm,
        timeUnit: '1s',
        preAllocatedVUs: warm * 2,
        maxVUs: peak * 4,
        stages: [
            { target: warm, duration: '15s' },
            { target: warm, duration: '1m' },
            { target: peak, duration: '15s' },
            { target: peak, duration: '30s' },
            { target: 0, duration: '10s' },
        ],
    };
}

export const options = {
    scenarios: {
        login: ramp('loginFlow', LOGIN_WARMUP, LOGIN_PEAK),
        authenticated_reads: ramp('authenticatedReads', READ_WARMUP, READ_PEAK),
        public_products: ramp('publicProducts', READ_WARMUP, READ_PEAK),
        security: {
            executor: 'constant-arrival-rate',
            exec: 'securityChecks',
            rate: 2,
            timeUnit: '1s',
            duration: '130s',
            preAllocatedVUs: 2,
            maxVUs: 10,
        },
    },
    thresholds: {
        http_req_failed: ['rate<0.05'],
        errors: ['rate<0.05'],
        login_duration: ['p(95)<1500'],
        current_user_duration: ['p(95)<500'],
        addresses_duration: ['p(95)<500'],
        gateway_products_duration: ['p(95)<500'],
    },
};

// Auth is cookie based: collect every cookie set by login and send them back as a Cookie header.
function cookieHeader(res) {
    return Object.entries(res.cookies)
        .filter(([, list]) => list.length > 0 && list[0].value)
        .map(([name, list]) => `${name}=${list[0].value}`)
        .join('; ');
}

export function setup() {
    const signupRes = http.post(
        `${BASE_URL}/api/v1/auth/signup`,
        JSON.stringify(TEST_USER),
        { headers: JSON_HEADERS, responseCallback: ANY_NON_5XX }
    );
    console.log(`Signup status: ${signupRes.status}`);

    const loginRes = http.post(
        `${BASE_URL}/api/v1/auth/login`,
        JSON.stringify(LOGIN_BODY),
        { headers: JSON_HEADERS }
    );

    const cookie = cookieHeader(loginRes);
    if (loginRes.status !== 200 || !cookie) {
        console.error(
            `Login failed! signupStatus=${signupRes.status} signupBody=${String(signupRes.body).substring(0, 300)} | ` +
            `loginStatus=${loginRes.status} error=${loginRes.error} loginBody=${String(loginRes.body).substring(0, 300)} | ` +
            `cookies=${JSON.stringify(Object.keys(loginRes.cookies))} headers=${JSON.stringify(Object.keys(loginRes.headers))}`
        );
        return { cookie: null };
    }

    console.log(`Login successful. Cookies: ${cookie.substring(0, 30)}...`);
    return { cookie };
}

export function loginFlow() {
    const start = Date.now();
    const res = http.post(
        `${BASE_URL}/api/v1/auth/login`,
        JSON.stringify(LOGIN_BODY),
        { headers: JSON_HEADERS }
    );
    loginDuration.add(Date.now() - start);

    const ok = check(res, {
        'login status 200': (r) => r.status === 200,
        'auth cookie set': (r) => cookieHeader(r) !== '',
        'login returns user': (r) => r.json('data') !== null,
    });
    errorRate.add(!ok);
}

export function authenticatedReads(data) {
    if (!data.cookie) {
        console.error('No auth cookie available, skipping iteration');
        return;
    }
    const params = { headers: { ...JSON_HEADERS, Cookie: data.cookie } };

    const userStart = Date.now();
    const userRes = http.get(`${BASE_URL}/api/v1/users/current`, params);
    currentUserDuration.add(Date.now() - userStart);
    const userOk = check(userRes, {
        'current user status 200': (r) => r.status === 200,
        'current user has data': (r) => r.json('data') !== null,
    });
    errorRate.add(!userOk);

    const addrStart = Date.now();
    const addrRes = http.get(`${BASE_URL}/api/v1/addresses`, params);
    addressesDuration.add(Date.now() - addrStart);
    const addrOk = check(addrRes, {
        'addresses status 200': (r) => r.status === 200,
        'addresses has data': (r) => r.json('data') !== null,
    });
    errorRate.add(!addrOk);
}

// Public route going through gateway -> discovery (lb://product)
export function publicProducts() {
    const page = Math.floor(Math.random() * 3);
    const start = Date.now();
    const res = http.get(`${BASE_URL}/api/v1/products?page=${page}`);
    gatewayProductsDuration.add(Date.now() - start);

    const ok = check(res, {
        'products status 200': (r) => r.status === 200,
        'products has data': (r) => r.json('data') !== null,
    });
    errorRate.add(!ok);
}

// Verifies the gateway rules keep holding under load. 401/403 are the EXPECTED outcome here.
export function securityChecks(data) {
    const expected = { responseCallback: http.expectedStatuses(401, 403) };

    const noAuth = http.get(`${BASE_URL}/api/v1/orders`, expected);
    const adminNoAuth = http.get(`${BASE_URL}/api/v1/admin/orders`, expected);
    const unknownRoute = http.get(`${BASE_URL}/api/v1/does-not-exist`, expected);

    let ok = check(noAuth, { 'orders without cookie -> 401': (r) => r.status === 401 })
        && check(adminNoAuth, { 'admin without cookie -> 401': (r) => r.status === 401 })
        && check(unknownRoute, { 'unmapped route denied': (r) => r.status === 401 || r.status === 403 });

    if (data.cookie) {
        const asUser = http.get(`${BASE_URL}/api/v1/admin/orders`, {
            headers: { Cookie: data.cookie },
            ...expected,
        });
        ok = check(asUser, { 'admin as normal user -> 403': (r) => r.status === 403 }) && ok;
    }

    errorRate.add(!ok);
    sleep(0.5);
}