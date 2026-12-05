interface Props {
    page: number // zero-based
    hasNext: boolean
    loading: boolean
    onChange: (page: number) => void
}

export default function Pager({page, hasNext, loading, onChange}: Props) {
    return (
        <div className="pager">
            <button disabled={page === 0 || loading} onClick={() => onChange(page - 1)}>Previous</button>
            <span className="muted">Page {page + 1}</span>
            <button disabled={!hasNext || loading} onClick={() => onChange(page + 1)}>Next</button>
        </div>
    )
}