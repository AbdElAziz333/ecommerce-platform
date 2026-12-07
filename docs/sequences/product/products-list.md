```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant PC as ProductController
    participant PS as ProductService
    participant PR as ProductRepository
    participant ST as ImageStorage

    Client->>PC: GET /products?page=0
    PC->>PS: getProducts(page)
    PS->>PR: findAll(PageRequest(page, 100, sort by createdAt, id))
    PR-->>PS: Page of Product

    loop each product image
        PS->>ST: urlFor(storageKey)
        ST-->>PS: public image URL
    end

    PS-->>PC: List of ProductDto
    PC-->>Client: 200 List of ProductDto
```