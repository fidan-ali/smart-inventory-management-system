package com.inventory.management.supplier;

import com.inventory.management.business.BusinessAccessService;
import com.inventory.management.common.dto.PageResponse;
import com.inventory.management.common.exception.ConflictException;
import com.inventory.management.common.exception.ResourceNotFoundException;
import com.inventory.management.product.Product;
import com.inventory.management.product.ProductRepository;
import com.inventory.management.supplier.dto.SupplierRequest;
import com.inventory.management.supplier.dto.SupplierResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;
    private final BusinessAccessService access;
    private final SupplierMapper mapper;

    public SupplierService(SupplierRepository supplierRepository, ProductRepository productRepository,
                           BusinessAccessService access, SupplierMapper mapper) {
        this.supplierRepository = supplierRepository;
        this.productRepository = productRepository;
        this.access = access;
        this.mapper = mapper;
    }

    @Transactional
    public SupplierResponse create(Long businessId, Long userId, SupplierRequest request) {
        access.requireManager(businessId, userId);
        String name = request.name().trim();
        if (supplierRepository.existsByBusinessIdAndNameIgnoreCase(businessId, name)) {
            throw new ConflictException("A supplier named '" + name + "' already exists");
        }
        Supplier supplier = new Supplier(businessId, name);
        apply(supplier, request);
        return mapper.toResponse(supplierRepository.save(supplier));
    }

    @Transactional
    public SupplierResponse update(Long businessId, Long supplierId, Long userId, SupplierRequest request) {
        access.requireManager(businessId, userId);
        Supplier supplier = find(businessId, supplierId);
        String name = request.name().trim();
        if (supplierRepository.existsByBusinessIdAndNameIgnoreCaseAndIdNot(businessId, name, supplierId)) {
            throw new ConflictException("A supplier named '" + name + "' already exists");
        }
        supplier.setName(name);
        apply(supplier, request);
        supplierRepository.flush();
        return mapper.toResponse(supplier);
    }

    @Transactional
    public void delete(Long businessId, Long supplierId, Long userId) {
        access.requireManager(businessId, userId);
        supplierRepository.delete(find(businessId, supplierId));
    }

    @Transactional(readOnly = true)
    public SupplierResponse get(Long businessId, Long supplierId, Long userId) {
        access.requireMember(businessId, userId);
        return mapper.toResponse(find(businessId, supplierId));
    }

    @Transactional(readOnly = true)
    public PageResponse<SupplierResponse> list(Long businessId, Long userId, Pageable pageable) {
        access.requireMember(businessId, userId);
        return PageResponse.of(supplierRepository.findByBusinessId(businessId, pageable), mapper::toResponse);
    }

    @Transactional
    public SupplierResponse linkProduct(Long businessId, Long supplierId, Long productId, Long userId) {
        access.requireManager(businessId, userId);
        Supplier supplier = find(businessId, supplierId);
        Product product = productRepository.findByIdAndBusinessId(productId, businessId)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", productId));
        supplier.getProducts().add(product);
        supplierRepository.flush();
        return mapper.toResponse(supplier);
    }

    @Transactional
    public SupplierResponse unlinkProduct(Long businessId, Long supplierId, Long productId, Long userId) {
        access.requireManager(businessId, userId);
        Supplier supplier = find(businessId, supplierId);
        supplier.getProducts().removeIf(p -> p.getId().equals(productId));
        supplierRepository.flush();
        return mapper.toResponse(supplier);
    }

    @Transactional(readOnly = true)
    public List<SupplierResponse> suppliersOfProduct(Long businessId, Long productId, Long userId) {
        access.requireMember(businessId, userId);
        if (productRepository.findByIdAndBusinessId(productId, businessId).isEmpty()) {
            throw ResourceNotFoundException.of("Product", productId);
        }
        return supplierRepository.findByProductId(businessId, productId).stream().map(mapper::toResponse).toList();
    }

    private void apply(Supplier supplier, SupplierRequest request) {
        supplier.setContactPerson(request.contactPerson());
        supplier.setEmail(request.email());
        supplier.setPhone(request.phone());
        supplier.setAddress(request.address());
        supplier.setNotes(request.notes());
    }

    private Supplier find(Long businessId, Long supplierId) {
        return supplierRepository.findByIdAndBusinessId(supplierId, businessId)
                .orElseThrow(() -> ResourceNotFoundException.of("Supplier", supplierId));
    }
}
