package com.inventory.management.recipe;

import com.inventory.management.business.BusinessAccessService;
import com.inventory.management.common.dto.PageResponse;
import com.inventory.management.common.exception.ConflictException;
import com.inventory.management.common.exception.ResourceNotFoundException;
import com.inventory.management.common.unit.UnitConverter;
import com.inventory.management.inventory.Inventory;
import com.inventory.management.inventory.InventoryRepository;
import com.inventory.management.recipe.dto.CreateRecipeRequest;
import com.inventory.management.recipe.dto.RecipeIngredientRequest;
import com.inventory.management.recipe.dto.RecipeResponse;
import com.inventory.management.recipe.dto.UpdateIngredientRequest;
import com.inventory.management.recipe.dto.UpdateRecipeRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RecipeService {

    private final RecipeRepository recipeRepository;
    private final InventoryRepository inventoryRepository;
    private final RecipeUsageChecker usageChecker;
    private final BusinessAccessService access;
    private final RecipeMapper mapper;

    public RecipeService(RecipeRepository recipeRepository, InventoryRepository inventoryRepository,
                         ObjectProvider<RecipeUsageChecker> usageChecker,
                         BusinessAccessService access, RecipeMapper mapper) {
        this.recipeRepository = recipeRepository;
        this.inventoryRepository = inventoryRepository;
        this.usageChecker = usageChecker.getIfAvailable(() -> recipeId -> false);
        this.access = access;
        this.mapper = mapper;
    }

    @Transactional
    public RecipeResponse create(Long businessId, Long userId, CreateRecipeRequest request) {
        access.requireManager(businessId, userId);
        String name = request.name().trim();
        if (recipeRepository.existsByBusinessIdAndNameIgnoreCase(businessId, name)) {
            throw new ConflictException("A recipe named '" + name + "' already exists");
        }
        Recipe recipe = new Recipe(businessId, name, request.description(), request.sellingPrice());
        List<RecipeIngredientRequest> ingredients = request.ingredients() == null ? List.of() : request.ingredients();
        for (RecipeIngredientRequest ingredient : ingredients) {
            addIngredientTo(recipe, ingredient);
        }
        return mapper.toResponse(recipeRepository.saveAndFlush(recipe));
    }

    @Transactional
    public RecipeResponse update(Long businessId, Long recipeId, Long userId, UpdateRecipeRequest request) {
        access.requireManager(businessId, userId);
        Recipe recipe = find(businessId, recipeId);
        String name = request.name().trim();
        if (recipeRepository.existsByBusinessIdAndNameIgnoreCaseAndIdNot(businessId, name, recipeId)) {
            throw new ConflictException("A recipe named '" + name + "' already exists");
        }
        recipe.setName(name);
        recipe.setDescription(request.description());
        recipe.setSellingPrice(request.sellingPrice());
        recipe.setActive(request.active());
        return mapper.toResponse(recipeRepository.saveAndFlush(recipe));
    }

    /**
     * Deletes a recipe. Recipes referenced by past sales are deactivated instead, so that sales
     * history keeps pointing at a valid recipe.
     *
     * @return {@code true} if the recipe was physically deleted, {@code false} if it was archived
     */
    @Transactional
    public boolean delete(Long businessId, Long recipeId, Long userId) {
        access.requireManager(businessId, userId);
        Recipe recipe = find(businessId, recipeId);
        if (usageChecker.isUsedInSales(recipeId)) {
            recipe.setActive(false);
            return false;
        }
        recipeRepository.delete(recipe);
        return true;
    }

    @Transactional
    public RecipeResponse addIngredient(Long businessId, Long recipeId, Long userId, RecipeIngredientRequest request) {
        access.requireManager(businessId, userId);
        Recipe recipe = find(businessId, recipeId);
        addIngredientTo(recipe, request);
        return mapper.toResponse(recipeRepository.saveAndFlush(recipe));
    }

    @Transactional
    public RecipeResponse updateIngredient(Long businessId, Long recipeId, Long itemId, Long userId,
                                           UpdateIngredientRequest request) {
        access.requireManager(businessId, userId);
        Recipe recipe = find(businessId, recipeId);
        RecipeItem item = recipe.findItem(itemId)
                .orElseThrow(() -> ResourceNotFoundException.of("Recipe ingredient", itemId));
        UnitConverter.convert(request.quantity(), request.unit(), item.getInventory().getUnit());
        item.setQuantity(request.quantity());
        item.setUnit(request.unit());
        return mapper.toResponse(recipeRepository.saveAndFlush(recipe));
    }

    @Transactional
    public RecipeResponse removeIngredient(Long businessId, Long recipeId, Long itemId, Long userId) {
        access.requireManager(businessId, userId);
        Recipe recipe = find(businessId, recipeId);
        if (!recipe.removeItem(itemId)) {
            throw ResourceNotFoundException.of("Recipe ingredient", itemId);
        }
        return mapper.toResponse(recipeRepository.saveAndFlush(recipe));
    }

    @Transactional(readOnly = true)
    public RecipeResponse get(Long businessId, Long recipeId, Long userId) {
        access.requireMember(businessId, userId);
        return mapper.toResponse(find(businessId, recipeId));
    }

    @Transactional(readOnly = true)
    public PageResponse<RecipeResponse> list(Long businessId, Long userId, boolean activeOnly, Pageable pageable) {
        access.requireMember(businessId, userId);
        return PageResponse.of(recipeRepository.findPage(businessId, activeOnly, pageable), mapper::toResponse);
    }

    /**
     * Ingredients must come from the same business's inventory; an inventory id belonging to
     * another business is reported as not found so that foreign ids cannot be probed.
     */
    private void addIngredientTo(Recipe recipe, RecipeIngredientRequest request) {
        Inventory inventory = inventoryRepository.findByIdAndBusinessId(request.inventoryId(), recipe.getBusinessId())
                .orElseThrow(() -> ResourceNotFoundException.of("Inventory item", request.inventoryId()));
        if (recipe.containsInventory(inventory.getId())) {
            throw new ConflictException("Ingredient '" + inventory.getProduct().getName()
                    + "' is already part of this recipe");
        }
        // validates unit compatibility and representability in the stock unit
        UnitConverter.convert(request.quantity(), request.unit(), inventory.getUnit());
        recipe.addItem(new RecipeItem(inventory, request.quantity(), request.unit()));
    }

    private Recipe find(Long businessId, Long recipeId) {
        return recipeRepository.findWithItemsByIdAndBusinessId(recipeId, businessId)
                .orElseThrow(() -> ResourceNotFoundException.of("Recipe", recipeId));
    }
}
