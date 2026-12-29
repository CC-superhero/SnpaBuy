package com.snapbuy.modules.product.service;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.product.entity.Product;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public interface ProductService {
    List<Views.ProductView> list();

    Views.StorefrontPage storefront(Requests.CatalogFilter filters);

    Views.ProductView get(String id);

    List<Views.ProductView> products();

    Views.UploadedImageView uploadProductImage(MultipartFile file);

    Views.ProductView createProduct(Requests.ProductForm input);

    Views.ProductView updateProduct(String id, Requests.ProductForm input);

    void deleteProduct(String id);

    Views.ProductView setProductOnline(String id, boolean online);

    int checkPurchase(Product product, Requests.Purchase request);

    void deduct(Product product, int quantity);

    Product lockForSale(String productId);

    void saveStock(Product product);
}
