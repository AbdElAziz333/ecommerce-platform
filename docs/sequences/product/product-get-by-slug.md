```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant PC as ProductController
    participant PS as ProductService
    participant PR as ProductRepository
    participant ST as ImageStorage

    Client->>PC: GET /products/{slug}
    PC->>PS: getProductBySlug(slug)
    PS->>PR: findBySlug(slug)
    PR-->>PS: Product or empty

    alt not found
        PS-->>PC: ApiException.notFound
        PC-->>Client: 404 Product not found
    else found
        loop each product image
            PS->>ST: urlFor(storageKey)
            ST-->>PS: public image URL
        end

        PS-->>PC: ProductDto
        PC-->>Client: 200 ProductDto
    end
```