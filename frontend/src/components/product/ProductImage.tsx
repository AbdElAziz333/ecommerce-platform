import type {ImageDto} from "../../types/productTypes.ts";

// a product card image, or a neutral placeholder when the product has none
export default function ProductImage({image, alt}: { image?: ImageDto; alt: string }) {
    return image
        ? <img className="thumb" src={image.url} alt={alt} loading="lazy"/>
        : <div className="thumb placeholder">No image</div>
}