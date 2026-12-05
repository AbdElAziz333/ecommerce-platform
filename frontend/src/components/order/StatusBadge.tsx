import {formatEnum} from "../../utils/format.ts";

// works for both order statuses and payment statuses (colors live in orders.css)
export default function StatusBadge({status}: { status: string }) {
    return <span className={`badge status-${status}`}>{formatEnum(status)}</span>
}