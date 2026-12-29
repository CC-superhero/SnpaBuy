package com.snapbuy.modules.product.controller;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.product.service.ProductService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class ProductController {
    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @PostMapping("/admin/products")
    public List<Views.ProductView> products() {
        return service.products();
    }

    @PostMapping(value = "/admin/products/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Views.UploadedImageView uploadProductImage(@RequestPart("file") MultipartFile file) {
        return service.uploadProductImage(file);
    }

    @PostMapping("/admin/products/create")
    public Views.ProductView createProduct(@Valid @RequestBody Requests.ProductForm body) {
        return service.createProduct(body);
    }

    @PostMapping("/admin/products/update")
    public Views.ProductView updateProduct(@Valid @RequestBody Requests.Target<Requests.ProductForm> request) {
        return service.updateProduct(request.id(), request.data());
    }

    @PostMapping("/admin/products/delete")
    public Map<String, Boolean> deleteProduct(@Valid @RequestBody Requests.Id request) {
        service.deleteProduct(request.id());
        return Map.of("success", true);
    }

    @PostMapping("/admin/products/online")
    public Views.ProductView online(@Valid @RequestBody Requests.Target<Boolean> request) {
        return service.setProductOnline(request.id(), request.data());
    }

    @PostMapping("/products")
    public List<Views.ProductView> list() {
        return service.list();
    }

    @PostMapping("/products/storefront")
    public Views.StorefrontPage storefront(@RequestBody Requests.CatalogFilter filters) {
        return service.storefront(filters);
    }

    @PostMapping("/products/detail")
    public Views.ProductView get(@Valid @RequestBody Requests.Id request) {
        return service.get(request.id());
    }
}
