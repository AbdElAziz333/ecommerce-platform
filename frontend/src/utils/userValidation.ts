// Form rules for sign-up, login and the profile. Limits mirror the backend's request records.

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const PHONE_PATTERN = /^\+?[0-9]{11,13}$/

function name(label: string) {
    return {
        validate: (value: string) => value.trim() !== "" || `${label} is required`,
        maxLength: {value: 30, message: `${label} must be at most 30 characters`},
    }
}

export const userRules = {
    firstName: name("First name"),
    lastName: name("Last name"),
    email: {
        required: "Email is required",
        maxLength: {value: 255, message: "Email must be at most 255 characters"},
        pattern: {value: EMAIL_PATTERN, message: "Enter a valid email address"},
    },
    phoneNumber: {
        required: "Phone number is required",
        pattern: {value: PHONE_PATTERN, message: "Use 11-13 digits, with an optional leading +"},
    },
    // passwords are not trimmed: spaces are allowed
    newPassword: {
        required: "Password is required",
        minLength: {value: 8, message: "Password must be at least 8 characters"},
        maxLength: {value: 72, message: "Password must be at most 72 characters"},
    },
}