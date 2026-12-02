package com.deploymentcontrol.service;

import com.deploymentcontrol.dto.request.ProductRequest;
import com.deploymentcontrol.dto.response.ProductResponse;

import java.util.List;

public interface ProductService {
    ProductResponse create(ProductRequest request);
    List<ProductResponse> findAll();
    ProductResponse findById(Long id);
    ProductResponse update(Long id, ProductRequest request);
    void delete(Long id);
}
