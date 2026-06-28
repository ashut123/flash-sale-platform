package com.assignment.flashsale.service;

import com.assignment.flashsale.domain.Product;
import com.assignment.flashsale.dto.CreateProductRequest;
import com.assignment.flashsale.dto.ProductResponse;
import com.assignment.flashsale.exception.BusinessRuleException;
import com.assignment.flashsale.exception.ResourceNotFoundException;
import com.assignment.flashsale.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request) {
        if (!request.saleEndTime().isAfter(request.saleStartTime())) {
            throw new BusinessRuleException("Sale end time must be after sale start time");
        }
        Product product = new Product(
                request.name(),
                request.price(),
                request.stock(),
                request.saleStartTime(),
                request.saleEndTime()
        );
        return toResponse(productRepository.save(product));
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long productId) {
        return productRepository.findById(productId)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
    }

    ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getPrice(),
                product.getAvailableStock(),
                product.getReservedStock(),
                product.getSaleStartTime(),
                product.getSaleEndTime(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }
}
