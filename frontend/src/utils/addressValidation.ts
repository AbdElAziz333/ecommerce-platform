// Form rules for addresses. Limits mirror the backend's CreateAddressRequest.

export const MAX_ADDRESSES = 10

function required(name: string, max: number) {
    return {
        validate: (value: string) => value.trim() !== "" || `${name} is required`,
        maxLength: {value: max, message: `${name} must be at most ${max} characters`},
    }
}

export const addressRules = {
    label: required("Label", 50),
    streetLine: required("Street line", 150),
    state: required("State", 100),
    postalCode: required("Postal code", 20),
}