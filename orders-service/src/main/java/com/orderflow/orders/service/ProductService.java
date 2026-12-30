package com.orderflow.orders.service;

import com.orderflow.orders.domain.entity.Product;
import com.orderflow.orders.dto.ProductRequest;
import com.orderflow.orders.dto.ProductResponse;
import com.orderflow.orders.exception.ResourceNotFoundException;
import com.orderflow.orders.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> findAll(Boolean active, Pageable pageable) {
        Page<Product> page = active == null
                ? productRepository.findAll(pageable)
                : productRepository.findByActive(active, pageable);
        return page.map(ProductResponse::from);
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(Long id) {
        return ProductResponse.from(getEntityById(id));
    }

    @Transactional(readOnly = true)
    public Product getEntityById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        Product product = new Product(
                request.name().trim(),
                request.description() != null ? request.description().trim() : null,
                request.price()
        );
        Product saved = productRepository.save(product);
        log.info("Created product id={} name='{}' price={}", saved.getId(), saved.getName(), saved.getPrice());
        return ProductResponse.from(saved);
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = getEntityById(id);
        product.setName(request.name().trim());
        product.setDescription(request.description() != null ? request.description().trim() : null);
        product.setPrice(request.price());
        return ProductResponse.from(productRepository.save(product));
    }

    @Transactional
    public void deactivate(Long id) {
        Product product = getEntityById(id);
        product.setActive(false);
        productRepository.save(product);
        log.info("Deactivated product id={}", id);
    }
}
