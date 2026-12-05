import {useState} from "react";
import type {ImageDto} from "../../types/productTypes.ts";

export default function ImageGallery({images, alt}: { images: ImageDto[]; alt: string }) {
    const [selectedId, setSelectedId] = useState<number | null>(null)

    // falls back to the first image when nothing is picked or the picked one is no longer shown
    const selected = images.find((i) => i.id === selectedId) ?? images[0]

    if (!selected) return <div className="gallery-main placeholder">No image</div>

    return (
        <div className="gallery">
            <img className="gallery-main" src={selected.url} alt={alt}/>

            {images.length > 1 && (
                <div className="gallery-thumbs">
                    {images.map((image, index) => (
                        <button
                            key={image.id}
                            type="button"
                            className={image.id === selected.id ? "active" : ""}
                            aria-label={`Show image ${index + 1}`}
                            onClick={() => setSelectedId(image.id)}
                        >
                            <img src={image.url} alt=""/>
                        </button>
                    ))}
                </div>
            )}
        </div>
    )
}