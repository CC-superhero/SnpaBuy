package com.snapbuy.modules.product.service.impl;

import com.snapbuy.core.Codes.*;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snapbuy.common.BusinessException;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.warehouse.mapper.InventoryRepository;
import com.snapbuy.modules.trade.mapper.PaymentRepository;
import com.snapbuy.modules.product.mapper.ProductRepository;
import com.snapbuy.modules.auth.service.CurrentUserService;
import com.snapbuy.modules.resource.service.ImageStorageService;
import com.snapbuy.modules.operation.service.OperationLogService;
import com.snapbuy.modules.product.service.ProductService;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProductServiceImpl implements ProductService {
    private final CurrentUserService current;
    private final InventoryRepository inventory;
    private final ProductRepository products;
    private final PaymentRepository payments;
    private final ImageStorageService images;
    private final OperationLogService logs;

    public ProductServiceImpl(CurrentUserService current, InventoryRepository inventory,
                              ProductRepository products, ImageStorageService images, OperationLogService logs,
                              PaymentRepository payments) {
        this.payments = payments;
        this.current = current;
        this.inventory = inventory;
        this.products = products;
        this.images = images;
        this.logs = logs;
    }

    @Override
    public List<Views.ProductView> list() {
        return products.findByOnlineTrueOrderBySaleStartAtAsc().stream().map(ProductServiceImpl::view).toList();
    }

    @Override
    public Views.StorefrontPage storefront(Requests.CatalogFilter filters) {
        filters.validate();
        LocalDateTime now = LocalDateTime.now();
        int page = filters.page();
        Page<Product> result = products.searchOnline(new Page<>(page, 6), filters, now);
        List<Views.ProductView> featured = products.live(now).stream().map(ProductServiceImpl::view).toList();
        return new Views.StorefrontPage(result.getRecords().stream().map(ProductServiceImpl::view).toList(),
                featured, products.nextStart(now), page, (int) result.getSize(), result.getTotal(), (int) result.getPages());
    }

    @Override
    public Views.ProductView get(String id) {
        Product product = products.findById(id).filter(Product::isOnline).orElseThrow(() -> new BusinessException("商品不存在或已下架"));
        return view(product);
    }

    private static SaleState saleStatus(Product p) {
        return !p.isOnline() ? SaleState.OFFLINE
                : p.getRemainingQuantity() <= 0 ? SaleState.SOLD_OUT
                : p.getSaleStartAt().isAfter(LocalDateTime.now()) ? SaleState.SCHEDULED : SaleState.ON_SALE;
    }

    private static Views.ProductView view(Product p) {
        return new Views.ProductView(p.getId(), p.getName(), p.getImageUrl(), p.getDescription(), p.getPrice(),
                p.getTotalQuantity(), p.getRemainingQuantity(), p.getSaleStartAt(), p.isOnline(), saleStatus(p));
    }

    @Override
    public List<Views.ProductView> products() {
        current.requireAdmin(); return products.findAllByOrderBySaleStartAtDesc().stream().map(ProductServiceImpl::view).toList();
    }

    @Override
    public Views.UploadedImageView uploadProductImage(MultipartFile file) {
        current.requireAdmin();
        return images.save(file);
    }

    @Override
    @Transactional
    public Views.ProductView createProduct(Requests.ProductForm input) {
        UserAccount actor = current.requireAdmin(); validateProduct(input);
        Product p = new Product(); applyProduct(p, input); p.setTotalQuantity(input.quantity()); p.setRemainingQuantity(input.quantity());
        p.setOnline(input.online() == null || input.online()); products.save(p);
        logs.log(actor, p.getId(), AuditAction.CREATE_PRODUCT, p.getName() + "，抢购价 ¥" + p.getPrice() + "，总库存 " + p.getTotalQuantity());
        return view(p);
    }

    @Override
    @Transactional
    public Views.ProductView updateProduct(String id, Requests.ProductForm input) {
        UserAccount actor = current.requireAdmin(); validateProduct(input);
        Product p = products.lockById(id).orElseThrow(() -> new BusinessException("商品不存在"));
        if (!SaleState.SCHEDULED.equals(saleStatus(p))) throw new BusinessException("仅待开抢商品可以编辑");
        int sold = p.getTotalQuantity() - p.getRemainingQuantity();
        if (input.quantity() < sold) throw new BusinessException("总库存不能小于已售数量 " + sold);
        applyProduct(p, input); p.setTotalQuantity(input.quantity()); p.setRemainingQuantity(input.quantity() - sold);
        if (input.online() != null) p.setOnline(input.online());
        products.save(p);
        logs.log(actor, p.getId(), AuditAction.EDIT_PRODUCT, p.getName() + "，抢购价 ¥" + p.getPrice() + "，总库存 " + p.getTotalQuantity());
        return view(p);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteProduct(String id) {
        UserAccount actor = current.requireAdmin();
        Product p = products.lockById(id).orElseThrow(() -> new BusinessException("商品不存在"));
        if (inventory.countByProductId(id) > 0) throw new BusinessException("商品已有仓库记录，不能删除，请下架处理");
        if (payments.hasPending(OrderKind.FLASH_SALE, id)) throw new BusinessException("商品有待支付订单，暂不能删除");
        if (saleStatus(p) == SaleState.ON_SALE) throw new BusinessException("正在开抢的商品不可删除，请先下架");
        products.retire(id, actor.getId());
        logs.log(actor, id, AuditAction.DELETE_PRODUCT, p.getName() + "，已删除商品计划");
    }

    @Override
    @Transactional
    public Views.ProductView setProductOnline(String id, boolean online) {
        UserAccount actor = current.requireAdmin();
        Product p = products.lockById(id).orElseThrow(() -> new BusinessException("商品不存在"));
        p.setOnline(online); products.updateById(p);
        logs.log(actor, id, online ? AuditAction.PUBLISH : AuditAction.UNPUBLISH, p.getName() + "，剩余 " + p.getRemainingQuantity() + " 件");
        return view(p);
    }

    private void validateProduct(Requests.ProductForm input) {
        if (input.name() == null || input.name().isBlank() || input.imageUrl() == null || input.imageUrl().isBlank()
                || input.price() == null || input.price().signum() <= 0
                || input.quantity() == null || input.quantity() <= 0 || input.saleStartAt() == null)
            throw new BusinessException("商品名称、图片、正数价格、库存和开抢时间必填");
    }

    private void applyProduct(Product p, Requests.ProductForm f) {
        p.setName(f.name()); p.setImageUrl(f.imageUrl()); p.setDescription(f.description());
        p.setPrice(f.price()); p.setSaleStartAt(f.saleStartAt());
    }

    @Override
    public int checkPurchase(Product product, Requests.Purchase request) {
        if (product == null) throw new BusinessException("商品不存在");
        LocalDateTime now = LocalDateTime.now();
        if (!product.isOnline()) throw new BusinessException("商品已下架");
        if (product.getSaleStartAt().isAfter(now)) throw new BusinessException("抢购尚未开始");
        int quantity = request.quantity() == null ? 1 : request.quantity();
        if (quantity < 1) throw new BusinessException("购买数量必须为正整数");
        if (product.getRemainingQuantity() < quantity) throw new BusinessException("商品库存不足，最多可购买 " + product.getRemainingQuantity() + " 件");
        if (request.expectedPrice() != null && product.getPrice().compareTo(request.expectedPrice()) != 0)
            throw new BusinessException("商品价格已变化，请刷新页面重新确认");
        return quantity;
    }

    @Override
    public void deduct(Product product, int quantity) {
        product.setRemainingQuantity(product.getRemainingQuantity() - quantity);
    }

    @Override
    public Product lockForSale(String productId) {
        return products.lockById(productId).orElse(null);
    }

    @Override
    public void saveStock(Product product) {
        products.updateById(product);
    }
}
