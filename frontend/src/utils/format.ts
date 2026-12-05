const money = new Intl.NumberFormat("en-US", {style: "currency", currency: "USD"})

export const formatMoney = (amount: number) => money.format(amount)

export const formatDate = (iso: string) => new Date(iso).toLocaleString()

// "VODAFONE_CASH" -> "Vodafone cash"
export function formatEnum(value: string): string {
    const text = value.replace(/_/g, " ").toLowerCase()
    return text.charAt(0).toUpperCase() + text.slice(1)
}