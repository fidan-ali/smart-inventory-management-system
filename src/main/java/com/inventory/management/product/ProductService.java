package com.inventory.management.product;

import com.inventory.management.business.BusinessAccessService;
import com.inventory.management.common.dto.PageResponse;
import com.inventory.management.common.exception.ConflictException;
import com.inventory.management.common.exception.ResourceNotFoundException;
import com.inventory.management.inventory.InventoryRepository;
import com.inventory.management.product.dto.CreateProductRequest;
import com.inventory.management.product.dto.ProductResponse;
import com.inventory.management.product.dto.UpdateProductRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.inventory.management.product.ProductRepository.inCategory;
import static com.inventory.management.product.ProductRepository.nameContains;
import static com.inventory.management.product.ProductRepository.ofBusiness;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final BusinessAccessService access;
    private final ProductMapper mapper;

    public ProductService(ProductRepository productRepository, InventoryRepository inventoryRepository,
                          BusinessAccessService access, ProductMapper mapper) {
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
        this.access = access;
        this.mapper = mapper;
    }

    @Transactional
    public ProductResponse create(Long businessId, Long userId, CreateProductRequest request) {
        access.requireManager(businessId, userId);
        String name = request.name().trim();
        if (productRepository.existsByBusinessIdAndNameIgnoreCase(businessId, name)) {
            throw new ConflictException("A product named '" + name + "' already exists");
        }
        Product product = productRepository.save(new Product(businessId, name, request.description(),
                request.category(), request.baseUnit()));
        return mapper.toResponse(product);
    }

    @Transactional
    public ProductResponse update(Long businessId, Long productId, Long userId, UpdateProductRequest request) {
        access.requireManager(businessId, userId);
        Product product = find(businessId, productId);
        String name = request.name().trim();
        if (productRepository.existsByBusinessIdAndNameIgnoreCaseAndIdNot(businessId, name, productId)) {
            throw new ConflictException("A product named '" + name + "' already exists");
        }
        if (product.getBaseUnit() != request.baseUnit() && inventoryRepository.existsByProductId(productId)) {
            throw new ConflictException("Base unit cannot be changed once the product is stocked");
        }
        product.setName(name);
        product.setDescription(request.description());
        product.setCategory(request.category());
        product.setBaseUnit(request.baseUnit());
        productRepository.flush();
        return mapper.toResponse(product);
    }

    /**
     * Products are only deletable while they have no inventory record: stock history, recipes and
     * sales reference inventory, so deleting a stocked product would destroy audit data.
     */
    @Transactional
    public void delete(Long businessId, Long productId, Long userId) {
        access.requireManager(businessId, userId);
        Product product = find(businessId, productId);
        if (inventoryRepository.existsByProductId(productId)) {
            throw new ConflictException("Product has inventory and stock history and cannot be deleted");
        }
        productRepository.delete(product);
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long businessId, Long productId, Long userId) {
        access.requireMember(businessId, userId);
        return mapper.toResponse(find(businessId, productId));
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> list(Long businessId, Long userId, String search, String category,
                                              Pageable pageable) {
        access.requireMember(businessId, userId);
        var spec = ofBusiness(businessId).and(nameContains(search)).and(inCategory(category));
        return PageResponse.of(productRepository.findAll(spec, pageable), mapper::toResponse);
    }

    Product find(Long businessId, Long productId) {
        return productRepository.findByIdAndBusinessId(productId, businessId)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", productId));
    }
}
