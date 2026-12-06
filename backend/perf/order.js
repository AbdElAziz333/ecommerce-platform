import http from 'k6/http';
import { check } from 'k6';
import { Rate, Trend } from 'k6/metrics';

const errorRate = new Rate('errors');
const addToCartDuration = new Trend('add_to_cart_duration', true);
const createOrderDuration = new Trend('create_order_duration', true);
const cancelOrderDuration = new Trend('cancel_order_duration', true);
const listOrdersDuration = new Trend('list_orders_duration', true);
const getOrderDuration = new Trend('get_order_duration', true);
const cartCountDuration = new Trend('cart_count_duration', true);

const BASE_URL = __ENV.GATEWAY_URL || 'http://localhost:8081';
const TEST_USER = {
    email: 'perf-order@test.com',
    password: 'PerfTest123!',
    firstName: 'Perf',
    lastName: 'Order',
    phoneNumber: '+15551230002',
};
// Login only needs email + password
const LOGIN_BODY = { email: TEST_USER.email, password: TEST_USER.password };
// Optional: skip product discovery and use a specific variant (needs plenty of stock)
const VARIANT_ID_OVERRIDE = __ENV.VARIANT_ID ? Number(__ENV.VARIANT_ID) : null;

const JSON_HEADERS = { 'Content-Type': 'application/json' };
const ANY_NON_5XX = http.expectedStatuses({ min: 200, max: 499 });

// Checkout is write heavy (cart + stock reservation in product service), so rates are lower than reads.
const CHECKOUT_WARMUP = 5;
const CHECKOUT_PEAK = 20;
const READ_WARMUP = 20;
const READ_PEAK = 60;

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
        checkout_flow: ramp('checkoutFlow', CHECKOUT_WARMUP, CHECKOUT_PEAK),
        order_reads: ramp('orderReads', READ_WARMUP, READ_PEAK),
    },
    thresholds: {
        http_req_failed: ['rate<0.05'],
        errors: ['rate<0.05'],
        add_to_cart_duration: ['p(95)<800'],
        create_order_duration: ['p(95)<2000'],
        cancel_order_duration: ['p(95)<1500'],
        list_orders_duration: ['p(95)<800'],
        get_order_duration: ['p(95)<800'],
        cart_count_duration: ['p(95)<500'],
    },
};

// ---------------------------------------------------------------------------
// ADAPT these builders to your real DTOs. Spring Boot ignores unknown JSON
// properties by default, so sending a superset of plausible fields is safe.
// ---------------------------------------------------------------------------
function buildAddressRequest() {
    return {
        label: 'Perf Tester',
        streetLine: '1 Load Test Street',
        city: 'ALEXANDRIA',
        state: 'Kafr El Dawwar',
        postalCode: '12345',
        defaultShipping: 'true'
    };
}

function buildOrderRequest() {
    return {
        shippingAddress: {
            streetLine: "123 Nile Corniche",
            city: "CAIRO", // Replace with a valid City enum constant
            state: "Cairo",
            postalCode: "11511"
        },
        paymentMethod: "VODAFONE_CASH",
        notes: "Call me azoz"
    };
}
// ---------------------------------------------------------------------------

function cookieHeader(res) {
    return Object.entries(res.cookies)
        .filter(([, list]) => list.length > 0 && list[0].value)
        .map(([name, list]) => `${name}=${list[0].value}`)
        .join('; ');
}

function authParams(cookie) {
    return { headers: { ...JSON_HEADERS, Cookie: cookie } };
}

// Assumes ProductDto has `variants: [{ id, ... }]`
function findVariantId() {
    if (VARIANT_ID_OVERRIDE) return VARIANT_ID_OVERRIDE;

    const res = http.get(`${BASE_URL}/api/v1/products?page=0`);
    const products = res.status === 200 ? res.json('data') || [] : [];
    for (const p of products) {
        if (p.variants && p.variants.length > 0) return p.variants[0].id;
    }
    return null;
}

export function setup() {
    const signupRes = http.post(
        `${BASE_URL}/api/v1/auth/signup`,
        JSON.stringify(TEST_USER),
        { headers: JSON_HEADERS, responseCallback: ANY_NON_5XX }
    );
    console.log(`Signup status: ${signupRes.status} ${signupRes.status >= 400 ? signupRes.body : ''}`);

    const loginRes = http.post(
        `${BASE_URL}/api/v1/auth/login`,
        JSON.stringify(LOGIN_BODY),
        { headers: JSON_HEADERS }
    );
    const cookie = cookieHeader(loginRes);
    if (loginRes.status !== 200 || !cookie) {
        console.error(
            `Login failed! status=${loginRes.status} error=${loginRes.error} body=${String(loginRes.body).substring(0, 300)} | ` +
            `cookies=${JSON.stringify(Object.keys(loginRes.cookies))} headers=${JSON.stringify(Object.keys(loginRes.headers))}`
        );
        return { cookie: null };
    }

    const variantId = findVariantId();
    if (!variantId) {
        console.error('No product variant found. Seed products or pass -e VARIANT_ID=<id>');
        return { cookie: null };
    }

    const addrRes = http.post(
        `${BASE_URL}/api/v1/addresses`,
        JSON.stringify(buildAddressRequest()),
        authParams(cookie)
    );
    const addressId = addrRes.status === 201 ? addrRes.json('data.id') : null;
    if (!addressId) {
        console.error(`Failed to create address! Status: ${addrRes.status}, Body: ${addrRes.body}`);
        return { cookie: null };
    }

    // One order created up front so the read scenario has a stable id to fetch
    http.post(
        `${BASE_URL}/api/v1/cart/items`,
        JSON.stringify({ variantId, quantity: 1 }),
        authParams(cookie)
    );
    const orderRes = http.post(
        `${BASE_URL}/api/v1/orders`,
        JSON.stringify(buildOrderRequest(addressId, variantId)),
        authParams(cookie)
    );
    const orderId = orderRes.status === 201 ? orderRes.json('data.id') : null;
    if (!orderId) {
        console.error(`Failed to create seed order! Status: ${orderRes.status}, Body: ${orderRes.body}`);
        return { cookie: null };
    }

    console.log(`Setup done. variantId=${variantId}, addressId=${addressId}, seedOrderId=${orderId}`);
    return { cookie, variantId, addressId, orderId };
}

// cart -> create order -> cancel (cancel releases stock, so inventory doesn't drain during the run)
export function checkoutFlow(data) {
    if (!data.cookie) {
        console.error('Setup failed, skipping iteration');
        return;
    }
    const params = authParams(data.cookie);

    const cartStart = Date.now();
    const cartRes = http.post(
        `${BASE_URL}/api/v1/cart/items`,
        JSON.stringify({ variantId: data.variantId, quantity: 1 }),
        params
    );
    addToCartDuration.add(Date.now() - cartStart);
    const cartOk = check(cartRes, {
        'add to cart status 200': (r) => r.status === 200,
        'add to cart has data': (r) => r.json('data') !== null,
    });
    errorRate.add(!cartOk);
    if (!cartOk) return;

    const createStart = Date.now();
    const createRes = http.post(
        `${BASE_URL}/api/v1/orders`,
        JSON.stringify(buildOrderRequest(data.addressId, data.variantId)),
        params
    );
    createOrderDuration.add(Date.now() - createStart);
    const createOk = check(createRes, {
        'create order status 201': (r) => r.status === 201,
        'create order has id': (r) => !!r.json('data.id'),
    });
    errorRate.add(!createOk);
    if (!createOk) return;

    const orderId = createRes.json('data.id');

    const cancelStart = Date.now();
    const cancelRes = http.post(`${BASE_URL}/api/v1/orders/${orderId}/cancel`, null, params);
    cancelOrderDuration.add(Date.now() - cancelStart);
    const cancelOk = check(cancelRes, {
        'cancel order status 200': (r) => r.status === 200,
    });
    errorRate.add(!cancelOk);
}

export function orderReads(data) {
    if (!data.cookie) {
        console.error('Setup failed, skipping iteration');
        return;
    }
    const params = authParams(data.cookie);

    const listStart = Date.now();
    const listRes = http.get(`${BASE_URL}/api/v1/orders?page=0`, params);
    listOrdersDuration.add(Date.now() - listStart);
    const listOk = check(listRes, {
        'list orders status 200': (r) => r.status === 200,
        'list orders has data': (r) => r.json('data') !== null,
    });
    errorRate.add(!listOk);

    const getStart = Date.now();
    const getRes = http.get(`${BASE_URL}/api/v1/orders/${data.orderId}`, params);
    getOrderDuration.add(Date.now() - getStart);
    const getOk = check(getRes, {
        'get order status 200': (r) => r.status === 200,
        'get order has data': (r) => r.json('data') !== null,
    });
    errorRate.add(!getOk);

    const countStart = Date.now();
    const countRes = http.get(`${BASE_URL}/api/v1/cart/count`, params);
    cartCountDuration.add(Date.now() - countStart);
    const countOk = check(countRes, {
        'cart count status 200': (r) => r.status === 200,
    });
    errorRate.add(!countOk);
}