package com.snapbuy.service;

import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import com.snapbuy.entity.Product;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public interface ProductService {
    List<Views.ProductView> list();

    Views.StorefrontPage storefront(Requests.CatalogFilter filters);

    Views.ProductView get(Long id);

    List<Views.ProductView> products();

    Views.UploadedImageView uploadProductImage(MultipartFile file);

    Views.ProductView createProduct(Requests.ProductForm input);

    Views.ProductView updateProduct(Long id, Requests.ProductForm input);

    void deleteProduct(Long id);

    Views.ProductView setProductOnline(Long id, boolean online);

    int checkPurchase(Product product, Requests.Purchase request);

    void deduct(Product product, int quantity);

    Product lockForSale(Long productId);

    void saveStock(Product product);
}
